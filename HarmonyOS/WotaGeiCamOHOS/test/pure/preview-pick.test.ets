/**
 * 预览档选择纯逻辑（2026-11-25「画面模糊」根因回归锚）。
 *
 * 旧实现先按 RGBA_8888 过滤档池，设备 RGBA 只有 720p/480p 时，1080p/4K 请求会静默拿到低清档；
 * 本用例表把「低清 RGBA + 高清 YUV」的现场固化成必须选高清 YUV 的回归锚。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { PreviewCandidate, PreviewSelection, pickPreviewIndex } from '../../entry/src/main/ets/core/PreviewPick';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/core/PreviewPick.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function sourceText(rel: string): string {
  const src: string = readFileSync(resolve(srcRoot(), rel), 'utf8');
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

const RGBA: number = 3;
const YUV: number = 1003;
const TOL: number = 2;

function c(w: number, h: number, f: number): PreviewCandidate {
  return new PreviewCandidate(w, h, f);
}

function must(sel: PreviewSelection | undefined): PreviewSelection {
  if (sel === undefined) {
    throw new Error('expected a selection');
  }
  return sel;
}

test('低清RGBA加高清YUV_请求1080p必须选高清YUV', () => {
  const table: Array<PreviewCandidate> = [
    c(1280, 720, RGBA), c(640, 480, RGBA), c(1920, 1080, YUV), c(3840, 2160, YUV)
  ];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 1920, 1080, TOL, RGBA);
  assertTrue(sel !== undefined, '有解');
  assertEq(2, must(sel).index, '选中 YUV 1080p（旧实现会退 RGBA 720p）');
  assertEq('exact', must(sel).kind, '精确命中');
});

test('同尺寸多格式_优先RGBA直通', () => {
  const table: Array<PreviewCandidate> = [c(1920, 1080, YUV), c(1920, 1080, RGBA)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 1920, 1080, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq(1, must(sel).index, '同尺寸取 RGBA（省一次 CPU YUV→RGBA）');
});

test('请求4K无4K_取不超过请求的最大档并标down', () => {
  const table: Array<PreviewCandidate> = [c(1280, 720, YUV), c(1920, 1080, YUV), c(640, 480, YUV)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 3840, 2160, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq(1, must(sel).index, '取 1080p（不是 720p，也不是首档）');
  assertEq('down', must(sel).kind, '降档必须可被页面如实提示');
});

test('请求720p无720p_取480p而不是更大的1080p', () => {
  const table: Array<PreviewCandidate> = [c(1920, 1080, YUV), c(640, 480, YUV)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 1280, 720, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq(1, must(sel).index, '尺寸优先 = 不超过请求的最大档');
  assertEq('down', must(sel).kind);
});

test('所有档都比请求大_取最小档并标up', () => {
  const table: Array<PreviewCandidate> = [c(3840, 2160, YUV), c(1920, 1080, RGBA)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 1280, 720, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq(1, must(sel).index, '最小可用档');
  assertEq('up', must(sel).kind);
});

test('同等像素按画幅接近度破并列', () => {
  const table: Array<PreviewCandidate> = [c(1280, 960, YUV), c(1280, 720, YUV)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 1920, 1080, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq(1, must(sel).index, '16:9 档优先于 4:3 档（同为不超过请求的 1280 宽）');
});

test('容差命中近似档_exact', () => {
  const table: Array<PreviewCandidate> = [c(4032, 2268, YUV)];
  const sel: PreviewSelection | undefined = pickPreviewIndex(table, 4032, 2270, TOL, RGBA);
  assertTrue(sel !== undefined);
  assertEq('exact', must(sel).kind, 'HAL 近似档按容差命中');
});

test('空表_undefined', () => {
  assertTrue(pickPreviewIndex([], 1920, 1080, TOL, RGBA) === undefined, '空表无解');
});

test('接线_引擎走纯函数且旧格式优先已消失', () => {
  const eng: string = sourceText('entry/src/main/ets/camera/GlCameraEngine.ets');
  assertTrue(eng.indexOf('pickPreviewIndex(candidates, wantSize.width, wantSize.height,') >= 0,
    '引擎必须调纯函数选档');
  assertTrue(eng.indexOf('CameraFormat.CAMERA_FORMAT_RGBA_8888 as number') >= 0,
    'RGBA 只作为同尺寸偏好传入，不再当过滤池');
  assertEq(eng.indexOf('const pool: Array<camera.Profile> = rgba.length > 0 ? rgba : profiles;'), -1,
    '旧的「先过滤 RGBA 档池」必须消失');
  assertEq(eng.indexOf('return hit1080 ?? pool[0];'), -1, '旧的「回退 pool[0]」必须消失');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.engine.previewPickKind()') >= 0,
    '页面必须读实际选档结果做如实提示');
  assertTrue(cam.indexOf('sizeTierShort(actual.width, actual.height)') >= 0,
    '画幅读数按实际尺寸，不得再谎报 1080p');
});

test('YUV喂入面按尺寸重建_并拒绝越界写', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('bool FeedTargetMatches()') >= 0 &&
    cpp.indexOf('g_feedTexW == g_feedW && g_feedTexH == g_feedH') >= 0,
    '喂入面必须记录实际创建尺寸并比对');
  assertEq(cpp.indexOf('if (g_feedImage != nullptr && g_feedWindow != nullptr) {'), -1,
    '旧的「有面就直接返回」必须消失（换画幅后旧面尺寸不符）');
  assertTrue(cpp.indexOf('yuv feed target recreate') >= 0, '尺寸变化必须重建面');
  assertTrue(cpp.indexOf('yuv feed target too small need=') >= 0, '目标面容量护栏在册');
  assertTrue(cpp.indexOf('const int64_t needBytes = static_cast<int64_t>(strideBytes) * static_cast<int64_t>(h);') >= 0,
    '越界判据 = 行距 × 高');
  assertTrue(cpp.indexOf('void DestroyFeedTarget()') >= 0, '拆面单一出口在册');
});
