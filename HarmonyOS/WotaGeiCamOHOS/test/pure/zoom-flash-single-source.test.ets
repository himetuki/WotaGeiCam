/**
 * 变焦/闪光单一真源守卫（2026-11-23）。
 *
 * 真机缺陷：Dock 循环直写 engine（applyZoom/applyFlash），参数总线不跟随；之后任意
 * 弹层改动/点按对焦都会走 applySnapshot，按总线里的旧值（1x / OFF）重新下发——
 * 用户点完 2x 或常亮，拖一下 ISO 滑杆就被打回。上游（CameraPills.kt）总线是唯一通道。
 *
 * 本守卫钉住三件事：① 页面动作写总线；② engine 下发后读回会话实际值回写总线；
 * ③ 标签只读总线（订阅刷新）。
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

test('页面动作写总线_变焦写实际值_闪光写TORCH或OFF', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.params.zoom.value = ParamState.of(actual);') >= 0,
    '变焦成功后总线写实际生效倍率（写请求值会在 HAL 钳制后分叉）');
  assertTrue(cam.indexOf('this.params.flash.value = next ? Flash.TORCH : Flash.OFF;') >= 0,
    'Dock 闪光开关写总线');
  assertTrue(cam.indexOf('this.params.flash.value = mode === 3 ? Flash.TORCH') >= 0,
    '四模式弹层写总线');
});

test('engine下发后读回会话真值回写总线', () => {
  const eng: string = sourceText('entry/src/main/ets/camera/GlCameraEngine.ets');
  assertTrue(eng.indexOf('session.getZoomRatio()') >= 0,
    'applyParams 后读会话实际变焦（HAL 钳制不丢）');
  assertTrue(eng.indexOf('params.zoom.value = ParamState.of(actualZoom);') >= 0,
    '实际变焦回写总线');
  assertTrue(eng.indexOf('flashOfMode(session.getFlashMode())') >= 0,
    '实际闪光模式回写总线');
});

test('标签只读总线_订阅刷新', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.params.zoom.subscribe(recompute);') >= 0, '变焦订阅在册');
  assertTrue(cam.indexOf('this.params.flash.subscribe(recompute);') >= 0, '闪光订阅在册');
  assertTrue(cam.indexOf('const zoomVal: number = this.params.zoom.value.value;') >= 0,
    'zoomLabel 从总线取值');
  assertTrue(cam.indexOf('this.flashOn = this.params.flash.value === Flash.TORCH;') >= 0,
    'flashOn 从总线取值');
});
