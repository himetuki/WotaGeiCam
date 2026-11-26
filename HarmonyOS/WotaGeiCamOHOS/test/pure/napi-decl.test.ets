/**
 * NAPI 声明守卫（v0.0.10-r02 CI 构建失败修复批，2026-10-25）：
 * cpp/types/libentry/index.d.ts 是手写声明，与 napi_init.cpp 的 exports 描述符表
 * 漂移后 ArkTS 侧 CI 编译报「属性不存在 / 参数个数不符」（本地增量构建不复现，
 * CI 全量检查是裁判）。本守卫把两边的名字集合作机器比对 + 钉尾参可选写法，
 * 防下次 native 加口忘更声明。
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

const NAPI_CPP = 'entry/src/main/cpp/napi_init.cpp';
const DECL_DTS = 'entry/src/main/cpp/types/libentry/index.d.ts';

/** native exports 表的全部属性名（`"name", nullptr, FnName` 描述符行） */
function nativeNames(): Array<string> {
  const src: string = readFileSync(resolve(srcRoot(), NAPI_CPP), 'utf8');
  const names: Array<string> = [];
  for (const m of src.matchAll(/"([A-Za-z][A-Za-z0-9]*)", *nullptr, *[A-Z][A-Za-z]*/g)) {
    names.push(m[1]);
  }
  return names;
}

test('声明全覆盖_native导出表逐名对账', () => {
  const dts: string = readFileSync(resolve(srcRoot(), DECL_DTS), 'utf8');
  const missing: Array<string> = [];
  for (const name of nativeNames()) {
    if (dts.indexOf(`export const ${name}:`) < 0) {
      missing.push(name);
    }
  }
  assertEq(missing.join(','), '', 'index.d.ts 必须声明 napi_init exports 表的每一个名字');
});

test('声明无多余_native没有的导出名', () => {
  const dts: string = readFileSync(resolve(srcRoot(), DECL_DTS), 'utf8');
  const declared: Array<string> = [];
  for (const m of dts.matchAll(/export const ([A-Za-z][A-Za-z0-9]*):/g)) {
    declared.push(m[1]);
  }
  const native: Array<string> = nativeNames();
  const extra: Array<string> = declared.filter((n: string): boolean => native.indexOf(n) < 0);
  assertEq(extra.join(','), '', 'index.d.ts 不得声明 native 未导出的名字（幽灵声明）');
});

test('尾参可选_与native兼容口径逐字', () => {
  const dts: string = readFileSync(resolve(srcRoot(), DECL_DTS), 'utf8');
  // native：startClipExport 6 必需 + 第 7 位可选；startArcRepair 12 必需 + 第 13 位可选；
  // startAvScreenProbe 0/1 参（缺省 2500）
  assertTrue(dts.indexOf('audioShiftUs?: number') >= 0, 'startClipExport 尾参必须可选');
  assertTrue(dts.indexOf('capOffsetMs?: number') >= 0, 'startArcRepair 尾参必须可选');
  assertTrue(dts.indexOf('durationMs?: number') >= 0, 'startAvScreenProbe 参必须可选');
});

test('桥调用点_元数与声明一致且scene三口真实导出', () => {
  const bridge: string = readFileSync(
    resolve(srcRoot(), 'entry/src/main/ets/camera/GlLibBridge.ets'), 'utf8');
  // r20 缺陷：调用点传第 7/13 参，桥却只收 6/12 形参，JS 静默丢参。现在必须原序透传。
  assertTrue(bridge.indexOf('audioOrdinal: number, audioShiftUs: number = 0') >= 0 &&
    bridge.indexOf('glLib.startClipExport(inFd, inSize, outFd, startMs, endMs, audioOrdinal, audioShiftUs)') >= 0,
    '剪辑导出桥必须透传 audioShiftUs（缺省 0 只服务旧调用点）');
  assertTrue(bridge.indexOf('durationMs: number, capOffsetMs: number = 0') >= 0 &&
    bridge.indexOf('srcFrames, dstFrames, rotation, durationMs, capOffsetMs)') >= 0,
    '光弧修复桥必须透传 capOffsetMs');
  // native exports 与 index.d.ts 早已有 scene 三口，桥少一口都会让调用方的类型强转在运行时变成 TypeError。
  for (const name of ['startSceneExport', 'getSceneExportStatus', 'cancelSceneExport']) {
    assertTrue(bridge.indexOf(`export function ${name}(`) >= 0 && bridge.indexOf(`glLib.${name}(`) >= 0,
      `${name} 必须有真实转发，不能只存在于调用方接口`);
  }
  assertTrue(bridge.indexOf('durationMs)') >= 0 && bridge.indexOf('glLib.startAvScreenProbe') >= 0,
    '探针桥转发面存在');
});
