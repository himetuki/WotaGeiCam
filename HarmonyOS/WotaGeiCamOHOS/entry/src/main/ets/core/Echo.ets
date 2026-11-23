/**
 * 残影（R2 高光拖影；上游 core/Echo.kt 逐行直译）的**参数模型与纯函数**。
 *
 * 多帧回波合成，不是长曝光：Camera2/OHOS 契约下快门不得大于帧时长（24fps 最长 1/24），
 * 想把光弧拖得比单帧快门更长，只能在帧序列上叠加。实现取 R2 方案 B（单张反馈累积面）：
 * `acc_t = f(cur_t, k·acc_{t−1})`，展开 = 当前帧 + 按几何衰减的历史帧。
 *
 * 双模式（2026-11-05 并入 B 站脚本已验证语义）：
 * - KEEP_BRIGHTNESS：`acc = max(cur, k·acc)`（星轨叠加法）——静态背景完全不动、只有光源画弧；
 * - TRAIL：只让高光像素进累积面 `acc = highlight(cur) + k·acc`，主 pass 加法叠回（彗尾观感）。
 *
 * 倍数 → 衰减：`k = 0.5^(1/(N−1))`，第 N−1 帧前的回波权重恰好减半，拖尾长度 ∝ N；封顶 10
 * （B 站脚本放开到 100× 是实锤翻车经验）。
 *
 * 拖尾颜色补丁（docs/plan/35）只在 TRAIL 档参与：加/减按合成趟染色，择/除按色度距离筛源像素。
 * 出厂 OFF = 与无补丁逐字节一致。
 *
 * 它是 scene layer，与 Glow 同族：预览与成片两槽都带；开关进槽键（关着时片元源码逐字不变、
 * 离屏链零调用——零代价口径）。
 */

/** 合成模式：max（保持亮度）/ 加法高光（提亮拖尾） */
export enum EchoMode {
  KEEP_BRIGHTNESS = 0,
  TRAIL = 1
}

/** 拖尾颜色补丁模式（仅 TRAIL 档参与） */
export enum EchoTrailColorMode {
  OFF = 0,
  ADD = 1,
  SUBTRACT = 2,
  ONLY = 3,
  EXCEPT = 4
}

/** 倍数域：2 = 拍屏 1 次（2 倍光弧，推荐）；10 = 封顶 */
export const ECHO_MULTIPLIER_MIN: number = 2;
export const ECHO_MULTIPLIER_MAX: number = 10;
/** TRAIL 阈值域：60..100%（2026-11-08 起与 Glow 阈值域分家，别再顺手同步） */
export const ECHO_THRESHOLD_MIN: number = 0.6;
export const ECHO_THRESHOLD_MAX: number = 1;
/** TRAIL 强度上限：2 倍封顶（加法叠回，再大就整段过曝） */
export const ECHO_GAIN_MAX: number = 2;
/** 32 位 ARGB 掩码（JS 位运算截 int32，必须模 2^32） */
const ECHO_ARGB_MOD: number = 0x100000000;
/** 出厂拖尾补丁色：白 = 中性元 */
export const ECHO_TRAIL_COLOR_DEFAULT: number = 0xFFFFFFFF;
/** 择/除色度容差域：0.05（严格）..0.8（宽松）；软边固定 0.1 在着色器侧 */
export const ECHO_TRAIL_TOL_MIN: number = 0.05;
export const ECHO_TRAIL_TOL_MAX: number = 0.8;

function maskArgb(argb: number): number {
  const v: number = argb % ECHO_ARGB_MOD;
  return v < 0 ? v + ECHO_ARGB_MOD : v;
}

function echoClamp(value: number, lo: number, hi: number, fallback: number): number {
  return Number.isFinite(value) ? Math.min(hi, Math.max(lo, value)) : fallback;
}

/** 模式 ↔ 持久化串（枚举名；与上游 name 逐字） */
export function echoModeName(mode: EchoMode): string {
  return mode === EchoMode.TRAIL ? 'TRAIL' : 'KEEP_BRIGHTNESS';
}

export function echoTrailColorModeName(mode: EchoTrailColorMode): string {
  if (mode === EchoTrailColorMode.ADD) {
    return 'ADD';
  }
  if (mode === EchoTrailColorMode.SUBTRACT) {
    return 'SUBTRACT';
  }
  if (mode === EchoTrailColorMode.ONLY) {
    return 'ONLY';
  }
  if (mode === EchoTrailColorMode.EXCEPT) {
    return 'EXCEPT';
  }
  return 'OFF';
}

export interface EchoParamsArgs {
  enabled?: boolean;
  mode?: EchoMode;
  multiplier?: number;
  threshold?: number;
  gain?: number;
  trailColorMode?: EchoTrailColorMode;
  trailColor?: number;
  trailTol?: number;
}

export class EchoParams {
  enabled: boolean;
  mode: EchoMode;
  multiplier: number;
  threshold: number;
  gain: number;
  trailColorMode: EchoTrailColorMode;
  trailColor: number;
  trailTol: number;

  constructor(args: EchoParamsArgs = {}) {
    this.enabled = args.enabled ?? false;
    this.mode = args.mode ?? EchoMode.KEEP_BRIGHTNESS;
    this.multiplier = args.multiplier ?? 2;
    this.threshold = args.threshold ?? 0.9;
    this.gain = args.gain ?? 1.0;
    this.trailColorMode = args.trailColorMode ?? EchoTrailColorMode.OFF;
    this.trailColor = maskArgb(args.trailColor ?? ECHO_TRAIL_COLOR_DEFAULT);
    this.trailTol = args.trailTol ?? 0.3;
  }

  /** 域钳之后的同一份参数（幂等）。落盘/下发前必须过这一关 */
  sanitize(): EchoParams {
    return new EchoParams({
      enabled: this.enabled,
      mode: this.mode,
      multiplier: this.multiplier >= ECHO_MULTIPLIER_MIN && this.multiplier <= ECHO_MULTIPLIER_MAX
        ? this.multiplier : 2,
      threshold: echoClamp(this.threshold, ECHO_THRESHOLD_MIN, ECHO_THRESHOLD_MAX, 0.9),
      gain: echoClamp(this.gain, 0, ECHO_GAIN_MAX, 1),
      trailColorMode: this.trailColorMode,
      trailColor: maskArgb(this.trailColor),
      trailTol: echoClamp(this.trailTol, ECHO_TRAIL_TOL_MIN, ECHO_TRAIL_TOL_MAX, 0.3)
    });
  }

  /** 字段级相等（测试与快照对账用；ArkTS 无 data class 相等） */
  sameAs(o: EchoParams): boolean {
    return this.enabled === o.enabled && this.mode === o.mode && this.multiplier === o.multiplier &&
      this.threshold === o.threshold && this.gain === o.gain &&
      this.trailColorMode === o.trailColorMode && this.trailColor === o.trailColor &&
      this.trailTol === o.trailTol;
  }
}

/** 出厂默认：关、保持亮度、2 倍、白（补丁关） */
export const ECHO_DEFAULT: EchoParams = new EchoParams();

/** 光弧倍数 → 反馈衰减系数 `k = 0.5^(1/(N−1))`（域外按 2 处理） */
export function echoDecayOf(multiplier: number): number {
  const n: number = Math.max(ECHO_MULTIPLIER_MIN, Math.floor(multiplier));
  return Math.pow(0.5, 1 / (n - 1));
}

/** 累积趟源像素门控模式 → uniform uEchoMask：0=不筛 1=择 2=除；KB 档恒 0 */
export function echoTrailMaskOf(p: EchoParams): number {
  if (p.mode !== EchoMode.TRAIL) {
    return 0;
  }
  if (p.trailColorMode === EchoTrailColorMode.ONLY) {
    return 1;
  }
  if (p.trailColorMode === EchoTrailColorMode.EXCEPT) {
    return 2;
  }
  return 0;
}

/** 合成趟拖尾染色模式 → uniform uEchoTintMode：0=不染 1=加 2=减；KB 档恒 0 */
export function echoTrailTintOf(p: EchoParams): number {
  if (p.mode !== EchoMode.TRAIL) {
    return 0;
  }
  if (p.trailColorMode === EchoTrailColorMode.ADD) {
    return 1;
  }
  if (p.trailColorMode === EchoTrailColorMode.SUBTRACT) {
    return 2;
  }
  return 0;
}

/** 补丁色 → 0..1 三元组（uniform 用；只取 RGB） */
export function echoTrailTintRgbOf(p: EchoParams): Array<number> {
  const v: number = maskArgb(p.trailColor);
  return [
    ((v >> 16) & 0xFF) / 255,
    ((v >> 8) & 0xFF) / 255,
    (v & 0xFF) / 255
  ];
}

/** 择/除色度容差（uniform 用；sanitize 后取值） */
export function echoTrailTolOf(p: EchoParams): number {
  return p.sanitize().trailTol;
}

/**
 * Echo 参数 → 单串持久化键（与 encodeGlow 同族：`key=value;` 串，键序固定）。
 * 浮点按 JS Number 输出（`String(1.0)="1"`）；本平台自产自销，往返由 parseFloat 保证。
 */
export function encodeEcho(params: EchoParams): string {
  const p: EchoParams = params.sanitize();
  return 'enabled=' + (p.enabled ? '1' : '0') +
    ';mode=' + echoModeName(p.mode) +
    ';multiplier=' + p.multiplier +
    ';threshold=' + p.threshold +
    ';gain=' + p.gain +
    ';tcm=' + echoTrailColorModeName(p.trailColorMode) +
    ';tc=' + maskArgb(p.trailColor).toString(16).toUpperCase() +
    ';ttol=' + p.trailTol;
}

/** 单串 → EchoParams；任何一处不认识/解析失败都**整串回默认**（坏值不猜近似值） */
export function decodeEcho(raw: string | undefined): EchoParams {
  if (raw === undefined || raw.trim() === '') {
    return ECHO_DEFAULT;
  }
  const values: Map<string, string> = new Map<string, string>();
  for (const pair of raw.split(';')) {
    const eq: number = pair.indexOf('=');
    if (eq <= 0) {
      continue;
    }
    values.set(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
  }
  const enabledRaw: string | undefined = values.get('enabled');
  if (enabledRaw !== '1' && enabledRaw !== '0') {
    return ECHO_DEFAULT;
  }
  const enabled: boolean = enabledRaw === '1';
  const modeRaw: string | undefined = values.get('mode');
  let mode: EchoMode;
  if (modeRaw === 'KEEP_BRIGHTNESS') {
    mode = EchoMode.KEEP_BRIGHTNESS;
  } else if (modeRaw === 'TRAIL') {
    mode = EchoMode.TRAIL;
  } else {
    return ECHO_DEFAULT;
  }
  const multiplierRaw: string | undefined = values.get('multiplier');
  const thresholdRaw: string | undefined = values.get('threshold');
  const gainRaw: string | undefined = values.get('gain');
  if (multiplierRaw === undefined || thresholdRaw === undefined || gainRaw === undefined) {
    return ECHO_DEFAULT;
  }
  const multiplier: number = parseInt(multiplierRaw, 10);
  const threshold: number = parseFloat(thresholdRaw);
  const gain: number = parseFloat(gainRaw);
  if (!Number.isFinite(multiplier) || !Number.isFinite(threshold) || !Number.isFinite(gain)) {
    return ECHO_DEFAULT;
  }
  let trailColorMode: EchoTrailColorMode = EchoTrailColorMode.OFF;
  if (values.has('tcm')) {
    const tcm: string | undefined = values.get('tcm');
    if (tcm === 'OFF') {
      trailColorMode = EchoTrailColorMode.OFF;
    } else if (tcm === 'ADD') {
      trailColorMode = EchoTrailColorMode.ADD;
    } else if (tcm === 'SUBTRACT') {
      trailColorMode = EchoTrailColorMode.SUBTRACT;
    } else if (tcm === 'ONLY') {
      trailColorMode = EchoTrailColorMode.ONLY;
    } else if (tcm === 'EXCEPT') {
      trailColorMode = EchoTrailColorMode.EXCEPT;
    } else {
      return ECHO_DEFAULT;
    }
  }
  let trailColor: number = ECHO_TRAIL_COLOR_DEFAULT;
  if (values.has('tc')) {
    const tc: string | undefined = values.get('tc');
    const parsed: number = tc === undefined ? NaN : parseInt(tc, 16);
    if (!Number.isFinite(parsed)) {
      return ECHO_DEFAULT;
    }
    trailColor = maskArgb(parsed);
  }
  let trailTol: number = 0.3;
  if (values.has('ttol')) {
    const ttol: string | undefined = values.get('ttol');
    const parsed: number = ttol === undefined ? NaN : parseFloat(ttol);
    if (!Number.isFinite(parsed)) {
      return ECHO_DEFAULT;
    }
    trailTol = parsed;
  }
  return new EchoParams({
    enabled: enabled,
    mode: mode,
    multiplier: multiplier,
    threshold: threshold,
    gain: gain,
    trailColorMode: trailColorMode,
    trailColor: trailColor,
    trailTol: trailTol
  }).sanitize();
}

/** 运行期状态快照（DIRECT 恒 available=false，与 GlowStatus 同构但字段更少） */
export class EchoStatus {
  available: boolean;
  enabled: boolean;
  broken: boolean;

  constructor(available: boolean = false, enabled: boolean = false, broken: boolean = false) {
    this.available = available;
    this.enabled = enabled;
    this.broken = broken;
  }
}

/**
 * 残影状态行该显示哪一句（空串 = 不显示）。优先级：DIRECT 先说清楚 → 关着不显示 → 停用必可见。
 */
export function echoStatusNote(status: EchoStatus | undefined, enabled: boolean, gpuMode: boolean): string {
  if (!gpuMode) {
    return '残影需 GPU 渲染模式（直通模式不可用）';
  }
  if (!enabled || status === undefined) {
    return '';
  }
  if (status.broken) {
    return '残影已停用（GPU 链报错，预览/录制其余部分不受影响）';
  }
  return '';
}
