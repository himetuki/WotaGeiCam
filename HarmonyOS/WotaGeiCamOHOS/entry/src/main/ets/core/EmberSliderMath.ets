/**
 * 全站滑块「燃薪拖动」纯数学与状态机（上游 ui/design/EmberSlider.kt 直译）。
 *
 * - 激活轨道始终带克制的暗红→暖橙炭火渐变；
 * - 按住/拖动时炭火升温，推子周围泛微弱余热晕，飘散 6 颗极微小炭烬火星，横向拖动带 4 颗短细拉丝焰尾；
 * - 松手约 220~260ms 快速柔和熄灭；静止时零粒子、零帧循环；
 * - PLAIN 或系统减少动效时 shouldUseEmberSlider 为 false，调用方恢复旧版蓝滑杆。
 *
 * 纯逻辑，不 import 平台 Kit，路径与颜色用无符号 32 位 ARGB number。
 */
import { MotionSpec } from './MotionSpec';

function clamp01(v: number): number {
  if (!Number.isFinite(v)) {
    return 0;
  }
  return Math.min(1, Math.max(0, v));
}

function clampRange(v: number, lo: number, hi: number): number {
  return Math.min(hi, Math.max(lo, v));
}

/** 纯 ARGB 线性插值（Math.trunc(向零截断) + clamp，对齐 Kotlin lerpArgb） */
export function lerpArgb(startArgb: number, endArgb: number, t: number): number {
  const f: number = clamp01(t);
  const a0: number = (startArgb >>> 24) & 0xFF;
  const r0: number = (startArgb >>> 16) & 0xFF;
  const g0: number = (startArgb >>> 8) & 0xFF;
  const b0: number = startArgb & 0xFF;
  const a1: number = (endArgb >>> 24) & 0xFF;
  const r1: number = (endArgb >>> 16) & 0xFF;
  const g1: number = (endArgb >>> 8) & 0xFF;
  const b1: number = endArgb & 0xFF;
  const a: number = Math.min(255, Math.max(0, Math.trunc(a0 + (a1 - a0) * f)));
  const r: number = Math.min(255, Math.max(0, Math.trunc(r0 + (r1 - r0) * f)));
  const g: number = Math.min(255, Math.max(0, Math.trunc(g0 + (g1 - g0) * f)));
  const b: number = Math.min(255, Math.max(0, Math.trunc(b0 + (b1 - b0) * f)));
  return (((a << 24) | (r << 16) | (g << 8) | b) >>> 0);
}

/** ARGB number -> ArkUI #AARRGGBB */
export function argbToArkUiHex(argb: number): string {
  const v: number = argb >>> 0;
  const h: (x: number, bits: number) => string =
    (x: number, bits: number): string => ((x >>> bits) & 0xFF).toString(16).padStart(2, '0').toUpperCase();
  return `#${h(v, 24)}${h(v, 16)}${h(v, 8)}${h(v, 0)}`;
}

/** ARGB number -> Canvas 2D 的 rgba(r, g, b, a)（alpha 可再乘缩放系数） */
export function argbToRgba(argb: number, alphaScale: number = 1): string {
  const v: number = argb >>> 0;
  const a: number = ((v >>> 24) & 0xFF) / 255;
  const r: number = (v >>> 16) & 0xFF;
  const g: number = (v >>> 8) & 0xFF;
  const b: number = v & 0xFF;
  const aOut: number = clamp01(a * alphaScale);
  return `rgba(${r}, ${g}, ${b}, ${aOut.toFixed(3)})`;
}

/** 燃薪色板（对应上游 EmberPalette） */
export class EmberPalette {
  // 静止态激活轨道：暗炭红 -> 焦橙红 -> 暖橙
  static readonly COOL_START: number = 0xFF7A161B;
  static readonly COOL_MID: number = 0xFFBA3A14;
  static readonly COOL_END: number = 0xFFE4761E;
  // 拖动升温态：暗红微炽 -> 灼橙 -> 暖金橙
  static readonly HOT_START: number = 0xFF9A1B1E;
  static readonly HOT_MID: number = 0xFFE85012;
  static readonly HOT_END: number = 0xFFFBA42C;
  // 推子炭芯
  static readonly CORE_IDLE: number = 0xFFC2410C;
  static readonly CORE_HOT: number = 0xFFFB923C;
  static readonly CORE_HIGHLIGHT: number = 0xFFFDE68A;
  // 轨道外晕与推子余热柔晕
  static readonly GLOW: number = 0xFFF97316;
  // 3 档炭烬火星色
  static readonly SPARK_TIERS: Array<number> = [0xFFFFE0A3, 0xFFFDAA58, 0xFFF97316];
  // 短焰尾拉丝尾端与前端
  static readonly TAIL_END_DARK: number = 0xFFB91C1C;
  static readonly TAIL_HEAD_BRIGHT: number = 0xFFFFF4CC;

  static trackStartArgb(heat: number): number {
    return lerpArgb(EmberPalette.COOL_START, EmberPalette.HOT_START, clamp01(heat));
  }

  static trackMidArgb(heat: number): number {
    return lerpArgb(EmberPalette.COOL_MID, EmberPalette.HOT_MID, clamp01(heat));
  }

  static trackEndArgb(heat: number): number {
    return lerpArgb(EmberPalette.COOL_END, EmberPalette.HOT_END, clamp01(heat));
  }

  static thumbCoreArgb(heat: number): number {
    return lerpArgb(EmberPalette.CORE_IDLE, EmberPalette.CORE_HOT, clamp01(heat));
  }

  static pearlArgb(heat: number, blend: number = 0.55): number {
    return lerpArgb(0xFFFAFAFC, 0xFFFFF2E2, clamp01(heat) * clamp01(blend));
  }

  static sparkColorArgb(tier: number): number {
    const idx: number = clampRange(Math.round(tier), 0, EmberPalette.SPARK_TIERS.length - 1);
    return EmberPalette.SPARK_TIERS[idx];
  }
}

/** 推子视觉形态：双环光学芯（胶囊滑杆） vs 液态银白珠（连续滑杆/进度条） */
export enum EmberThumbStyle {
  DUAL_RING = 'DUAL_RING',
  LIQUID_PEARL = 'LIQUID_PEARL'
}

/** 滑块燃薪特效总闸：PLAIN 与 reduced 下返回 false */
export function shouldUseEmberSlider(motion: MotionSpec): boolean {
  return motion.emberSliderEnabled;
}

/** 炭烬微粒（相对推子中心 dp 偏移） */
export class EmberSparkParticle {
  dxDp: number;
  dyDp: number;
  radiusDp: number;
  alpha: number;
  colorTier: number;

  constructor(dxDp: number, dyDp: number, radiusDp: number, alpha: number, colorTier: number) {
    this.dxDp = dxDp;
    this.dyDp = dyDp;
    this.radiusDp = radiusDp;
    this.alpha = alpha;
    this.colorTier = colorTier;
  }
}

/** 单颗短细拉丝焰粒（相对推子中心 dp 偏移） */
export class EmberTailStreak {
  startDxDp: number;
  startDyDp: number;
  endDxDp: number;
  endDyDp: number;
  strokeDp: number;
  alpha: number;
  colorTier: number;

  constructor(
    startDxDp: number,
    startDyDp: number,
    endDxDp: number,
    endDyDp: number,
    strokeDp: number,
    alpha: number,
    colorTier: number
  ) {
    this.startDxDp = startDxDp;
    this.startDyDp = startDyDp;
    this.endDxDp = endDxDp;
    this.endDyDp = endDyDp;
    this.strokeDp = strokeDp;
    this.alpha = alpha;
    this.colorTier = colorTier;
  }
}

/** 短焰尾整体几何 */
export class EmberFlameTail {
  dirSign: number;
  glowLengthDp: number;
  glowAlpha: number;
  streaks: Array<EmberTailStreak>;

  constructor(dirSign: number, glowLengthDp: number, glowAlpha: number, streaks: Array<EmberTailStreak>) {
    this.dirSign = dirSign;
    this.glowLengthDp = glowLengthDp;
    this.glowAlpha = glowAlpha;
    this.streaks = streaks;
  }
}

/** 计算 6 颗炭烬微粒（静止 heat<=0.02 返回空数组） */
export function computeEmberRakeSparkles(
  phase: number,
  heat: number,
  dragDir: number,
  wideSpread: boolean = false
): Array<EmberSparkParticle> {
  const h: number = clamp01(heat);
  if (h <= 0.02) {
    return [];
  }
  const p: number = ((phase % 1) + 1) % 1;
  const dir: number = clampRange(dragDir, -1, 1);
  const twoPi: number = 2 * Math.PI;
  const xScale: number = wideSpread ? 1.15 : 1.0;

  const baseDx: Array<number> = [-5.4, -1.6, 2.4, -3.8, 0.9, 4.5];
  const baseDy: Array<number> = wideSpread
    ? [-1.8, -2.8, -1.2, -3.2, -2.0, -2.6]
    : [-3.6, -4.8, -2.8, -5.4, -4.0, -5.0];
  const phaseOff: Array<number> = [0.00, 0.18, 0.36, 0.51, 0.69, 0.84];
  const radii: Array<number> = [1.20, 0.78, 1.02, 0.72, 0.90, 1.10];
  const tiers: Array<number> = [0, 1, 2, 0, 1, 2];
  const maxDx: number = wideSpread ? 12.5 : 10.5;
  const minDy: number = wideSpread ? -10.5 : -14.0;
  const maxDy: number = wideSpread ? 4.5 : 4.0;
  const riseSpan: number = wideSpread ? 7.0 : 9.0;

  const out: Array<EmberSparkParticle> = [];
  for (let i: number = 0; i < 6; i++) {
    const life: number = (p + phaseOff[i]) % 1;
    const fadeIn: number = clamp01(life / 0.14);
    const fadeOut: number = clamp01((1 - life) / 0.52);
    const envelope: number = clamp01(fadeIn * fadeOut);
    const riseNorm: number = life * 0.45 + life * life * 0.55;
    const riseDp: number = -riseSpan * riseNorm;
    const trailDx: number = -dir * (2.0 + 3.8 * life) * xScale;
    const swayDx: number = Math.sin(twoPi * (life + i * 0.19) + dir * 0.7) * 1.45 * xScale;
    const dx: number = (baseDx[i] * xScale) + trailDx * 0.72 + swayDx;
    const wobbleDy: number = Math.cos(twoPi * (life + i * 0.13)) * 0.40;
    const dy: number = baseDy[i] + riseDp + wobbleDy;

    const clampedDx: number = clampRange(dx, -maxDx, maxDx);
    const clampedDy: number = clampRange(dy, minDy, maxDy);
    const alpha: number = clampRange(envelope * (0.40 + 0.50 * h) * (1 - 0.30 * life), 0, 0.88);
    const radius: number = clampRange(radii[i] * (0.86 + 0.14 * envelope), 0.48, 1.32);
    out.push(new EmberSparkParticle(clampedDx, clampedDy, radius, alpha, tiers[i]));
  }
  return out;
}

/** 燃薪热度单步演化：按住约 70ms 起燃，松手约 240ms 柔和熄灭归零 */
export function stepEmberHeat(
  currentHeat: number,
  active: boolean,
  speed01: number,
  dtMs: number
): number {
  const dt: number = clampRange(dtMs, 1, 48);
  const cur: number = clamp01(currentHeat);
  if (active) {
    const target: number = 0.84 + 0.16 * clamp01(speed01);
    const k: number = 1 - Math.exp(-dt / 70);
    return clamp01(cur + (target - cur) * k);
  }
  const k: number = 1 - Math.exp(-dt / 56);
  const next: number = cur * (1 - k);
  return next < 0.008 ? 0 : clamp01(next);
}

/** 短焰尾动能单步演化：有位移约 38ms 拉出；停手约 140~180ms 收短；松手约 120~160ms 熄灭 */
export function stepEmberTailEnergy(
  currentEnergy: number,
  targetEnergy: number,
  active: boolean,
  dtMs: number
): number {
  const dt: number = clampRange(dtMs, 1, 48);
  const cur: number = clamp01(currentEnergy);
  const target: number = active ? clamp01(targetEnergy) : 0;
  if (target > cur) {
    const k: number = 1 - Math.exp(-dt / 36);
    return clamp01(cur + (target - cur) * k);
  }
  const tau: number = active ? 66 : 46;
  const k: number = 1 - Math.exp(-dt / tau);
  const next: number = cur + (target - cur) * k;
  if (next < 0.01 && target <= 0.001) {
    return 0;
  }
  return clamp01(next);
}

/** 计算拖动方向尾部的短焰尾（静止/无方向/能量不足返回 null） */
export function computeEmberFlameTail(
  phase: number,
  heat: number,
  tailEnergy: number,
  dragDir: number,
  wideSpread: boolean = false
): EmberFlameTail | null {
  const h: number = clamp01(heat);
  const e: number = clamp01(tailEnergy);
  if (h <= 0.02 || e <= 0.03 || Math.abs(dragDir) <= 0.08) {
    return null;
  }
  const strength: number = clamp01(h * e);
  if (strength <= 0.025) {
    return null;
  }

  const dirSign: number = dragDir >= 0 ? 1 : -1;
  const tailSide: number = -dirSign;
  const p: number = ((phase % 1) + 1) % 1;
  const twoPi: number = 2 * Math.PI;
  const xScale: number = wideSpread ? 1.12 : 1.0;

  const glowLengthDp: number = (13.5 + 12.5 * strength) * xScale;
  const glowAlpha: number = clampRange(0.24 + 0.22 * strength, 0, 0.46);

  const phaseOff: Array<number> = [0.00, 0.26, 0.52, 0.77];
  const baseY: Array<number> = [-2.25, 1.35, -0.85, 2.55];
  const lenFactor: Array<number> = [1.08, 0.86, 1.00, 0.78];
  const strokeBase: Array<number> = [1.48, 1.18, 1.34, 1.08];
  const tiers: Array<number> = [0, 1, 0, 2];
  const maxDist: number = wideSpread ? 32.0 : 28.0;
  const maxY: number = wideSpread ? 4.0 : 3.8;

  const streaks: Array<EmberTailStreak> = [];
  for (let i: number = 0; i < 4; i++) {
    const life: number = (p * 1.65 + phaseOff[i]) % 1;
    const fadeIn: number = clamp01(life / 0.12);
    const fadeOut: number = clamp01((1 - life) / 0.58);
    const envelope: number = clamp01(fadeIn * fadeOut);

    const travel: number = (6.2 + (6.8 + 10.5 * strength) * life) * xScale;
    const streakLen: number = clampRange(
      (4.8 + 5.2 * strength) * lenFactor[i] * (0.72 + 0.28 * envelope) * xScale,
      4.2, 10.8);

    const headDist: number = Math.min(travel, maxDist - streakLen);
    const tailDist: number = Math.min(headDist + streakLen, maxDist);

    const sway: number = Math.sin(twoPi * (life + i * 0.23)) * 0.45;
    const startDy: number = clampRange(baseY[i] + sway, -maxY, maxY);
    const endDy: number = clampRange(startDy - 0.42 * (0.5 + 0.5 * life), -maxY, maxY);

    const alpha: number = clampRange(envelope * (0.52 + 0.42 * strength) * (1 - 0.16 * life), 0, 0.92);
    const stroke: number = clampRange(strokeBase[i] * (0.92 + 0.16 * strength), 1.05, 1.68);

    streaks.push(new EmberTailStreak(
      tailSide * headDist,
      startDy,
      tailSide * tailDist,
      endDy,
      stroke,
      alpha,
      tiers[i]
    ));
  }

  return new EmberFlameTail(dirSign, glowLengthDp, glowAlpha, streaks);
}

/** 单个滑块的燃薪状态机（静止后 step 返回 false，调用方应停掉帧循环） */
export class EmberSliderPhysics {
  active: boolean = false;
  heat: number = 0;
  phase: number = 0;
  dragDir: number = 0;
  tailEnergy: number = 0;
  tailDir: number = 0;
  speed: number = 0;
  tailImpulse: number = 0;
  tailHoldMs: number = 0;
  private lastFrac: number = Number.NaN;

  onDragStart(): void {
    if (!this.active) {
      this.active = true;
      this.lastFrac = Number.NaN;
      this.speed = 0;
      this.tailImpulse = 0;
      this.tailHoldMs = 0;
    }
  }

  onValueChanged(fraction: number): void {
    if (!this.active) {
      this.active = true;
      this.lastFrac = Number.NaN;
      this.speed = 0;
    }
    const f: number = clamp01(fraction);
    if (Number.isFinite(this.lastFrac)) {
      this.applyMotionDelta(f - this.lastFrac);
    }
    this.lastFrac = f;
  }

  onPointerDeltaFraction(deltaFrac: number): void {
    if (!this.active) {
      this.active = true;
      this.speed = 0;
    }
    this.applyMotionDelta(deltaFrac);
  }

  private applyMotionDelta(delta: number): void {
    if (Math.abs(delta) <= 0.0008) {
      return;
    }
    const sample: number = delta > 0 ? 1 : -1;
    if (this.tailDir * sample < -0.15) {
      this.tailEnergy *= 0.35;
      this.tailImpulse *= 0.35;
    }
    this.dragDir = clampRange(this.dragDir * 0.55 + sample * 0.45, -1, 1);
    this.tailDir = clampRange(this.tailDir * 0.25 + sample * 0.75, -1, 1);
    this.speed = clampRange(this.speed + Math.abs(delta) * 9, 0, 1);
    const burst: number = clampRange(Math.abs(delta) * 20, 0.48, 1.0);
    this.tailImpulse = Math.max(this.tailImpulse, burst);
    this.tailHoldMs = 75;
  }

  onDragEnd(): void {
    this.active = false;
    this.lastFrac = Number.NaN;
    this.speed = 0;
    this.tailImpulse = 0;
    this.tailHoldMs = 0;
  }

  resetImmediate(): void {
    this.active = false;
    this.heat = 0;
    this.phase = 0;
    this.dragDir = 0;
    this.tailEnergy = 0;
    this.tailDir = 0;
    this.speed = 0;
    this.tailImpulse = 0;
    this.tailHoldMs = 0;
    this.lastFrac = Number.NaN;
  }

  /** 步进一帧；返回 true 仍需继续（未熄灭），false 表示已归零可停帧循环 */
  step(dtMs: number): boolean {
    const dt: number = clampRange(dtMs, 1, 48);
    this.speed = clamp01(this.speed * Math.exp(-dt / 130));
    if (this.active && this.tailHoldMs > 0) {
      this.tailHoldMs = Math.max(0, this.tailHoldMs - dt);
    } else {
      this.tailImpulse = clamp01(this.tailImpulse * Math.exp(-dt / 115));
      if (this.tailImpulse < 0.01) {
        this.tailImpulse = 0;
      }
    }
    if (!this.active) {
      this.dragDir = clampRange(this.dragDir * Math.exp(-dt / 170), -1, 1);
    }
    this.heat = stepEmberHeat(this.heat, this.active, this.speed, dt);
    this.tailEnergy = stepEmberTailEnergy(this.tailEnergy, this.tailImpulse, this.active, dt);
    if (this.tailEnergy <= 0 && !this.active) {
      this.tailDir = 0;
    }
    const periodSec: number = this.active ? 1.85 : 1.30;
    const nextPhase: number = this.phase + (dt / 1000) / periodSec;
    this.phase = ((nextPhase % 1) + 1) % 1;
    if (!this.active && this.heat <= 0 && this.tailEnergy <= 0) {
      this.phase = 0;
      this.dragDir = 0;
      this.tailDir = 0;
      return false;
    }
    return true;
  }
}
