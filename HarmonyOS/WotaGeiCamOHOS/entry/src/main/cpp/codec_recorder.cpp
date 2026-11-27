/*
 * GPU 录制最小切片实现：OH_VideoEncoder（surface 输入）+ OH_AVMuxer（fd → MPEG_4）。
 * 顺序严格照头文件：CreateByMime → RegisterCallback → Configure → GetSurface（须在 Prepare 前）
 * → Prepare →（muxer Create/AddTrack/SetRotation/Start）→ 编码器 Start。
 * 详见 codec_recorder.h 的边界登记。
 */
#include "codec_recorder.h"
#include "gl_render.h"
#include "wota_math.h"

#include <hilog/log.h>
#include <multimedia/player_framework/native_avbuffer.h>
#include <multimedia/player_framework/native_avcodec_base.h>
#include <multimedia/player_framework/native_avcodec_videoencoder.h>
#include <multimedia/player_framework/native_avformat.h>
#include <multimedia/player_framework/native_avmuxer.h>
#include <multimedia/player_framework/native_avcodec_audiocodec.h>

#include <chrono>
#include <cstring>

#define WOTA_LOG_DOMAIN 0x0000
#define WOTA_LOG_TAG "WotaGL"
#define WOTA_RECORD_TAG "WotaRecord"

namespace {
/** 音轨参数（与 ArkTS RecordAudioTap 采集口径逐值一致：48kHz 立体声 S16LE，AAC-LC 128k） */
constexpr int32_t kAudioSampleRate = 48'000;
constexpr int32_t kAudioChannels = 2;
constexpr int32_t kAudioBitrate = 128'000;
constexpr int32_t kAudioBytesPerSec = kAudioSampleRate * kAudioChannels * 2;

int64_t NowUs()
{
    return std::chrono::duration_cast<std::chrono::microseconds>(
        std::chrono::steady_clock::now().time_since_epoch()).count();
}

/**
 * PTS 网格步长（ns）：与 ArkTS `core/EncoderPts` 逐式一致。
 * 24/30/60 是 NTSC 非整数档（24000/1001 等），用有理数步长；其余用 1e9/fps。
 * 返回 0 = fps 不可用，调用方退回墙钟戳（不把 0 当步长）。
 */
int64_t GridStepNs(int32_t fps)
{
    if (fps == 24) {
        return (1000000000LL * 1001 + 12000) / 24000;
    }
    if (fps == 30) {
        return (1000000000LL * 1001 + 15000) / 30000;
    }
    if (fps == 60) {
        return (1000000000LL * 1001 + 30000) / 60000;
    }
    if (fps <= 0) {
        return 0;
    }
    return 1000000000LL / fps;
}

} // namespace

CodecRecorder& CodecRecorder::Instance()
{
    static CodecRecorder instance;
    return instance;
}

std::string CodecRecorder::Start(int32_t fd, int32_t width, int32_t height, int32_t fps, int32_t bitrate,
    int32_t rotation, bool audioEnabled)
{
    std::unique_lock<std::mutex> lock(mtx_);
    if (state_ != State::IDLE) {
        return "busy";
    }
    state_ = State::STARTING;
    lastError_.clear();
    samples_ = 0;
    writtenBytes_ = 0;
    muxStarted_ = false;
    formatChanged_ = false;
    eosSeen_ = false;
    lastPtsUs_ = -1;
    fps_ = fps;
    frameIndex_ = 0;
    lastPtsNs_ = -1;
    writeFailed_ = false;

    // 失败统一出口：持锁摘指针 → 解锁销毁（Destroy 不得与回调线程抢同一把锁）
    auto fail = [this, &lock](const char* code) -> std::string {
        return FailStart(lock, code);
    };

    codec_ = OH_VideoEncoder_CreateByMime(OH_AVCODEC_MIMETYPE_VIDEO_AVC);
    if (codec_ == nullptr) {
        return fail("encoder-create");
    }
    OH_AVCodecCallback callback;
    callback.onError = OnErrorCb;
    callback.onStreamChanged = OnStreamChangedCb;
    callback.onNeedInputBuffer = OnNeedInputBufferCb;
    callback.onNewOutputBuffer = OnNewOutputBufferCb;
    if (OH_VideoEncoder_RegisterCallback(codec_, callback, this) != AV_ERR_OK) {
        return fail("register-callback");
    }
    OH_AVFormat* format = OH_AVFormat_Create();
    if (format == nullptr) {
        return fail("format-create");
    }
    // 键类型按 SDK 文档：FRAME_RATE=double、BITRATE=int64、I_FRAME_INTERVAL=毫秒（1s=1000，
    // 上游 I_FRAME_INTERVAL_SEC=1）。任一键写入失败即拒配，避免静默落编码器默认值。
    bool formatOk = OH_AVFormat_SetIntValue(format, OH_MD_KEY_WIDTH, width);
    formatOk = OH_AVFormat_SetIntValue(format, OH_MD_KEY_HEIGHT, height) && formatOk;
    formatOk = OH_AVFormat_SetDoubleValue(format, OH_MD_KEY_FRAME_RATE, static_cast<double>(fps)) && formatOk;
    formatOk = OH_AVFormat_SetLongValue(format, OH_MD_KEY_BITRATE, static_cast<int64_t>(bitrate)) && formatOk;
    formatOk = OH_AVFormat_SetIntValue(format, OH_MD_KEY_I_FRAME_INTERVAL, 1000) && formatOk;
    if (!formatOk) {
        OH_AVFormat_Destroy(format);
        return fail("format-key");
    }
    const OH_AVErrCode configureRet = OH_VideoEncoder_Configure(codec_, format);
    OH_AVFormat_Destroy(format);
    if (configureRet != AV_ERR_OK) {
        return fail("configure");
    }
    // GetSurface 必须在 Prepare 之前（头文件明示）
    if (OH_VideoEncoder_GetSurface(codec_, &window_) != AV_ERR_OK || window_ == nullptr) {
        return fail("get-surface");
    }
    if (OH_VideoEncoder_Prepare(codec_) != AV_ERR_OK) {
        return fail("prepare");
    }

    // muxer 先于编码器 Start 建好，避免首包撞空 muxer
    muxer_ = OH_AVMuxer_Create(fd, AV_OUTPUT_FORMAT_MPEG_4);
    if (muxer_ == nullptr) {
        return fail("muxer");
    }
    OH_AVFormat* trackFormat = OH_AVFormat_Create();
    if (trackFormat == nullptr) {
        return fail("track-format");
    }
    bool trackOk = OH_AVFormat_SetStringValue(trackFormat, OH_MD_KEY_CODEC_MIME, OH_AVCODEC_MIMETYPE_VIDEO_AVC);
    trackOk = OH_AVFormat_SetIntValue(trackFormat, OH_MD_KEY_WIDTH, width) && trackOk;
    trackOk = OH_AVFormat_SetIntValue(trackFormat, OH_MD_KEY_HEIGHT, height) && trackOk;
    if (!trackOk) {
        OH_AVFormat_Destroy(trackFormat);
        return fail("track-format");
    }
    const OH_AVErrCode trackRet = OH_AVMuxer_AddTrack(muxer_, &track_, trackFormat);
    OH_AVFormat_Destroy(trackFormat);
    if (trackRet != AV_ERR_OK || track_ < 0) {
        return fail("track");
    }
    // ---------- 音轨（2026-11-02）：AAC 编码器 + muxer 音轨（须都在 muxer Start 前就绪） ----------
    // 同步模式（不注册回调）：PCM 经 PushAudioPcm 送入，查输入缓冲→写→推；再排输出写 muxer。
    // 2026-11-28：audioEnabled=false（设置关录音 / 首次录制拒 MIC）时不得建轨——
    // 零样本音轨会让 muxer Stop 失败并连坐整片；audioCodec_ 置空后下方整段自动跳过。
    audioCodec_ = audioEnabled
        ? OH_AudioCodec_CreateByMime(OH_AVCODEC_MIMETYPE_AUDIO_AAC, true) : nullptr;
    if (audioCodec_ != nullptr) {
        OH_AVFormat* audioFormat = OH_AVFormat_Create();
        bool audioOk = OH_AVFormat_SetIntValue(audioFormat, OH_MD_KEY_AUD_SAMPLE_RATE, kAudioSampleRate);
        audioOk = OH_AVFormat_SetIntValue(audioFormat, OH_MD_KEY_AUD_CHANNEL_COUNT, kAudioChannels) && audioOk;
        audioOk = OH_AVFormat_SetIntValue(audioFormat, OH_MD_KEY_AUDIO_SAMPLE_FORMAT,
            SAMPLE_S16LE) && audioOk;
        audioOk = OH_AVFormat_SetLongValue(audioFormat, OH_MD_KEY_BITRATE,
            static_cast<int64_t>(kAudioBitrate)) && audioOk;
        if (audioOk && OH_AudioCodec_Configure(audioCodec_, audioFormat) == AV_ERR_OK &&
            OH_AudioCodec_Prepare(audioCodec_) == AV_ERR_OK) {
            OH_AVFormat* audioTrackFormat = OH_AVFormat_Create();
            bool trackOk2 = OH_AVFormat_SetStringValue(audioTrackFormat, OH_MD_KEY_CODEC_MIME,
                OH_AVCODEC_MIMETYPE_AUDIO_AAC);
            trackOk2 = OH_AVFormat_SetIntValue(audioTrackFormat, OH_MD_KEY_AUD_SAMPLE_RATE,
                kAudioSampleRate) && trackOk2;
            trackOk2 = OH_AVFormat_SetIntValue(audioTrackFormat, OH_MD_KEY_AUD_CHANNEL_COUNT,
                kAudioChannels) && trackOk2;
            trackOk2 = OH_AVFormat_SetIntValue(audioTrackFormat, OH_MD_KEY_AUDIO_SAMPLE_FORMAT,
                SAMPLE_S16LE) && trackOk2;
            trackOk2 = OH_AVFormat_SetLongValue(audioTrackFormat, OH_MD_KEY_BITRATE,
                static_cast<int64_t>(kAudioBitrate)) && trackOk2;
            const OH_AVErrCode atRet = trackOk2 ? OH_AVMuxer_AddTrack(muxer_, &audioTrack_, audioTrackFormat)
                : AV_ERR_UNKNOWN;
            OH_AVFormat_Destroy(audioTrackFormat);
            if (atRet == AV_ERR_OK && audioTrack_ >= 0 &&
                OH_AudioCodec_Start(audioCodec_) == AV_ERR_OK) {
                audioPtsUs_ = 0;
                audioSamples_ = 0;
                audioEos_ = false;
            } else {
                audioTrack_ = -1;
                OH_AudioCodec_Destroy(audioCodec_);
                audioCodec_ = nullptr;
            }
        } else {
            OH_AudioCodec_Destroy(audioCodec_);
            audioCodec_ = nullptr;
        }
        OH_AVFormat_Destroy(audioFormat);
    }
    // 音轨起不来不连坐视频：audioCodec_==nullptr ⇒ PushAudioPcm 拒绝、Stop 跳过音轨收尾

    // 容器旋转 hint（须在 muxer Start 前）：编码 UV 只送缓冲原样帧（stRotDeg、不镜像），
    // 竖屏转正靠这里（上游 orientationHint 同义）。muxer 只接受 0/90/180/270，按上游
    // normalizeQuarter 四舍五入（45→90、359→0），非 90 倍数 sensor 不得让起录失败。
    const int32_t rawRotation = WotaNormalizeDeg(rotation);
    const int32_t safeRotation = WotaNormalizeQuarter(rawRotation);
    if (OH_AVMuxer_SetRotation(muxer_, safeRotation) != AV_ERR_OK) {
        OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
            "muxer set rotation failed rotation=%{public}d rounded=%{public}d",
            rawRotation, safeRotation);
        return fail("muxer-rotation");
    }
    if (OH_AVMuxer_Start(muxer_) != AV_ERR_OK) {
        return fail("muxer-start");
    }
    muxStarted_ = true;
    // 相对时基在 Start 前落值：回调可能在 Start 返回前就到（PTS 一律 wall-clock − startUs）
    startUs_ = NowUs();
    if (OH_VideoEncoder_Start(codec_) != AV_ERR_OK) {
        return fail("start");
    }
    state_ = State::RECORDING;
    OH_LOG_Print(LOG_APP, LOG_INFO, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
        "gpu record started %{public}dx%{public}d@%{public}d bitrate=%{public}d rotation=%{public}d (normalized; raw in WotaGl log)",
        width, height, fps, bitrate, safeRotation);
    return "";
}

/** Start 失败统一清理：摘指针并置 IDLE 后解锁，再销毁（不 close fd） */
std::string CodecRecorder::FailStart(std::unique_lock<std::mutex>& lock, const char* code)
{
    OH_AVCodec* codec = codec_;
    OH_AVCodec* audioCodec = audioCodec_;
    OH_AVMuxer* muxer = muxer_;
    OHNativeWindow* window = window_;
    codec_ = nullptr;
    audioCodec_ = nullptr;
    audioTrack_ = -1;
    audioPtsUs_ = 0;
    audioSamples_ = 0;
    audioEos_ = false;
    muxer_ = nullptr;
    window_ = nullptr;
    track_ = -1;
    samples_ = 0;
    writtenBytes_ = 0;
    muxStarted_ = false;
    formatChanged_ = false;
    eosSeen_ = false;
    startUs_ = 0;
    lastPtsUs_ = -1;
    fps_ = 0;
    frameIndex_ = 0;
    lastPtsNs_ = -1;
    writeFailed_ = false;
    state_ = State::IDLE;
    if (lock.owns_lock()) {
        lock.unlock();
    }
    if (muxer != nullptr) {
        OH_AVMuxer_Stop(muxer); // 未 Start 时返回非 OK，忽略
        OH_AVMuxer_Destroy(muxer);
    }
    if (codec != nullptr) {
        OH_VideoEncoder_Destroy(codec);
    }
    if (audioCodec != nullptr) {
        OH_AudioCodec_Stop(audioCodec);
        OH_AudioCodec_Destroy(audioCodec);
    }
    if (window != nullptr) {
        OH_NativeWindow_DestroyNativeWindow(window);
    }
    OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
        "gpu record start failed code=%{public}s", code);
    return code;
}

std::string CodecRecorder::Stop()
{
    std::unique_lock<std::mutex> lock(mtx_);
    if (state_ != State::RECORDING && state_ != State::STARTING) {
        // 已中止/已停止：把中止原因如实交回给 ArkTS（surface 销毁路径由 native 先行 stop）
        return lastError_.empty() ? "idle" : lastError_;
    }
    state_ = State::STOPPING;
    lock.unlock();
    // 先解绑 EGL 编码面（若已 attach；幂等），再停编码器/销毁原生窗口
    WotaGlDetachEncoder();
    lock.lock();

    if (codec_ != nullptr) {
        if (!writeFailed_) {
            OH_VideoEncoder_NotifyEndOfStream(codec_);
            // 谓词含 writeFailed_：等待期间若 muxer 写失败，输出回调 notify_all 立即唤醒，
            // 不白等满 3s（审查 P3 竞态）
            eosCv_.wait_for(lock, std::chrono::seconds(3),
                [this] { return eosSeen_ || writeFailed_; });
        }
        if (writeFailed_) {
            // muxer 已失败：不再接受样本，跳过 EOS（直接走清理）
            OH_LOG_Print(LOG_APP, LOG_WARN, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
                "gpu record stop after write failure, skip eos wait");
        } else {
            OH_LOG_Print(LOG_APP, LOG_INFO, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
                "gpu record eos=%{public}d samples=%{public}d", eosSeen_ ? 1 : 0, samples_);
        }
    }
    const bool eos = eosSeen_;
    const int32_t samples = samples_;
    std::string error = lastError_;

    // 先摘走资源指针再解锁销毁：回调线程见 codec_ == nullptr 即安全返回，避免与 Stop/Destroy 互等锁
    const int32_t audioTrackSnapshot = audioTrack_;
    const int64_t audioBytesSnapshot = audioSamples_;
    const bool muxStartedSnapshot = muxStarted_;
    OH_AVCodec* codec = codec_;
    OH_AVCodec* audioCodec = audioCodec_;
    OH_AVMuxer* muxer = muxer_;
    OHNativeWindow* window = window_;
    codec_ = nullptr;
    audioCodec_ = nullptr;
    audioTrack_ = -1;
    audioPtsUs_ = 0;
    audioSamples_ = 0;
    audioEos_ = false;
    muxer_ = nullptr;
    window_ = nullptr;
    track_ = -1;
    samples_ = 0;
    writtenBytes_ = 0;
    muxStarted_ = false;
    formatChanged_ = false;
    eosSeen_ = false;
    startUs_ = 0;
    lastPtsUs_ = -1;
    fps_ = 0;
    frameIndex_ = 0;
    lastPtsNs_ = -1;
    writeFailed_ = false;
    lock.unlock();

    if (codec != nullptr) {
        OH_VideoEncoder_Stop(codec);
    }
    if (audioCodec != nullptr) {
        // 音轨收尾：推 EOS 排空编码器（同步模式），再停/毁
        uint32_t ai = 0;
        if (OH_AudioCodec_QueryInputBuffer(audioCodec, &ai, 20'000) == AV_ERR_OK) {
            OH_AVBuffer* ab = OH_AudioCodec_GetInputBuffer(audioCodec, ai);
            if (ab != nullptr) {
                OH_AVCodecBufferAttr at{};
                at.pts = audioPtsUs_;
                at.size = 0;
                at.offset = 0;
                at.flags = AVCODEC_BUFFER_FLAGS_EOS;
                OH_AVBuffer_SetBufferAttr(ab, &at);
                OH_AudioCodec_PushInputBuffer(audioCodec, ai);
            }
        }
        for (int guard = 0; guard < 64; guard++) {
            uint32_t oi = 0;
            if (OH_AudioCodec_QueryOutputBuffer(audioCodec, &oi, 5'000) != AV_ERR_OK) {
                break;
            }
            OH_AVBuffer* ob = OH_AudioCodec_GetOutputBuffer(audioCodec, oi);
            if (ob == nullptr) {
                break;
            }
            OH_AVCodecBufferAttr oa{};
            const bool okAttr = OH_AVBuffer_GetBufferAttr(ob, &oa) == AV_ERR_OK;
            const bool isEos = okAttr && (oa.flags & AVCODEC_BUFFER_FLAGS_EOS) != 0;
            if (okAttr && !isEos && oa.size > 0 && muxer != nullptr &&
                audioTrackSnapshot >= 0 && muxStartedSnapshot) {
                OH_AVMuxer_WriteSampleBuffer(muxer, static_cast<uint32_t>(audioTrackSnapshot), ob);
            }
            OH_AudioCodec_FreeOutputBuffer(audioCodec, oi);
            if (isEos) {
                break;
            }
        }
        OH_AudioCodec_Stop(audioCodec);
        OH_AudioCodec_Destroy(audioCodec);
    }
    if (muxer != nullptr) {
        // 2026-11-28：Stop 返回值必须进结果。零样本音轨（audioEnabled=true 但首块 PCM 未到）
        // 或磁盘收尾失败都会让 muxer Stop 非 OK；旧实现忽略它并返回 ok，上层按 status=ok 报“已保存”。
        const OH_AVErrCode muxStop = OH_AVMuxer_Stop(muxer);
        if (muxStop != AV_ERR_OK && error.empty()) {
            error = (audioTrackSnapshot >= 0 && audioBytesSnapshot == 0)
                ? "audio-empty-track" : "muxer-stop";
            OH_LOG_Print(LOG_APP, LOG_WARN, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
                "muxer stop failed ret=%{public}d audioTrack=%{public}d audioBytes=%{public}d",
                static_cast<int>(muxStop), audioTrackSnapshot,
                static_cast<int>(audioBytesSnapshot));
        }
        OH_AVMuxer_Destroy(muxer);
    }
    if (codec != nullptr) {
        OH_VideoEncoder_Destroy(codec);
    }
    if (window != nullptr) {
        OH_NativeWindow_DestroyNativeWindow(window);
    }

    std::lock_guard<std::mutex> guard(mtx_);
    state_ = State::IDLE;
    if (!error.empty()) {
        lastError_ = error;  // getGpuRecordError 与返回值同源，页面诊断能读到同一个原因
        OH_LOG_Print(LOG_APP, LOG_WARN, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
            "gpu record stopped with error=%{public}s samples=%{public}d", error.c_str(), samples);
        return error + " samples=" + std::to_string(samples);
    }
    return "ok samples=" + std::to_string(samples) + " eos=" + (eos ? "1" : "0");
}

std::string CodecRecorder::PushAudioPcm(const uint8_t* data, int32_t size)
{
    if (data == nullptr || size <= 0) {
        return "audio-empty";
    }
    OH_AVCodec* enc = nullptr;
    OH_AVMuxer* muxer = nullptr;
    int32_t track = -1;
    int64_t pts = 0;
    {
        std::lock_guard<std::mutex> lock(mtx_);
        if (state_ != State::RECORDING || audioCodec_ == nullptr || audioTrack_ < 0) {
            return "audio-off";
        }
        if (audioEos_ || writeFailed_) {
            return "audio-stopped";
        }
        enc = audioCodec_;
        muxer = muxer_;
        track = audioTrack_;
        // 2026-11-28：PTS 与视频同源墙钟（NowUs − startUs），不再用“被接受字节数累计”。
        // 字节累计在起采晚于视频、编码器忙丢块时会让后续音频整体前移并持续漂移；
        // 到达时间减去本块时长 ≈ 该块采集起点，丢块后下一块用新墙钟自然补偿。
        const int64_t blockUs = static_cast<int64_t>(size) * 1'000'000 / kAudioBytesPerSec;
        const int64_t elapsedUs = NowUs() - startUs_;
        pts = elapsedUs > blockUs ? elapsedUs - blockUs : 0;
    }
    // 同步编码：查输入缓冲 → 拷 PCM → 推；再排输出写 muxer
    uint32_t inIndex = 0;
    if (OH_AudioCodec_QueryInputBuffer(enc, &inIndex, 20'000) != AV_ERR_OK) {
        return "audio-feed"; // 编码器忙：丢弃本拍（音频短缺口<1帧，不致命）
    }
    OH_AVBuffer* inBuf = OH_AudioCodec_GetInputBuffer(enc, inIndex);
    if (inBuf == nullptr || OH_AVBuffer_GetCapacity(inBuf) < size) {
        return "audio-feed";
    }
    std::memcpy(OH_AVBuffer_GetAddr(inBuf), data, static_cast<size_t>(size));
    OH_AVCodecBufferAttr attr{};
    attr.pts = pts;
    attr.size = size;
    attr.offset = 0;
    attr.flags = AVCODEC_BUFFER_FLAGS_NONE;
    if (OH_AVBuffer_SetBufferAttr(inBuf, &attr) != AV_ERR_OK ||
        OH_AudioCodec_PushInputBuffer(enc, inIndex) != AV_ERR_OK) {
        return "audio-feed";
    }
    {
        std::lock_guard<std::mutex> lock(mtx_);
        const int64_t blockUs = static_cast<int64_t>(size) * 1'000'000 / kAudioBytesPerSec;
        // 记录“下一枚预期 PTS”，只供 Stop 的 EOS 使用；正常同步以墙钟为准。
        audioPtsUs_ = pts + blockUs;
        audioSamples_ += size;
    }
    // 排输出（非阻塞节拍；每拍最多排 8 枚）
    for (int guard = 0; guard < 8; guard++) {
        uint32_t oi = 0;
        if (OH_AudioCodec_QueryOutputBuffer(enc, &oi, 0) != AV_ERR_OK) {
            break;
        }
        OH_AVBuffer* ob = OH_AudioCodec_GetOutputBuffer(enc, oi);
        if (ob == nullptr) {
            break;
        }
        OH_AVCodecBufferAttr oa{};
        const bool okAttr = OH_AVBuffer_GetBufferAttr(ob, &oa) == AV_ERR_OK;
        const bool isEos = okAttr && (oa.flags & AVCODEC_BUFFER_FLAGS_EOS) != 0;
        if (okAttr && !isEos && oa.size > 0 && muxer != nullptr && track >= 0) {
            if (OH_AVMuxer_WriteSampleBuffer(muxer, static_cast<uint32_t>(track), ob) != AV_ERR_OK) {
                std::lock_guard<std::mutex> lock(mtx_);
                writeFailed_ = true;
                lastError_ = "audio-mux";
            }
        }
        OH_AudioCodec_FreeOutputBuffer(enc, oi);
        if (isEos) {
            break;
        }
    }
    return "";
}

bool CodecRecorder::IsRecording()
{
    std::lock_guard<std::mutex> lock(mtx_);
    // muxer 写失败即视为已不可用（页面据 false 收尾停录并展示 LastError）
    return state_ == State::RECORDING && !writeFailed_;
}

bool CodecRecorder::IsActive()
{
    std::lock_guard<std::mutex> lock(mtx_);
    // 资源仍活跃（STARTING/RECORDING/STOPPING，含 writeFailed 但尚未 Stop）：销毁渲染面时必须中止
    return state_ != State::IDLE;
}

std::string CodecRecorder::LastError()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return lastError_;
}

int64_t CodecRecorder::GetWrittenBytes()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return writtenBytes_;
}

bool CodecRecorder::IsVideoTrackAdded()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return track_ >= 0;
}

bool CodecRecorder::IsMuxStarted()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return muxStarted_;
}

int32_t CodecRecorder::SampleCount()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return samples_;
}

HealthSnapshot CodecRecorder::GetHealthSnapshot()
{
    std::lock_guard<std::mutex> lock(mtx_);
    HealthSnapshot snapshot;
    snapshot.trackAdded = track_ >= 0;
    snapshot.muxStarted = muxStarted_;
    snapshot.samples = samples_;
    snapshot.formatChanged = formatChanged_;
    return snapshot;
}

void CodecRecorder::Abort(const std::string& reason)
{
    {
        std::lock_guard<std::mutex> lock(mtx_);
        if (state_ == State::IDLE) {
            return;
        }
        if (lastError_.empty()) {
            lastError_ = reason;
        }
    }
    Stop();
}

void CodecRecorder::AbortOnSurfaceLost()
{
    Abort("surface-lost");
}

OHNativeWindow* CodecRecorder::EncoderWindow()
{
    std::lock_guard<std::mutex> lock(mtx_);
    return window_;
}

void CodecRecorder::OnErrorCb(OH_AVCodec* codec, int32_t errorCode, void* userData)
{
    (void)codec;
    CodecRecorder* self = static_cast<CodecRecorder*>(userData);
    std::lock_guard<std::mutex> lock(self->mtx_);
    if (self->lastError_.empty()) {
        // 保留首个根因（例如 muxer-write 之后的级联 encoder error 不覆盖）
        self->lastError_ = "engine-error:" + std::to_string(errorCode);
    }
    OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
        "gpu record encoder error=%{public}d", errorCode);
}

void CodecRecorder::OnStreamChangedCb(OH_AVCodec* codec, OH_AVFormat* format, void* userData)
{
    (void)codec;
    (void)format;
    // 上游 MediaCodec format-changed 的等价真信号（surface 输入下首帧到达/编码器格式落定触发）：
    // 编码器确实跑起来的证据，健康判定第一格（videoTrackAdded）吃它。只置位不读 format 键。
    CodecRecorder* self = static_cast<CodecRecorder*>(userData);
    std::lock_guard<std::mutex> lock(self->mtx_);
    if (!self->formatChanged_) {
        self->formatChanged_ = true;
        OH_LOG_Print(LOG_APP, LOG_INFO, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG, "gpu record stream changed");
    }
}

void CodecRecorder::OnNeedInputBufferCb(OH_AVCodec* codec, uint32_t index, OH_AVBuffer* buffer, void* userData)
{
    (void)codec;
    (void)index;
    (void)buffer;
    (void)userData;
    // surface 输入模式不消费输入 buffer（帧由 EGL 编码面送入）
}

void CodecRecorder::OnNewOutputBufferCb(OH_AVCodec* codec, uint32_t index, OH_AVBuffer* buffer, void* userData)
{
    (void)codec;
    CodecRecorder* self = static_cast<CodecRecorder*>(userData);
    self->HandleOutputBuffer(index, buffer);
}

void CodecRecorder::HandleOutputBuffer(uint32_t index, OH_AVBuffer* buffer)
{
    std::lock_guard<std::mutex> lock(mtx_);
    if (codec_ == nullptr) {
        return; // Stop 已摘走编码器：迟到回调安全返回（buffer 随 Destroy 回收）
    }
    if (writeFailed_) {
        // muxer 已失败：不再尝试写样（文件不可续），只释放输出 buffer 等页面停录
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    OH_AVCodecBufferAttr attr;
    if (buffer == nullptr || OH_AVBuffer_GetBufferAttr(buffer, &attr) != AV_ERR_OK) {
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    if ((attr.flags & AVCODEC_BUFFER_FLAGS_EOS) != 0) {
        eosSeen_ = true;
        eosCv_.notify_all();
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    // PTS：落**网格**（core/EncoderPts 的 native 同式）——只取真实时钟会因帧到达抖动
    // 凑不出公共帧长（成片 r_frame_rate 报 90000/1）；只按帧序号又会把 24※ 这类近似档写长
    // （31.85s 录成 34.21s）。口径 = 网格步长取目标 fps、网格位置取真实 elapsed，
    // 源慢于名义时由自适应接管（PTS=elapsed，帧长恒定无空洞）。无 B 帧前提不变。
    const int64_t elapsedNs = (NowUs() - startUs_) * 1000;
    const int64_t stepNs = GridStepNs(fps_);
    int64_t ptsNs = elapsedNs;
    if (stepNs > 0) {
        ptsNs = elapsedNs <= 0 ? 0 : (elapsedNs / stepNs) * stepNs;
        if (frameIndex_ > 0 && elapsedNs > static_cast<int64_t>(frameIndex_) * stepNs) {
            ptsNs = elapsedNs; // 源慢于名义：自适应接管
        }
        if (ptsNs < lastPtsNs_) {
            ptsNs = lastPtsNs_; // 网格位单调守卫（允许同格多帧，随后 µs 守卫再拉开）
        }
        lastPtsNs_ = ptsNs;
    }
    int64_t ptsUs = ptsNs / 1000;
    if (ptsUs <= lastPtsUs_) {
        ptsUs = lastPtsUs_ + 1;
    }
    frameIndex_++;
    attr.pts = ptsUs;
    if (OH_AVBuffer_SetBufferAttr(buffer, &attr) != AV_ERR_OK) {
        // 回写失败 → muxer 将拿到错误时间轴，按写失败中止（不把坏样写进文件）
        lastError_ = "pts-set";
        writeFailed_ = true;
        eosCv_.notify_all(); // 唤醒 Stop 的 EOS 等待（writeFailed 谓词）
        OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
            "set buffer attr(pts) failed, abort recording");
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    if (muxer_ == nullptr || track_ < 0) {
        lastError_ = "muxer-missing";
        writeFailed_ = true;
        eosCv_.notify_all(); // 唤醒 Stop 的 EOS 等待（writeFailed 谓词）
        OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
            "muxer track missing during recording, abort");
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    const OH_AVErrCode writeRet = OH_AVMuxer_WriteSampleBuffer(muxer_, static_cast<uint32_t>(track_), buffer);
    if (writeRet != AV_ERR_OK) {
        // 写失败即中止：停止送样，错误如实带回 ArkTS（页面轮询 isGpuRecording=false 后收尾）
        lastError_ = "muxer-write";
        writeFailed_ = true;
        eosCv_.notify_all(); // 唤醒 Stop 的 EOS 等待（writeFailed 谓词）
        OH_LOG_Print(LOG_APP, LOG_ERROR, WOTA_LOG_DOMAIN, WOTA_RECORD_TAG,
            "muxer write failed ret=%{public}d, abort recording", static_cast<int>(writeRet));
        OH_VideoEncoder_FreeOutputBuffer(codec_, index);
        return;
    }
    lastPtsUs_ = ptsUs;
    samples_++; // 仅成功写入自增
    writtenBytes_ += static_cast<int64_t>(attr.size);
    OH_VideoEncoder_FreeOutputBuffer(codec_, index);
}
