/**
 * 取景数值即时刷新接线守卫（2026-11-25 真机「所有控件点按后数值不更新」结构根因）。
 *
 * 根因两层：
 * 1. `settings: CameraSettings` 是普通 private 对象，不是 @State——只写它、不写任何 @State 的
 *    路径（码率/帧率/画幅）在 ArkUI 里必然不重绘（码率是已证实的确定性缺陷）；
 * 2. `bindParamsLabels()` 只桥接了 11 条流，afMode/stabilize/fps/size/lens/bitrate/refLines
 *    等直接读 `.value` 的控件点完不重绘（对焦/防抖「弹层内变了、Dock 不变」）。
 *
 * 本守卫钉住：所有影响显示的流都订阅并落到 @State 原语；模型函数只读 @State；所有
 * settings 写入点都调 syncParamLabels；ForEach 用内容键。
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

function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sourceText(rel: string): string {
  return codeOnly(readFileSync(resolve(srcRoot(), rel), 'utf8'));
}

function sliceBetween(src: string, startNeedle: string, endNeedle: string): string {
  const start: number = src.indexOf(startNeedle);
  if (start < 0) {
    return '';
  }
  const end: number = src.indexOf(endNeedle, start + startNeedle.length);
  return end < 0 ? src.substring(start) : src.substring(start, end);
}

test('全量流订阅_对焦防抖帧率画幅码率参考线都在册', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private bindParamsLabels(', 'private bindExposureTelemetry(');
  assertTrue(body.length > 0, 'bindParamsLabels 可定位');
  for (const stream of ['afMode', 'focusLocked', 'stabilize', 'fps', 'size', 'lens', 'bitrate',
    'refLines', 'levelEnabled', 'manualFocusDiopter']) {
    assertTrue(body.indexOf(`this.params.${stream}.subscribe(recompute);`) >= 0,
      `参数流 ${stream} 必须订阅（否则值变了不重绘）`);
  }
});

test('原语镜像_所有显示字段都有@State', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  for (const field of ['afModeNow', 'focusLockedNow', 'stabilizeNow', 'fpsNow', 'fpsExactNow',
    'zoomNow', 'aeManualNow', 'bitrateNow', 'sizeNow', 'effectNow', 'curveActiveNow']) {
    assertTrue(cam.indexOf(`@State ${field}:`) >= 0, `${field} 必须是 @State（build 只读它）`);
    assertTrue(cam.indexOf(`this.${field} =`) >= 0, `${field} 必须有同步写入点`);
  }
});

test('模型函数只读@State_不直接读settings或StateFlow.value', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const pill: string = sliceBetween(cam, 'private hudPillModel(', 'private hudReadoutModel(');
  const readout: string = sliceBetween(cam, 'private hudReadoutModel(', 'private hudLeftDockModels(');
  assertTrue(pill.length > 0 && readout.length > 0, '两个模型函数可定位');
  for (const body of [pill, readout]) {
    assertEq(body.indexOf('this.settings.'), -1, '模型不得直接读 settings（非 @State）');
  }
  assertEq(pill.indexOf('.value'), -1, '胶囊模型不得直接读 StateFlow.value');
  assertEq(readout.indexOf('.value'), -1, '读数模型不得直接读 StateFlow.value');
});

test('settings写入点统一走syncParamLabels', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const pickFps: string = sliceBetween(cam, 'private pickFps(', 'private applyGlowParams(');
  assertTrue(pickFps.indexOf('this.syncParamLabels();') >= 0, '帧率写入后同步');
  const pickSize: string = sliceBetween(cam, 'private pickSizeIndex(', 'private zoomHi(');
  assertTrue(pickSize.indexOf('this.syncParamLabels();') >= 0, '画幅写入后同步');
  const pickMonitor: string = sliceBetween(cam, 'private pickMonitor(', 'private applyMonitorParams(');
  assertTrue(pickMonitor.indexOf('this.syncParamLabels();') >= 0, '监看写入后同步');
  const bitrate: string = sliceBetween(cam, "if (this.activePill === 'bitrate')", "if (this.activePill === 'flash')");
  assertTrue(bitrate.indexOf('this.syncParamLabels();') >= 0, '码率写入后同步');
  const curve: string = sliceBetween(cam, 'private onCurveCommit(', 'private applyEffect(');
  assertTrue(curve.indexOf('this.syncParamLabels();') >= 0, '曲线提交后同步（曲线/色调选中态）');
});

test('五容器ForEach用内容键_值变即重建', () => {
  const zones: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const keyed: number = (zones.match(/m\.key\(\)/g) ?? []).length;
  assertTrue(keyed >= 4, '左/右 Dock、读数行、伴随带的条目键都必须含内容');
  assertTrue(zones.indexOf('for (const m of row) {') >= 0 && zones.indexOf('key += (key === \'\' ? \'\' : \',\') + m.key();') >= 0,
    '读数行的行键必须由条目内容键拼成');
});
