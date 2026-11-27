/**
 * 正式录制页麦克风权限守卫（r20 审查）：
 * 双权限 helper 只接开发者页并不算接通；冷装默认开音轨时，正式页必须在起录前取得授权结果。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function sourceText(rel: string): string {
  return readFileSync(resolve(srcRoot(), rel), 'utf8');
}

test('正式页起录接双权限门_关闭录音时不额外索权', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('RecordPermResult, requestCameraPermission, requestRecordPermissions') >= 0,
    '正式 Camera 页必须引入双权限门');
  const toggle: number = cam.indexOf('private toggleRecord(): void');
  const request: number = cam.indexOf('requestRecordPermissions(ctx)', toggle);
  const start: number = cam.indexOf('this.startRecordAfterPermission(ctx, lib, true, perm.mic)', request);
  assertTrue(toggle >= 0 && request > toggle && start > request,
    '起录动作必须先请求权限，再按返回结果进入真正起录口');
  assertTrue(cam.indexOf('if (!this.recordAudioNow)') >= 0 &&
    cam.indexOf('this.startRecordAfterPermission(ctx, lib, false, false)') >= 0,
    '关闭麦克风录音时不得多申请 MIC');
  assertTrue(cam.indexOf('this.stopPending || this.recordPermissionRequesting') >= 0,
    '权限在途必须挡住连点重复起录');
});

test('权限等待后重验页面与相机_MIC拒绝明确提示且不启动采集', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const helper: number = cam.indexOf('private startRecordAfterPermission(');
  assertTrue(helper > 0, '真正起录口在册');
  const body: string = cam.substring(helper, cam.indexOf('private resumeHealthAfterShow', helper));
  assertTrue(body.indexOf('this.disposed || !this.pageVisible || this.stopPending') >= 0,
    '异步权限返回后必须重验页面生命周期');
  assertTrue(body.indexOf("this.engine.deviceStatus() !== DeviceStatus.OPEN_SUCCEED") >= 0,
    '权限等待后必须重验相机');
  assertTrue(body.indexOf('ArcMergeDeadband.deadband, micGranted') >= 0,
    '授权结果必须传给 GlRecorder');
  assertTrue(body.indexOf('this.recordMicGranted = micGranted') >= 0,
    '会话授权必须留存：健康重录要沿用，否则零样本音轨会让 muxer Stop 失败');
  assertTrue(body.indexOf('无麦克风权限，本次仅录视频') >= 0,
    'MIC 拒绝不得只写日志静默丢音轨');

  const recorder: string = sourceText('entry/src/main/ets/camera/GlRecorder.ets');
  assertTrue(recorder.indexOf('microphoneGranted: boolean = false') >= 0,
    '缺省必须是视频-only（漏传授权也不得建零样本音轨）');
  assertTrue(recorder.indexOf('this.audioEnabled = microphoneGranted && AudioSourceStore.readEnabled(ctx)') >= 0 &&
    recorder.indexOf('if (this.audioEnabled) {') >= 0,
    '已知未授权时不得再 create/start AudioCapturer');
  assertTrue(recorder.indexOf('this.audioEnabled ? 1 : 0') >= 0,
    '音轨开关必须传给 native（零样本轨会让 muxer Stop 失败连坐整片）');
});

test('双权限helper逐项返回camera与mic_不能只汇总一个布尔值', () => {
  const gate: string = sourceText('entry/src/main/ets/camera/PermGate.ets');
  assertTrue(gate.indexOf("const perms: Array<Permissions> = ['ohos.permission.CAMERA', 'ohos.permission.MICROPHONE']") >= 0,
    '申请数组必须含 CAMERA 与 MICROPHONE');
  assertTrue(gate.indexOf("result.permissions[i] === 'ohos.permission.CAMERA'") >= 0 &&
    gate.indexOf("result.permissions[i] === 'ohos.permission.MICROPHONE'") >= 0,
    '必须按 permissions/authResults 同下标分别判定');
});
