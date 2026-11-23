/**
 * 相机方向链纯逻辑 + 结构守卫（2026-11-23 真机方向轮）。
 *
 * 事实来源（按优先级）：
 * 1. 鸿蒙官方《相机旋转角度的术语》：预览旋转角 = 镜头安装角 + 屏幕旋转角；
 *    display.rotation 的旋向与 Android `Surface.ROTATION_*` 相反（1 = 屏幕顺时针 90°）。
 * 2. Android 上游 `PreviewOrientation.kt`：缓冲矩阵分「课本族 / 恒等族」；恒等族上屏再 +180°、
 *    不镜像；编码 pass 只抵消矩阵分量（恒等族补 mirror）。
 * 3. 2026-11-23 ALN-AL00 真机 oracle：竖屏后摄画面需「逆时针 90° + 水平翻转」才正常。
 *    旧 v4 公式（display + 后摄0/前摄270、mirror=!front）在此机上的净效果恰好差这两个变换，
 *    与「少算 cameraOrientation=90° + 多镜像一次」逐项吻合。
 *
 * 本文件一半是**独立实现的同一套公式**（钉语义/回归锚点），一半读 C++/ArkTS 源码钉接线，
 * 防止再出现「测试钉住错误标定」的历史问题（v2–v4 的守卫就是这么来的）。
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

function normDeg(deg: number): number {
  return ((deg % 360) + 360) % 360;
}

class OrientationModel {
  /** 官方净角：cameraOrientation + displayRotation（鸿蒙 display 枚举旋向与 Android 相反） */
  static residual(sensorDeg: number, displayDeg: number): number {
    return normDeg(sensorDeg + displayDeg);
  }

  /** 抵消矩阵分量后的施加角 */
  static applied(sensorDeg: number, displayDeg: number, stK: number): number {
    return normDeg(OrientationModel.residual(sensorDeg, displayDeg) + stK);
  }

  static displayDeg(sensorDeg: number, displayDeg: number, stK: number, identityFamily: boolean): number {
    const applied: number = OrientationModel.applied(sensorDeg, displayDeg, stK);
    return identityFamily ? normDeg(applied + 180) : applied;
  }

  static displayMirror(front: boolean, identityFamily: boolean): boolean {
    return identityFamily ? false : front;
  }

  static netDeg(sensorDeg: number, displayDeg: number, identityFamily: boolean): number {
    const residual: number = OrientationModel.residual(sensorDeg, displayDeg);
    return identityFamily ? normDeg(residual + 180) : residual;
  }

  static encoderMirror(identityFamily: boolean): boolean {
    return identityFamily;
  }

  /** 容器角：sensor + display + (front ? 180 : 0)（Android recordOrientationHint 的旋向代换） */
  static containerDeg(sensorDeg: number, displayDeg: number, front: boolean): number {
    return normDeg(OrientationModel.residual(sensorDeg, displayDeg) + (front ? 180 : 0));
  }
}

/** 与 C++ `RotationMap` 逐项一致：(s,t) → (r00*s+r01*t+r02, r10*s+r11*t+r12) */
function rotationMap(degrees: number): Array<number> {
  switch (normDeg(degrees)) {
    case 90:
      return [0, -1, 1, 1, 0, 0];
    case 180:
      return [-1, 0, 1, 0, -1, 1];
    case 270:
      return [0, 1, 0, -1, 0, 1];
    default:
      return [1, 0, 0, 0, 1, 0];
  }
}

function near(a: number, b: number): boolean {
  return Math.abs(a - b) < 1e-2;
}

function composeRow(a11: number, a12: number, b1: number, a21: number, a22: number, b2: number,
  rot: Array<number>, canonical: boolean): boolean {
  const c11: number = a11 * rot[0] + a12 * rot[3];
  const c12: number = a11 * rot[1] + a12 * rot[4];
  const cb1: number = a11 * rot[2] + a12 * rot[5] + b1;
  const c21: number = a21 * rot[0] + a22 * rot[3];
  const c22: number = a21 * rot[1] + a22 * rot[4];
  const cb2: number = a21 * rot[2] + a22 * rot[5] + b2;
  const t22: number = canonical ? -1 : 1;
  const tb2: number = canonical ? 1 : 0;
  return near(c11, 1) && near(c12, 0) && near(cb1, 0) &&
    near(c21, 0) && near(c22, t22) && near(cb2, tb2);
}

/** 与 C++ `StRotationFromMatrix` 同算法：列主序 m[0],m[4],m[12] / m[1],m[5],m[13] */
function stRotationFromMatrix(m: Array<number>): number {
  const a11: number = m[0];
  const a12: number = m[4];
  const b1: number = m[12];
  const a21: number = m[1];
  const a22: number = m[5];
  const b2: number = m[13];
  for (const k of [0, 90, 180, 270]) {
    if (composeRow(a11, a12, b1, a21, a22, b2, rotationMap(k), true)) {
      return k;
    }
  }
  for (const k of [0, 90, 180, 270]) {
    if (composeRow(a11, a12, b1, a21, a22, b2, rotationMap(k), false)) {
      return normDeg(k + 180);
    }
  }
  return 0;
}

function identityFamilyFromMatrix(m: Array<number>): boolean {
  const a11: number = m[0];
  const a12: number = m[4];
  const b1: number = m[12];
  const a21: number = m[1];
  const a22: number = m[5];
  const b2: number = m[13];
  for (const k of [0, 90, 180, 270]) {
    if (composeRow(a11, a12, b1, a21, a22, b2, rotationMap(k), true)) {
      return false;
    }
  }
  for (const k of [0, 90, 180, 270]) {
    if (composeRow(a11, a12, b1, a21, a22, b2, rotationMap(k), false)) {
      return true;
    }
  }
  return false;
}

/** 课本族 k=0 的典型矩阵：M = (s,t)→(s,1-t) */
const CANONICAL_K0: Array<number> = [1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1];
/** 课本族 k=90：M = V ∘ R(90) = [0,1,0; 1,0,0] */
const CANONICAL_K90: Array<number> = [0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
/** 课本族 k=180：M = V ∘ R(180) = [-1,0,1; 0,1,0] */
const CANONICAL_K180: Array<number> = [-1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 1, 0, 0, 1];
/** 课本族 k=270：M = V ∘ R(270) = [0,-1,1; -1,0,1] */
const CANONICAL_K270: Array<number> = [0, -1, 0, 0, -1, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1];
/** 恒等族 k=0：M = 恒等 */
const IDENTITY_K0: Array<number> = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
/** 恒等族 k=90：M = R(270) = [0,1,0; -1,0,1] */
const IDENTITY_K90: Array<number> = [0, -1, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1];

test('方向_竖屏后摄_官方90度且不镜像（真机oracle）', () => {
  const d: number = OrientationModel.displayDeg(90, 0, 0, false);
  assertEq(90, d, '竖屏后摄 canonical k=0：上屏 90°');
  assertFalse(OrientationModel.displayMirror(false, false), '后摄绝不镜像');
  assertEq(90, OrientationModel.netDeg(90, 0, false), 'letterbox 净角 = 90（交换宽高轴）');
  assertEq(90, OrientationModel.containerDeg(90, 0, false), '容器角 = 90');
  // 旧 v4 对同一输入给的是 displayDeg=0 + mirror=true；与官方值的差 = 「少 90° + 多镜像」，
  // 用户口述的校正变换恰为 R(-90)∘H（= 先逆时针 90° 再水平翻转），二者逐项吻合。
  assertEq(90, normDeg(OrientationModel.displayDeg(90, 0, 0, false) - 0), '与 v4 的角度差 = 90°');
});

test('方向_竖屏前摄_镜像且容器补180', () => {
  assertEq(270, OrientationModel.displayDeg(270, 0, 0, false), '前摄竖直：上屏 270°');
  assertTrue(OrientationModel.displayMirror(true, false), '自拍预览镜像');
  assertEq(270, OrientationModel.netDeg(270, 0, false), '净角 270');
  assertEq(90, OrientationModel.containerDeg(270, 0, true), '容器角 = 270 + 180 → 90');
});

test('方向_横屏与倒置_对齐官方表格', () => {
  // 官方术语表：横屏充电口向左 display=1(90°)，后摄 preview = 90 + 90 = 180
  assertEq(180, OrientationModel.displayDeg(90, 90, 0, false), '横屏向左：180°');
  assertEq(180, OrientationModel.containerDeg(90, 90, false), '容器角 180°');
  // 竖屏充电口向上 display=2(180°)，后摄 preview = 90 + 180 = 270
  assertEq(270, OrientationModel.displayDeg(90, 180, 0, false), '倒置竖屏：270°');
  assertEq(270, OrientationModel.containerDeg(90, 180, false), '容器角 270°');
  // 横屏充电口向右 display=3(270°)，后摄 preview = 90 + 270 = 0
  assertEq(0, OrientationModel.displayDeg(90, 270, 0, false), '横屏向右：0°');
  assertEq(0, OrientationModel.containerDeg(90, 270, false), '容器角 0°');
  // 横屏前摄：270 + 90 = 0；容器 0 + 180 = 180
  assertEq(0, OrientationModel.displayDeg(270, 90, 0, false), '横屏前摄：0°');
  assertEq(180, OrientationModel.containerDeg(270, 90, true), '横屏前摄容器角 180°');
});

test('方向_恒等族_上屏再180且不镜像_编码补镜像', () => {
  // 恒等族 k=0 回报 stK=180：applied = 90+180 = 270，上屏 = 270+180 = 90
  assertEq(180, stRotationFromMatrix(IDENTITY_K0), '恒等族 k=0 → stK=180');
  assertTrue(identityFamilyFromMatrix(IDENTITY_K0), '恒等族识别');
  assertEq(90, OrientationModel.displayDeg(90, 0, 180, true), '恒等族竖屏后摄上屏 90°');
  assertFalse(OrientationModel.displayMirror(true, true), '恒等族强制不镜像');
  assertEq(270, OrientationModel.netDeg(90, 0, true), '恒等族净角 = residual + 180');
  assertTrue(OrientationModel.encoderMirror(true), '编码 pass 必须补那次翻转');
});

test('方向_缓冲矩阵双族解析_四档全命中', () => {
  assertEq(0, stRotationFromMatrix(CANONICAL_K0), '课本族 k=0');
  assertEq(90, stRotationFromMatrix(CANONICAL_K90), '课本族 k=90');
  assertEq(180, stRotationFromMatrix(CANONICAL_K180), '课本族 k=180');
  assertEq(270, stRotationFromMatrix(CANONICAL_K270), '课本族 k=270');
  assertFalse(identityFamilyFromMatrix(CANONICAL_K0), '课本族 k=0 不是恒等族');
  assertFalse(identityFamilyFromMatrix(CANONICAL_K270), '课本族 k=270 不是恒等族');
  assertEq(270, stRotationFromMatrix(IDENTITY_K90), '恒等族 k=90 → stK=270');
  assertTrue(identityFamilyFromMatrix(IDENTITY_K90), '恒等族 k=90 识别');
  // 全 0 = 未知：native 保留上次；这里模型只钉「非标准矩阵回落 0/课本族」
  const zoom: Array<number> = [1.2, 0, 0, 0, 0, -1.2, 0, 0, 0, 0, 1, 0, 0.1, 1.1, 0, 1];
  assertEq(0, stRotationFromMatrix(zoom), '带缩放/平移的非标准矩阵回落 0');
  assertFalse(identityFamilyFromMatrix(zoom), '非标准矩阵按课本族');
});

test('方向_源码接线_双族与三口径', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('bool MatchesIdentity(') >= 0, '恒等族判据在册');
  assertTrue(cpp.indexOf('bool StIdentityFamilyFromMatrix(') >= 0, '恒等族识别函数在册');
  assertTrue(cpp.indexOf('return WotaNormalizeDeg(candidates[i] + 180);') >= 0,
    '恒等族 stK 回报 k+180');
  assertTrue(cpp.indexOf('bool ApplyStMatrix(const float matrix[16])') >= 0, '矩阵更新单一入口在册');
  assertTrue(cpp.indexOf('const int deg = DisplayDegFor(g_sensorDeg, g_displayDeg, g_stRotDeg, g_stIdentityFamily);') >= 0,
    '上屏 UV 吃统一入口');
  assertTrue(cpp.indexOf('const bool mirror = DisplayMirrorFor(g_front, g_stIdentityFamily);') >= 0,
    '上屏镜像吃统一入口');
  assertTrue(cpp.indexOf('const bool mirror = g_stIdentityFamily;') >= 0,
    '编码 UV 只为恒等族补镜像');
  assertEq(cpp.indexOf('g_stRotDeg = WotaNormalizeDeg(sensorDeg);'), -1,
    '不得再拿 sensor 顶 stK（会把镜头角算两遍）');
  assertEq(cpp.indexOf('g_stRotDeg = g_sensorDeg;'), -1,
    'YUV 兜底也不得拿 sensor 顶 stK');
  assertTrue(cpp.indexOf('g_stIdentityFamily = false;') >= 0, '会话复位恒等族');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('lib.setDisplayGeometry(info.sensorDeg, this.displayDeg(), info.front)') >= 0,
    'Camera 页传前置标志');
  assertTrue(cam.indexOf('this.displayDeg() + (info !== undefined ? info.sensorDeg : 0)') >= 0,
    'letterbox 未装载回退同官方公式');
});
