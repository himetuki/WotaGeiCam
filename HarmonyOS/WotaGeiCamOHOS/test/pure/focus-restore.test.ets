/**
 * 点按对焦超时恢复守卫（2026-11-23）。
 *
 * 上游事实（Camera2Engine.kt）：点按后 TAP_RESTORE_MS=4500 把 AF 模式与测光区域
 * 恢复全幅；锁定分支取消恢复；锁定入口立刻 engageFocusLock，解锁立刻 releaseFocusLock。
 *
 * 鸿蒙真机缺陷（本守卫要防回退的三件事）：
 * ① 点按后 focusPoint 永久留在总线 —— 之后每次 applyParams 都把镜头拽回旧点，
 *    连续对焦不再跟画面；
 * ② 锁定/解锁只改总线不 applyParams —— 双击后要等下一次参数变更才生效（假开关）；
 * ③ 锁定分支仍消费旧 tapPoint —— RequestApplier 先写锚点、随后被旧点覆盖。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sourceText(rel: string): string {
  return codeOnly(readFileSync(resolve(srcRoot(), rel), 'utf8'));
}

test('点按后4_5秒恢复_锁定竞态让位', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('const FOCUS_RESTORE_MS: number = 4500;') >= 0,
    '恢复时长与上游 TAP_RESTORE_MS 逐值一致');
  assertTrue(cam.indexOf('this.scheduleFocusRestore();') >= 0,
    '点按路径必须排恢复计时');
  assertTrue(cam.indexOf('}, FOCUS_RESTORE_MS);') >= 0,
    '计时器读同一常量（不许散写 4500）');
  assertTrue(cam.indexOf('this.focusRestoreTimer = -1;\n      if (this.params.focusLocked.value) {') >= 0,
    '超时回调先查锁定（4.5s 窗口内上锁不许被超时拉回）');
  assertTrue(cam.indexOf('this.params.focusPoint.value = undefined;\n      this.engine.resetTapFocus();') >= 0,
    '超时同时清总线点与硬件区域（只清其一都会留下旧焦点）');
});

test('锁定即刻下发_且不吃旧点按点', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.cancelFocusRestore();\n    this.params.focusPoint.value = undefined;\n    this.applyParamsFromPills();') >= 0,
    '上锁：取消恢复 + 清旧点 + 立即下发');
  const applier: string = sourceText('entry/src/main/ets/camera/RequestApplier.ets');
  assertTrue(applier.indexOf('if (p.tapPoint !== undefined && !p.focusLocked) {') >= 0,
    '锁定分支不得再消费 tapPoint（否则锚点被旧点覆盖）');
});

test('解锁释放区域并立即恢复AF模式', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const release: number = cam.split('this.releaseFocusRegion();').length - 1;
  assertTrue(release >= 2, '长按解锁与胶囊解锁共用 releaseFocusRegion（实际 ' + release + ' 处）');
  assertTrue(cam.indexOf('this.params.focusLocked.value = false;\n      this.releaseFocusRegion();\n      this.applyParamsFromPills();') >= 0,
    '解锁后立即下发，AF 模式从 LOCKED 退回总线档');
  assertTrue(cam.indexOf('this.cancelFocusRestore();') >= 0 &&
    cam.indexOf('this.hideFocusMark();\n    this.cancelFocusRestore();') >= 0,
    '离页取消恢复计时');
});

test('引擎复位到画面中心_失败只记W不阻断', () => {
  const eng: string = sourceText('entry/src/main/ets/camera/GlCameraEngine.ets');
  assertTrue(eng.indexOf('resetTapFocus(): void {') >= 0, '引擎提供区域复位入口');
  assertTrue(eng.indexOf('const center: camera.Point = { x: 0.5, y: 0.5 };') >= 0,
    '中心点即 OHOS 平台默认测光语义（无清除区域 API）');
  assertTrue(eng.indexOf('session.setFocusPoint(center);') >= 0, '对焦区域回中');
  assertTrue(eng.indexOf('session.setMeteringPoint(center);') >= 0, '测光区域回中');
});
