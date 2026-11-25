/**
 * 毛玻璃底板守卫（对齐 Android「清晰主预览 + HUD 霜底板」口径）：
 * ① 不再有 frost 成功就提前 return 跳过主 pass；② setFrostBoards 三处在册；
 * ③ 底板数量 0 不叠加；④ 主 pass 仍调 SyncEffect()。
 * 只用 codeOnly 后的源码钉结构，注释里的旧口径不算证据。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/cpp/gl_render.cpp'))) {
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

test('frost不再提前return跳过主pass', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  const start: number = cpp.indexOf('void WotaGlRender(');
  const end: number = cpp.indexOf('void WotaGlDestroy(', start);
  const render: string = start >= 0 ? cpp.substring(start, end > start ? end : cpp.length) : '';
  assertTrue(render.indexOf('SyncEffect();') >= 0, '主预览必须同步效果槽');
  assertTrue(render.indexOf('if (g_frostRequested && !g_frostBoards.empty()) {') >= 0,
    '霜链只在有底板时运行，成功后只叠板');
  assertTrue(render.indexOf('const bool refresh = newFrameConsumed || g_frostResultTex == 0 || sizeChanged;') >= 0,
    '模糊 RT 只在新帧/首帧/尺寸变化时重算（vsync 重画不重复跑高斯）');
  assertTrue(render.indexOf('DrawFrostBoards();') >= 0, '底板叠加调用必须在册');
  assertEq(render.indexOf('g_frostDisplay'), -1, '不得保留整屏霜直通路径');
  assertTrue(render.indexOf('MaybeDrawEncoderPass(newFrameConsumed, frameTs);') >= 0,
    '编码 pass 仍在上屏 swap 后照常执行');
});

test('setFrostBoards三处在册', () => {
  const dts: string = sourceText('entry/src/main/cpp/types/libentry/index.d.ts');
  const bridge: string = sourceText('entry/src/main/ets/camera/GlLibBridge.ets');
  const napi: string = sourceText('entry/src/main/cpp/napi_init.cpp');
  assertTrue(dts.indexOf('export const setFrostBoards: (spec: string) => void;') >= 0, 'd.ts 声明');
  assertTrue(bridge.indexOf('export function setFrostBoards(spec: string): void') >= 0 &&
    bridge.indexOf('glLib.setFrostBoards(spec);') >= 0, 'ArkTS 桥转发');
  assertTrue(napi.indexOf('{"setFrostBoards", nullptr, SetFrostBoards,') >= 0, 'NAPI 注册');
});

test('底板数量0不叠加且不清屏', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('if (g_frostRequested && !g_frostBoards.empty()) {') >= 0,
    '空表不得运行霜链或叠加');
  const start: number = cpp.indexOf('void DrawFrostBoards()');
  const end: number = cpp.indexOf('FrostProgram g_glowCopy;', start);
  const draw: string = start >= 0 ? cpp.substring(start, end > start ? end : cpp.length) : '';
  assertTrue(draw.indexOf('g_frostBoards.empty()') >= 0, '绘制入口自身也守卫空表');
  assertEq(draw.indexOf('glClear('), -1, '叠板绝不能清掉主预览');
  assertTrue(draw.indexOf('glBindFramebuffer(GL_FRAMEBUFFER, 0);') >= 0, '只画默认 framebuffer');
});

test('主pass仍调SyncEffect且霜板不乘letterbox', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  const start: number = cpp.indexOf('void WotaGlRender(');
  const end: number = cpp.indexOf('void WotaGlDestroy(', start);
  const render: string = start >= 0 ? cpp.substring(start, end > start ? end : cpp.length) : '';
  assertTrue(render.indexOf('SyncEffect();') >= 0, '正常主 pass 的 SyncEffect 不得删除');
  assertTrue(render.indexOf('glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);') >= 0, '主 program 仍画全屏预览');
  assertTrue(cpp.indexOf('g_frostBoard.uBoardNdc, cx, cy, halfW, halfH') >= 0,
    '底板 NDC 只由窗口宽高换算');
  assertEq(cpp.indexOf('g_frostBoard.uFit'), -1, '底板 program 不得参与 letterbox');
});
