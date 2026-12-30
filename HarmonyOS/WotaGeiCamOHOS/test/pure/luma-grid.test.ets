/**
 * 局部亮度网格与明暗自适应纯逻辑测试（对齐上游 LumaGridMath.kt 行为）+ 接线守卫。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { LumaGrid, LumaGridMath } from '../../entry/src/main/ets/core/LumaGridMath';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/core/LumaGridMath.ets'))) {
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

test('LumaGrid 构造校验与 at 钳制与 mean', () => {
  let threw: boolean = false;
  try {
    new LumaGrid(0, 2, []);
  } catch (e) {
    threw = true;
  }
  assertTrue(threw, 'cols <= 0 必须抛错');
  threw = false;
  try {
    new LumaGrid(2, 2, [1, 1]);
  } catch (e) {
    threw = true;
  }
  assertTrue(threw, '长度不符必须抛错');
  const g: LumaGrid = new LumaGrid(2, 2, [0, 0.5, 0.75, 1]);
  assertEq(0, g.at(-5, -3));
  assertEq(1, g.at(99, 99));
  assertEq(0.75, g.at(0, 1));
  assertEq(0.5625, g.mean());
});

test('fromGlRgbaBottomUp Y 翻转与 Rec.709 亮度', () => {
  // 2×2 帧：GL 左下角像素 (x=0, glY=0) 为纯白，其余纯黑
  const rgba: Uint8Array = new Uint8Array(16);
  rgba[0] = 255;
  rgba[1] = 255;
  rgba[2] = 255;
  rgba[3] = 255;
  const grid: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(rgba, 2, 2, 2, 2);
  // GL 左下 → 屏幕左下（row=1, col=0）亮 1；屏幕左上（row=0, col=0）黑 0
  assertTrue(Math.abs(grid.at(0, 1) - 1) < 1e-6, '亮格≈1，实际=' + grid.at(0, 1));
  assertEq(0, grid.at(0, 0));
  assertEq(0, grid.at(1, 1));
  // 纯红：Rec.709 0.2126
  const red: Uint8Array = new Uint8Array([255, 0, 0, 255]);
  const rg: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(red, 1, 1, 1, 1);
  assertTrue(Math.abs(rg.at(0, 0) - 0.2126) < 1e-4, '纯红 Rec.709=0.2126');
  // 纯绿：0.7152
  const green: Uint8Array = new Uint8Array([0, 255, 0, 255]);
  const gg: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(green, 1, 1, 1, 1);
  assertTrue(Math.abs(gg.at(0, 0) - 0.7152) < 1e-4, '纯绿 Rec.709=0.7152');
  // 纯蓝：0.0722
  const blue: Uint8Array = new Uint8Array([0, 0, 255, 255]);
  const bg: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(blue, 1, 1, 1, 1);
  assertTrue(Math.abs(bg.at(0, 0) - 0.0722) < 1e-4, '纯蓝 Rec.709=0.0722');
});

test('fromGlRgbaBottomUp EMA 平滑与 fromFloatGrid 守护', () => {
  const prev: LumaGrid = new LumaGrid(1, 1, [0]);
  const white: Uint8Array = new Uint8Array([255, 255, 255, 255]);
  const next: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(white, 1, 1, 1, 1, prev, 0.55);
  assertTrue(Math.abs(next.at(0, 0) - 0.55) < 1e-4, 'prev=0, cur=1, alpha=0.55 → 0.55');
  // 尺寸不匹配的 prev 被忽略
  const prevWrong: LumaGrid = new LumaGrid(2, 2, [1, 1, 1, 1]);
  const noEma: LumaGrid = LumaGridMath.fromGlRgbaBottomUp(white, 1, 1, 1, 1, prevWrong, 0.55);
  assertTrue(Math.abs(noEma.at(0, 0) - 1) < 1e-6, '无有效 prev 应保留原值≈1');

  assertNull(LumaGridMath.fromFloatGrid(new Float32Array(10), 4, 4), '长度不符返回 null');
  assertNull(LumaGridMath.fromFloatGrid(new Float32Array(16), 0, 4), '非法尺寸返回 null');
  const src: Float32Array = new Float32Array(4);
  src[0] = 0.25;
  src[1] = 1.5;
  src[2] = -0.3;
  src[3] = Number.NaN;
  const fg: LumaGrid | null = LumaGridMath.fromFloatGrid(src, 2, 2);
  assertTrue(fg !== null, '合法长度应返回网格');
  if (fg !== null) {
    assertEq(0.25, fg.at(0, 0));
    assertEq(1, fg.at(1, 0));
    assertEq(0, fg.at(0, 1));
    assertEq(0, fg.at(1, 1));
  }
});

test('sampleRectLuma 全白/全黑/半画面/null/空矩形/黑边加权', () => {
  const white: LumaGrid = new LumaGrid(2, 2, [1, 1, 1, 1]);
  const black: LumaGrid = new LumaGrid(2, 2, [0, 0, 0, 0]);
  assertEq(0, LumaGridMath.sampleRectLuma(0, 0, 100, 100, 0, 0, 100, 100, null), 'null 网格→0');
  assertEq(1, LumaGridMath.sampleRectLuma(0, 0, 100, 100, 0, 0, 100, 100, white), '全覆盖纯白→1');
  assertEq(0, LumaGridMath.sampleRectLuma(0, 0, 100, 100, 0, 0, 100, 100, black), '纯黑→0');
  assertEq(0, LumaGridMath.sampleRectLuma(10, 10, 10, 50, 0, 0, 100, 100, white), '空矩形→0');
  assertEq(0, LumaGridMath.sampleRectLuma(120, 0, 140, 20, 0, 0, 100, 100, white), '完全在预览外→0');
  // 左半 1 / 右半 0：取左半矩形 → 1；右半 → 0
  const split: LumaGrid = new LumaGrid(2, 2, [1, 0, 1, 0]);
  assertEq(1, LumaGridMath.sampleRectLuma(0, 0, 50, 100, 0, 0, 100, 100, split));
  assertEq(0, LumaGridMath.sampleRectLuma(50, 0, 100, 100, 0, 0, 100, 100, split));
  // 控件一半落在预览内（亮度 1）、一半落在黑边 → 0.5
  const half: number = LumaGridMath.sampleRectLuma(50, 0, 150, 100, 0, 0, 100, 100, white);
  assertTrue(Math.abs(half - 0.5) < 1e-4, '跨黑边 50%→0.5，实际=' + half);
});

test('hysteresisBright 双阈值滞回', () => {
  assertEq(0.44, LumaGridMath.BRIGHT_ENTER_THRESHOLD);
  assertEq(0.38, LumaGridMath.BRIGHT_EXIT_THRESHOLD);
  assertFalse(LumaGridMath.hysteresisBright(false, 0.44), '未超过 0.44 不进入亮背景');
  assertTrue(LumaGridMath.hysteresisBright(false, 0.45), '超过 0.44 进入亮背景');
  assertTrue(LumaGridMath.hysteresisBright(true, 0.40), '亮背景 0.40 > 0.38 保持');
  assertFalse(LumaGridMath.hysteresisBright(true, 0.38), '亮背景 <= 0.38 退回暗背景');
  assertTrue(LumaGridMath.hysteresisBright(false, 0.5, 0.45, 0.3));
  assertTrue(LumaGridMath.hysteresisBright(true, 0.35, 0.45, 0.3), '亮背景 0.35 > 退出阈值 0.3 保持亮');
  assertFalse(LumaGridMath.hysteresisBright(true, 0.28, 0.45, 0.3), '亮背景 0.28 <= 退出阈值 0.3 退回暗背景');
});

test('接线_native 16x16 亮度网格与桥守卫', () => {
  const model: string = sourceText('entry/src/main/ets/core/LumaGridMath.ets');
  assertTrue(model.indexOf('@kit.') < 0 && model.indexOf('@ohos.') < 0, '纯逻辑不得依赖平台 Kit');
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('constexpr int kLumaGridCols = 16;') >= 0, '16 列');
  assertTrue(cpp.indexOf('constexpr int kLumaGridRows = 16;') >= 0, '16 行');
  assertTrue(cpp.indexOf('0.2126f * rgba[o] + 0.7152f * rgba[o + 1] + 0.0722f * rgba[o + 2]') >= 0,
    'Rec.709 亮度权重');
  assertTrue(cpp.indexOf('const int screenY = height - 1 - glY;') >= 0, 'Y 翻转');
  assertTrue(cpp.indexOf('void WotaGlSetLumaGridEnabled(bool on)') >= 0 &&
    cpp.indexOf('bool WotaGlGetLumaGridSnapshot(float* out, int capacity)') >= 0,
    'native 两口实现');
  const h: string = sourceText('entry/src/main/cpp/gl_render.h');
  assertTrue(h.indexOf('void WotaGlSetLumaGridEnabled(bool on);') >= 0 &&
    h.indexOf('bool WotaGlGetLumaGridSnapshot(float* out, int capacity);') >= 0,
    '头文件两声明');
  const napi: string = sourceText('entry/src/main/cpp/napi_init.cpp');
  assertTrue(napi.indexOf('{"setLumaGridEnabled", nullptr, SetLumaGridEnabled') >= 0 &&
    napi.indexOf('{"getLumaGridSnapshot", nullptr, GetLumaGridSnapshot') >= 0,
    'napi 注册表两口');
  const bridge: string = sourceText('entry/src/main/ets/camera/GlLibBridge.ets');
  assertTrue(bridge.indexOf('setLumaGridEnabled') >= 0 && bridge.indexOf('getLumaGridSnapshot') >= 0,
    'GlLibBridge 两口转发');
});
