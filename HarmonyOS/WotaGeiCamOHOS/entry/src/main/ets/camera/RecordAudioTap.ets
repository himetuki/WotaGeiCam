/**
 * 录制音轨麦克风采集（平台件）——上游 AudioFeeder 的 OHOS 面（2026-11-02）：
 * AudioCapturer(MIC) 48kHz 立体声 S16LE → **readData 事件**逐块 → NAPI pushAudioPcm →
 * native AAC 编码 + muxer 音轨（codec_recorder 的 PushAudioPcm）。
 *
 * 采集面用 `on('readData')`（API 11 起的正式面）而不是 20ms 定时 `read()`：
 * 后者自 API 11 起 deprecated，且轮询在块到达不均匀时会漏块/堆积。
 *
 * 边界：只做采集与喂入；编码/封装全在 native。启动失败/未授权静默（音量表同姿态）——
 * 音轨是增益功能，绝不阻塞录制（视频照录，无音轨）。stop 幂等。
 */
import { audio } from '@kit.AudioKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { Diag } from '../diag/Diag';

/** native 喂入口（**动态加载**：GlLibBridge 静态 import 会把 libentry.so 拖进纯测闭包，
 *  与 ClipExporter「UI 层不得静态 import 桥」同一 load-order 纪律） */
type PushFn = (pcm: ArrayBuffer) => string;
let pushFn: PushFn | undefined = undefined;

const TAG: string = 'WotaRecordAudio';

export class RecordAudioTap {
  private static capturer: audio.AudioCapturer | undefined = undefined;
  private static enabled: boolean = false;
  /** readData 监听器（off 必须用同一引用） */
  private static dataHandler: ((buf: ArrayBuffer) => void) | undefined = undefined;

  private static options(): audio.AudioCapturerOptions {
    return {
      streamInfo: {
        samplingRate: audio.AudioSamplingRate.SAMPLE_RATE_48000,
        channels: audio.AudioChannel.CHANNEL_2,
        sampleFormat: audio.AudioSampleFormat.SAMPLE_FORMAT_S16LE,
        encodingType: audio.AudioEncodingType.ENCODING_TYPE_RAW
      },
      capturerInfo: {
        source: audio.SourceType.SOURCE_TYPE_MIC,
        capturerFlags: 0
      }
    };
  }

  /** 起采集并把 PCM 喂进 native 音轨（幂等；失败静默只记 W，不阻塞录制） */
  static start(): void {
    if (RecordAudioTap.enabled || RecordAudioTap.capturer !== undefined) {
      return;
    }
    RecordAudioTap.enabled = true;
    if (pushFn === undefined) {
      import('./GlLibBridge').then((m): void => {
        pushFn = m.pushAudioPcm;
      }).catch((e: Object): void => {
        Diag.w(TAG, `record audio bridge load failed: ${e}`);
      });
    }
    audio.createAudioCapturer(RecordAudioTap.options()).then((cap: audio.AudioCapturer): void => {
      if (!RecordAudioTap.enabled) {
        cap.release().catch((): void => {
        });
        return;
      }
      RecordAudioTap.capturer = cap;
      const handler: (buf: ArrayBuffer) => void = (buf: ArrayBuffer): void => {
        if (!RecordAudioTap.enabled || RecordAudioTap.capturer !== cap) {
          return;
        }
        const fn: PushFn | undefined = pushFn;
        if (fn === undefined) {
          return; // 桥未就绪（首个块前动态加载未落地）：丢一块，不致命
        }
        try {
          fn(buf);
        } catch (e) {
          Diag.w(TAG, `record audio push failed: ${e}`);
        }
      };
      RecordAudioTap.dataHandler = handler;
      try {
        cap.on('readData', handler);
      } catch (e) {
        Diag.w(TAG, `record audio readData listener failed: ${e}`);
        RecordAudioTap.teardown();
        return;
      }
      cap.start().then((): void => {
        // start 在途时 stop 已收口：capturer 已被清空并 teardown
      }).catch((e: BusinessError): void => {
        Diag.w(TAG, `record audio start failed: ${e.code} ${e.message}`);
        RecordAudioTap.teardown();
      });
    }).catch((e: BusinessError): void => {
      Diag.w(TAG, `record audio create failed: ${e.code} ${e.message}`);
      RecordAudioTap.enabled = false;
    });
  }

  /** 停采集（幂等；与起路竞争也收口，不压录制收尾） */
  static stop(): void {
    RecordAudioTap.enabled = false;
    RecordAudioTap.teardown();
  }

  private static teardown(): void {
    const cap: audio.AudioCapturer | undefined = RecordAudioTap.capturer;
    const handler: ((buf: ArrayBuffer) => void) | undefined = RecordAudioTap.dataHandler;
    RecordAudioTap.capturer = undefined;
    RecordAudioTap.dataHandler = undefined;
    if (cap !== undefined) {
      if (handler !== undefined) {
        try {
          cap.off('readData', handler);
        } catch (e) {
          // 已释放/未注册：忽略
        }
      }
      cap.stop().catch((): void => {
      });
      cap.release().catch((): void => {
      });
    }
  }
}
