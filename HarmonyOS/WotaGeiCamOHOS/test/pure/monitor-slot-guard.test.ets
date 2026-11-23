/**
 * 监看叠加只上屏（对齐上游 46d8d91 StateOnlyEncoderGuardTest/MonitorEffectEncoderGuardTest 的
 * 结构守卫，OHOS 版）：双 program 槽——上屏槽（斑马/峰值/曲线）+ 编码槽（恒 NONE + 曲线）。
 *
 * 真身在 C++（gl_render.cpp），pure-test 只能读源码钉结构（与 clip-export-shift 同口径，
 * 防止「槽位加了但某条编码支路还在吃上屏槽」的静默失效）。尺子配突变自证：
 * 把 DrawEncoderPass 的编码槽选择换回 g_slotLocs、或 DrawScene 的 encodeSlot 分支删掉，
 * 下面的接线断言即红。
 *
 * 5035b09 附B/D（帧龄改段内漂移）N/A 登记：本侧 native 无「墙钟 − 相机 SOF 戳」的帧龄
 * 观测面（FrameLedger 只计帧数，NativeImage 戳只进光弧 keep-rule 且已有防倒退钳制）；
 * 附A/C（sidecar 走 MediaStore 兜底）同为 Android 面一一一一本侧沙箱直写无此通道。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

/** 从转译产物目录向上找仓库根（含 entry/src/main/cpp/gl_render.cpp 的祖先目录） */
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

/** 去注释（块注释 + 整行行注释）：让接线扫描只看代码，注释里的关键词不算数 */
function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sourceText(rel: string): string {
  return codeOnly(readFileSync(resolve(srcRoot(), rel), 'utf8'));
}

test('编码槽存在且由SyncEffect同源驱动', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('ProgramLocs g_encSlotLocs;') >= 0, '编码槽 program 必须存在');
  assertTrue(cpp.indexOf('SyncEncodeSlot(wantCurve)') >= 0,
    '编码槽必须由 SyncEffect 的同一份 wantCurve 驱动（两槽同源同帧）');
  // 2026-11-23 残影批：编码槽变体统一走 WotaSceneFragment（curve/denoise/echo 三维）；
  // 仍不许斑马/峰值进入（监看叠加只上屏）。
  const start: number = cpp.indexOf('void SyncEncodeSlot(');
  const next: number = cpp.indexOf('void SyncEffect(', start);
  const enc: string = start >= 0 ? cpp.substring(start, next > start ? next : start + 4000) : '';
  assertTrue(enc.indexOf('WotaSceneFragment(curve, denoise, echo)') >= 0,
    '编码槽只允许 scene 变体（curve/denoise/echo）');
  assertTrue(enc.indexOf('WotaZebraFragment') < 0 && enc.indexOf('WotaPeakingFragment') < 0,
    '编码槽不得出现斑马/峰值变体');
});

test('两条编码支路都吃编码槽', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  // DrawEncoderPass 与 DrawEncoderMended 的槽选择必须指向 g_encSlotLocs
  const passSel = cpp.indexOf('g_encSlotLocs.program != 0 ? g_encSlotLocs : g_passLocs');
  assertTrue(passSel >= 0, '编码支路槽选择必须先取编码槽');
  assertTrue(cpp.split('g_encSlotLocs.program != 0 ? g_encSlotLocs : g_passLocs').length - 1 >= 2,
    'DrawEncoderPass 与 DrawEncoderMended 两条支路都必须改吃编码槽');
  assertTrue(cpp.indexOf('DrawScene(locs, g_encUvVbo, false, false, true)') >= 0,
    '编码绘制必须带 encodeSlot=true（斑马/峰值的 uniform 分支只属于上屏槽）');
  assertTrue(cpp.split('DrawScene(locs, g_encUvVbo, false, false, true)').length - 1 >= 2,
    '两条编码支路（直发 + MEND 离屏 cur）都要走编码口径');
});

test('编码槽随管线整体回收', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('DeleteProgramLocs(g_encSlotLocs);') >= 0,
    'DestroyGlObjects 必须回收编码槽（防 surface 重建后 stale program 残留）');
  assertTrue(cpp.indexOf('g_encSlotCurve = false;') >= 0,
    '编码槽曲线标志必须随回收复位');
});

test('上屏槽保持效果全集', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('g_slotEffect == kEffectZebra') >= 0, '上屏槽保留斑马');
  assertTrue(cpp.indexOf('g_slotEffect == kEffectPeaking') >= 0, '上屏槽保留峰值');
  assertTrue(cpp.indexOf('if (g_slotCurve) {') >= 0, '上屏槽保留曲线');
});

test('方向常量_官方公式_sensor加display_前置才镜像', () => {
  // 2026-11-23 真机方向轮：v2–v4 全是模拟器 webcam 标定的伪常数（那台机器缓冲随显示转、
  // 且前后摄镜像语义与真机相反）。真机（ALN-AL00）竖屏后摄实测「需逆时针90°+水平翻转」，
  // 对应 v4 少算 cameraOrientation(90°) 且多镜像一次。定案改为鸿蒙官方口径：
  //   上屏 deg = cameraOrientation + displayRotation + stK（恒等族再 +180°、不镜像）
  //   镜像    = front（自拍预览镜像；后摄绝不镜像）
  //   净角    = cameraOrientation + displayRotation（letterbox 唯一真源）
  //   容器角  = cameraOrientation + displayRotation + (front ? 180 : 0)
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('int ResidualDegFor(int sensorDeg, int displayDeg)') >= 0 &&
    cpp.indexOf('return WotaNormalizeDeg(sensorDeg + displayDeg);') >= 0,
    '净角必须是官方 sensor + display');
  assertTrue(cpp.indexOf('int DisplayDegFor(int sensorDeg, int displayDeg, int stRotDeg, bool identityFamily)') >= 0,
    '上屏角唯一入口在册');
  assertTrue(cpp.indexOf('bool DisplayMirrorFor(bool front, bool identityFamily)') >= 0 &&
    cpp.indexOf('return identityFamily ? false : front;') >= 0,
    '镜像语义 = front（恒等族强制不镜像）');
  assertTrue(cpp.indexOf('return identityFamily ? WotaNormalizeDeg(applied + 180) : applied;') >= 0,
    '恒等族上屏补 180°');
  assertEq(cpp.indexOf('WotaNormalizeDeg(g_displayDeg + g_stRotDeg +'), -1,
    'v4 的 display + 后摄0/前摄270 必须消失');
  const camera: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(camera.indexOf('lib.setDisplayGeometry(info.sensorDeg, this.displayDeg(), info.front)') >= 0,
    'ArkTS 侧必须传前置标志 info.front（不是 !front）');
  assertEq(cpp.indexOf('WotaNormalizeDeg(g_displayDeg + (g_mirrored ? 0 : 270))'), -1,
    'v4 编码容器角必须消失');
  assertTrue(cpp.indexOf('ResidualDegFor(g_sensorDeg, g_displayDeg) +\n        (g_front ? 180 : 0)') >= 0,
    '容器角 = 净角 + 前摄180');
});
