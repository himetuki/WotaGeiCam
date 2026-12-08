package com.wotagei.cam.record

import android.media.MediaFormat
import android.util.Size
import com.wotagei.cam.core.ArcConvertMode

/**
 * 一次录制的全部编码参数快照（04 文件 §2 契约，字段名与顺序不得改）。
 *
 * 约定：
 * - `width/height/fps` 由上层从设备能力求交后传入（02 文件 §4），本类不做任何机型数值硬编码；
 * - [bitrate] ≤ 0 表示「用户未自设」，引擎按 [BitratePolicy.resolve] 的三段式取自动表/兜底公式；
 * - [sampleRate] 必须先经 [AudioProbe.isSampleRateSupported] 探测（32/44.1/48k 逐档判断）；
 * - [captureRate] 与 [fps] 不相等时走「延时摄影」语义（`setCaptureRate`），v0.0.1 只留通道不开放 UI；
 * - [audioEnabled] = false（静音）或缺 `RECORD_AUDIO` 权限时，两条引擎都完全不初始化音频通路；
 * - [captureAudio] = true 时追加设备内录第二音轨（P2：单 MP4 双 AAC），恒走 MediaCodec 引擎，
 *   与静音互斥（内录×静音=纯视频）。
 */
data class RecordProfile(
    val width: Int,
    val height: Int,
    val fps: Int,
    val captureRate: Float,
    val bitrate: Int,
    val codec: Int,
    val sampleRate: Int,
    val channels: Int = 2,
    val audioBitrate: Int = BitratePolicy.AUDIO_BITRATE,
    val audioEnabled: Boolean,
    val orientationHint: Int,
    val mirrored: Boolean,
    val useGpu: Boolean,
    /**
     * 该档是不是 NTSC 非整数帧率（23.976/29.97/59.94，相机只给得到※近似档）。
     *
     * 链上 fps 仍是 Int（本字段默认 false ⇒ 既有构造点零影响）；它只告诉 GL 编码支路
     * 「网格步长改查 [com.wotagei.cam.camera.ntscGridStepNs]」，不碰相机请求、不碰容器帧率声明。
     * 由 CameraScreen 建 profile 时按 `!fps.exact` 填（无固定档 ⇒ 走 NTSC 近似）。
     */
    val fpsNtsc: Boolean = false,
    /**
     * 强制 24/25fps 在无原生精确档设备上的录制期转换（null = 不转换，按既有口径）。
     * 非 null 时 [com.wotagei.cam.record.Recorders.useCodecEngine] 强制走 MediaCodec 引擎
     * （MediaRecorder 面输入无法拒帧），且 GL 编码支路按该模式抽帧/补弧。
     */
    val arcConvert: ArcConvertMode? = null,
    /**
     * 设备内录（AudioPlaybackCapture）第二音轨（P2：单 MP4 双 AAC，环境轨先 add、内录轨后 add）。
     * true 时强制走 [com.wotagei.cam.record.Recorders.useCodecEngine] 的 MediaCodec 引擎
     * （MediaRecorder 无多音轨能力）；与静音互斥——「内录×静音=纯视频」（audioEnabled 优先，
     * 由 CameraScreen.buildProfile 落地）。会话健康与否在**录制开始时**由 controller 态决定，
     * 录制中撤销=内录轨提前 EOS，不中断录制。
     */
    val captureAudio: Boolean = false,
    /**
     * 环境音降噪档（2026-10-26）：非 OFF 时环境音必须走 AudioFeeder 才能挂 NoiseSuppressor，
     * 因此该字段同时决定引擎选型（见 [Recorders.useCodecEngine]）。
     */
    val audioDenoise: com.wotagei.cam.core.AudioDenoise = com.wotagei.cam.core.AudioDenoise.OFF,
    /**
     * 满窗快门组（1/24@24、1/25@25；25fps 选 1/24 被钳成 40ms 同命中）：
     * 曝光占满整帧，成片节奏完全由交付侧与编码器是否丢帧决定。
     *
     * 置 true 时本档由自研管线承担（见 [Recorders.useCodecEngine]）——MediaRecorder 既设不了
     * 编码器实时档（反压无处防），也没有帧账可自证"给了多少帧、丢在哪一格"。默认 false ⇒
     * 其它档位的引擎选型与行为逐字不变。
     */
    val fullWindowCadence: Boolean = false,
    /**
     * CLCA-ASW L2（2026-12-07 真实速度定版）：满窗组的视频 PTS 按**实际帧长**均匀落戳。
     *
     * 不写标称 24.000/25.000，不压缩真实时长；有音轨/无音轨同一口径。
     * false 或 [cadenceRetimeStepNs] <= 0 时保持旧的自适应墙钟口径。
     */
    val cadenceRetime: Boolean = false,
    /**
     * 均匀落戳的步长（ns），来自探测到的实际帧长（如 42.07ms/40.41ms）。
     * <=0 ⇒ 关闭均匀落戳，绝不回退到标称步长（避免 1% 加减速）。
     */
    val cadenceRetimeStepNs: Long = 0L,
    /**
     * 录制期 MEND 的取亮方式（2026-12-07 plan36）：SELECT=带死区的标准 MEND；MAX=Max 变亮，
     * 死区恒 0。只在 [arcConvert] 非 null 时生效；放在末尾避免既有命名构造点受影响。
     */
    val arcMergeMode: ArcMergeMode = ArcMergeMode.SELECT,
    /**
     * L3-B1 弧焊缝（实验，默认关）：编码前用历史帧高光桥接 0.5~3px 的细缝。
     * 开关在高级/实验功能落地前先由设置层持有，关闭时引擎不创建任何焊缝资源。
     */
    val arcWeld: Boolean = false,
    /** L3 桥接半径（像素）；仅 [arcWeld] 为 true 时下发，默认 1.5。 */
    val arcWeldG: Float = 1.5f,
    /** L3 高光阈值（0..1）；仅 [arcWeld] 为 true 时下发，默认 0.55。 */
    val arcWeldThreshold: Float = 0.55f,
    /** L3 同位置前后帧差门限（0..1）；默认 0.06，压静态高光。 */
    val arcWeldMotion: Float = 0.06f
) {
    companion object {
        /** 参数表 `codec` 取值：与 MediaRecorder.VideoEncoder / MediaCodec mime 双向映射 */
        const val CODEC_H264 = 0
        const val CODEC_HEVC = 1

        /** 录制时长短于此值按废片处理：删文件 + 删 pending 记录（04 文件 §5.4） */
        const val MIN_KEEP_MS = 1_000L
    }

    /** 相机输出面尺寸：DIRECT 模式会话参数、GPU 模式 viewport 参数 */
    val size: Size get() = Size(width, height)

    val hevc: Boolean get() = codec == CODEC_HEVC

    /** MediaCodec 路径的 mime（HEVC 能力由 [CodecRecorder] 用 CodecCapabilities 校验后回退 H264） */
    val videoMime: String get() = if (hevc) MediaFormat.MIMETYPE_VIDEO_HEVC else MediaFormat.MIMETYPE_VIDEO_AVC

    /** 延时摄影：录得快、放得慢（captureRate = 实际采集帧率，fps = 容器声明帧率） */
    val timeLapse: Boolean get() = captureRate > 0f && captureRate.toInt() != fps

    /** 是否需要初始化音频通路（静音或无权限时上层把 audioEnabled 置 false，这里再做一次数值合法性判断） */
    val audioUsable: Boolean
        get() = audioEnabled && sampleRate > 0 && channels > 0

    /** 三段式落地后的编码器码率 */
    fun effectiveBitrate(): Int = BitratePolicy.resolve(bitrate, width, height, fps, hevc)
}

/**
 * 纯函数：容器里该写多少度（04 文件 §2）。输入全部来自 CameraCharacteristics 与显示状态，无机型常量。
 *
 * 两条渲染路径喂给编码器的都是**缓冲原样帧**（GPU 的编码 pass 只抵消 `SurfaceTexture` 矩阵自带的旋转、
 * 不做转正也不镜像，见 camera/GlRenderEngine.buildTexCoords；DIRECT 由 Camera2 直连编码器面，本来就是原样帧），
 * 所以「画面转正多少」这件事完全落在容器角上，两条路径同一个公式：
 * `sensorOrientation − 显示旋转`，即 `SENSOR_ORIENTATION` 减去当前显示旋转角（官方定义的转正角）。
 *
 * 前置镜头（2026-10-27 前摄方向缺陷修正）：官方 Camera1/Camera2 的前摄转正角是
 * `360° − ((SENSOR_ORIENTATION + 显示旋转) % 360)`，与后摄的 `sensor − 显示` 不是同一条式子。
 * 本工程只喂 `sensor − 显示` 会让前摄成片**上下颠倒**（WIKO/华为实测：预览已按镜像+转正正确，
 * 回放却要再翻半圈）。整理后前摄式 = `sensor − 显示 + 180°`，所以这里只加一个 180° 分支。
 * 文件里存的仍是未镜像的原样帧（镜像只作用在预览侧），符合相机惯例。
 * 真机 WIKO GAR-AN60 横屏（sensor=90、显示=90）录出 1920x1080 + 容器角 0，成片容器不带 rotation。
 *
 * 本函数输出的是**显示所需旋转角**语义（与 `MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION` 同口径）；
 * 它与 `MediaMuxer.setOrientationHint` 的约定关系由 `exportOrientationHint` 单一承载——真机实测若为
 * CCW（`θ` 与 `360−θ`）约定，只改 `ORIENTATION_MUXER_CCW` 一个常量即可，本函数不受影响。
 *
 * @param sensorOrientation `SENSOR_ORIENTATION`
 * @param deviceDegrees     当前显示旋转（0/90/180/270）
 * @param front             前置镜头：公式多 180°（见上）
 * @param direct            是否 DIRECT（不使用 GPU）渲染模式（不参与取值）
 */
@Suppress("UNUSED_PARAMETER") // `direct` 是契约形参：取值与结果无关（tests 钉住），不可删
fun recordOrientationHint(sensorOrientation: Int, deviceDegrees: Int, front: Boolean, direct: Boolean): Int =
    normalizeDegrees(sensorOrientation - deviceDegrees + if (front) 180 else 0)

private fun normalizeDegrees(degrees: Int): Int = ((degrees % 360) + 360) % 360
