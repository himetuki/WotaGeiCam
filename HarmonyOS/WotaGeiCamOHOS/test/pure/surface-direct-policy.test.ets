/**
 * 鸿蒙端 XComponent SURFACE 硬件直出策略与健康守卫单测 + 接线守卫。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  DisplayHealthSnapshot,
  PreviewRenderMode,
  SurfaceDirectHealthGuard,
  parseDisplayHealth,
  resolveUseSurfaceDirect
} from '../../entry/src/main/ets/core/SurfaceDirectPolicy';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/pages/Settings.ets'))) {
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

// ------------------------------------------------------------------ 生效判定

test('直出生效判定_仅GPU开启非分屏未降级时生效', () => {
  assertTrue(resolveUseSurfaceDirect(PreviewRenderMode.GPU, true, false, 0, false));
  assertFalse(resolveUseSurfaceDirect(PreviewRenderMode.DIRECT, true, false, 0, false));
  assertFalse(resolveUseSurfaceDirect(PreviewRenderMode.GPU, false, false, 0, false));
  assertFalse(resolveUseSurfaceDirect(PreviewRenderMode.GPU, true, true, 0, false));
  assertFalse(resolveUseSurfaceDirect(PreviewRenderMode.GPU, true, false, 0.001, false));
  assertFalse(resolveUseSurfaceDirect(PreviewRenderMode.GPU, true, false, 0, true));
});

// ------------------------------------------------------------------ 健康串解析

test('上屏健康串解析_合法五段与非法串', () => {
  const ok: DisplayHealthSnapshot | undefined = parseDisplayHealth('1,0,0,120,120');
  assertTrue(ok !== undefined);
  assertTrue(ok!.ready);
  assertEq(0, ok!.createErr);
  assertEq(0, ok!.swapDrops);
  assertEq(120, ok!.swappedFrames);
  assertEq(120, ok!.consumedFrames);

  const bad: DisplayHealthSnapshot | undefined = parseDisplayHealth('0,12288,2,10,30');
  assertTrue(bad !== undefined);
  assertFalse(bad!.ready);
  assertEq(0x3000, bad!.createErr);
  assertEq(2, bad!.swapDrops);
  assertEq(10, bad!.swappedFrames);
  assertEq(30, bad!.consumedFrames);

  assertEq(undefined, parseDisplayHealth(''));
  assertEq(undefined, parseDisplayHealth('1,0,0,0'));
  assertEq(undefined, parseDisplayHealth('1,x,0,0,0'));
  assertEq(undefined, parseDisplayHealth('1,0,NaN,0,0'));
});

// ------------------------------------------------------------------ 健康守卫状态机

test('健康守卫_EGL建面失败立刻降级且只触发一次', () => {
  const g: SurfaceDirectHealthGuard = new SurfaceDirectHealthGuard();
  assertFalse(g.degraded);
  assertTrue(g.onWindowSurfaceCreateFailed(0x3000));
  assertTrue(g.degraded);
  assertEq('egl_create_failed_0x3000', g.degradeReason);
  assertFalse(g.onWindowSurfaceCreateFailed(0x3000));
  assertFalse(g.onWindowSwapDropped(100));
  assertFalse(g.onDisplayStall(true));
  g.reset();
  assertFalse(g.degraded);
  assertEq('', g.degradeReason);
});

test('健康守卫_短窗连续swap失败降级_窗口外过期不累计', () => {
  const g: SurfaceDirectHealthGuard = new SurfaceDirectHealthGuard(10000, 2, 2);
  // 窗口外：0ms 与 15000ms 相隔 > 10000ms，不应累计触发
  assertFalse(g.onWindowSwapDropped(0));
  assertFalse(g.onWindowSwapDropped(15000));
  assertFalse(g.degraded);
  // 窗口内：15000ms 与 18000ms 相隔 3000ms，达到 2 次触发降级
  assertTrue(g.onWindowSwapDropped(18000));
  assertTrue(g.degraded);
  assertEq('window_swap_dropped', g.degradeReason);
});

test('健康守卫_出帧但上屏停滞连续两次降级_健康回调清零计数', () => {
  const g: SurfaceDirectHealthGuard = new SurfaceDirectHealthGuard();
  assertFalse(g.onDisplayStall(true));
  g.onDisplayHealthy();
  // 计数被清零：再卡一次不降级
  assertFalse(g.onDisplayStall(true));
  assertFalse(g.degraded);
  // 再卡一次（连续 2 次）触发降级
  assertTrue(g.onDisplayStall(true));
  assertTrue(g.degraded);
  assertEq('display_stall_with_surface', g.degradeReason);

  const g2: SurfaceDirectHealthGuard = new SurfaceDirectHealthGuard();
  assertFalse(g2.onDisplayStall(false));
  assertTrue(g2.onDisplayStall(false));
  assertEq('display_stall_no_surface', g2.degradeReason);
});

// ------------------------------------------------------------------ 源码接线守卫

test('接线_设置页顺序_默认渲染模式在硬件直出上方并入门槛上方', () => {
  const st: string = sourceText('entry/src/main/ets/pages/Settings.ets');
  const start: number = st.indexOf('private recordGroup()');
  const arcPos: number = st.indexOf('光弧（24/25fps）', start);
  const renderPos: number = st.indexOf('默认渲染模式', start);
  const directPos: number = st.indexOf('Surface 硬件直出', start);
  const mergePos: number = st.indexOf('补弧死区', start);
  assertTrue(start >= 0 && arcPos > start, '光弧行在册');
  assertTrue(renderPos > arcPos, '默认渲染模式在光弧行下方');
  assertTrue(directPos > renderPos, 'Surface 硬件直出在默认渲染模式下方');
  assertTrue(mergePos > directPos, '补弧死区（并入门槛）在 Surface 硬件直出下方');
  assertTrue(st.indexOf('this.settings.surfaceViewDirect = on;') >= 0 &&
    st.indexOf('this.settings.surfaceViewDirect, true,') >= 0,
    '开关读写 settings.surfaceViewDirect 且默认开启');
});

test('接线_SettingsStore与Camera页面硬件直出/低刷守卫', () => {
  const store: string = sourceText('entry/src/main/ets/ui/SettingsStore.ets');
  assertTrue(store.indexOf("'surface_view_direct'") >= 0, 'SettingsStore 持久键在册');
  assertTrue(store.indexOf('.surfaceViewDirect') >= 0, 'CameraSettings 字段在册');

  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('XComponentType.TEXTURE') >= 0, '降级/关闭时切回 TEXTURE XComponent');
  assertTrue(cam.indexOf('this.useSurfaceDirect()') >= 0, '渲染分支由硬件直出策略决定');
  assertTrue(cam.indexOf('this.onCameraSurfaceLoaded()') >= 0, 'XComponent onLoad 走统一重建入口');
  assertTrue(cam.indexOf('this.checkDisplayHealth(now)') >= 0, '状态定时器每秒巡检健康串');
  assertTrue(cam.indexOf('this.surfaceHealthGuard') >= 0, 'SurfaceDirectHealthGuard 接入页面');
  assertTrue(cam.indexOf('.onTouch((_event: TouchEvent)') >= 0, '根容器触摸唤醒低刷态');
  assertTrue(cam.indexOf('this.setUiIdleLowRate(') >= 0, '空闲低刷切换入口在册');
  assertTrue(cam.indexOf('this.applyExpectedFps()') >= 0, 'XComponent 期望帧率下发给 native');
});
