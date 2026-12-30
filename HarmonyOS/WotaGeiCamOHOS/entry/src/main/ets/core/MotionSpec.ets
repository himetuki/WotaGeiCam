/**
 * 三档动效规格纯层（上游 ui/anim/Motion.kt 与 ui/anim/WotaSpring.kt 直译，v2.3 定稿）。
 *
 * 三档：PLAIN（简洁/无动画，线性降级）、FLUENT（流畅，415ms S 型缓动）、LIQUID（液态 Q 弹弹簧）。
 * 另支持系统「减少动效」（reduced=true）时一切时长归 0、形变停用。
 * 纯逻辑，不 import 平台 Kit；ArkUI 消费面按 MotionTiming 转成 curves.cubicBezierCurve / springMotion。
 */
import { WotaMotion } from '../ui/WotaTokens';

/** 动效档（与设置页 motion_mode 持久化字符串逐字一致） */
export enum MotionMode {
  PLAIN = 'PLAIN',
  FLUENT = 'FLUENT',
  LIQUID = 'LIQUID'
}

/** 解析设置页持久化值：坏串/未知值回 FLUENT（与 MotionModeStore 同口径） */
export function parseMotionMode(raw: string): MotionMode {
  if (raw === 'PLAIN') {
    return MotionMode.PLAIN;
  }
  if (raw === 'LIQUID') {
    return MotionMode.LIQUID;
  }
  return MotionMode.FLUENT;
}

/** 弹簧参数令牌（对应上游 WotaSpringSpec；单位秒/无量纲） */
export class WotaSpringSpec {
  response: number;
  dampingFraction: number;

  constructor(response: number, dampingFraction: number) {
    this.response = response;
    this.dampingFraction = dampingFraction;
  }
}

/** v2.3 液态 Q 弹槽位（对应上游 WotaSpring） */
export class WotaSpring {
  static readonly FLOAT: WotaSpringSpec = new WotaSpringSpec(0.32, 0.65);
  static readonly OFFSET: WotaSpringSpec = new WotaSpringSpec(0.42, 0.80);
  static readonly PRESS: WotaSpringSpec = new WotaSpringSpec(0.20, 0.90);
}

/** 曲线类型：线性 / 全工程 S 型缓动 / 液态弹簧 */
export enum MotionCurveKind {
  LINEAR = 'LINEAR',
  EASING = 'EASING',
  SPRING = 'SPRING'
}

/** 单条动效规格（固定时长走 durationMs；弹簧档走 response+damping） */
export class MotionTiming {
  kind: MotionCurveKind;
  durationMs: number;
  response: number;
  damping: number;

  constructor(kind: MotionCurveKind, durationMs: number = 0, response: number = 0, damping: number = 0) {
    this.kind = kind;
    this.durationMs = durationMs;
    this.response = response;
    this.damping = damping;
  }
}

/**
 * 动画规格集合（对应上游 MotionSpec）：
 * - timeScale 仅取证用倍率，非法值（0/负数/NaN/Inf）一律退回 1；
 * - reduced=true 时一切时长缩为 0、磁吸/形变停用；
 * - 弹簧档（LIQUID）无固定时长，由 response/damping 表达（与 ArkUI curves.springMotion 同参数语义）。
 */
export class MotionSpec {
  static readonly PLAIN_MS: number = 120;
  static readonly COMMIT_MS: number = WotaMotion.COMMIT_MS;
  static readonly LIQUID_MS: number = 260;

  readonly mode: MotionMode;
  readonly reduced: boolean;
  /** 生效倍率（非法输入已回落 1） */
  readonly scale: number;

  readonly floatTiming: MotionTiming;
  readonly offsetTiming: MotionTiming;
  readonly pressTiming: MotionTiming;
  readonly permBreathHalfTiming: MotionTiming;
  readonly staggerInTiming: MotionTiming;
  readonly magneticTiming: MotionTiming;
  readonly toastRiseTiming: MotionTiming;
  readonly intSizeTiming: MotionTiming;
  readonly enterTiming: MotionTiming;
  readonly interactTiming: MotionTiming;
  readonly exitTiming: MotionTiming;
  readonly wiggleHalfTiming: MotionTiming;

  readonly magneticEnabled: boolean;
  readonly toastRiseDp: number;
  readonly titleRiseDp: number;
  readonly permBreathEnabled: boolean;
  readonly emberSliderEnabled: boolean;
  readonly pressScale: number;
  readonly wiggleEnabled: boolean;
  readonly durationMs: number;
  readonly enterMs: number;
  readonly interactMs: number;
  readonly exitMs: number;
  readonly intSizeDurationMs: number;
  readonly wiggleHalfDurationMs: number;

  constructor(
    mode: MotionMode = MotionMode.FLUENT,
    timeScale: number = 1,
    reduced: boolean = false
  ) {
    this.mode = mode;
    this.reduced = reduced;
    this.scale = Number.isFinite(timeScale) && timeScale > 0 ? timeScale : 1;

    // 固定时长（reduced 恒 0）
    this.durationMs = this.scaled(mode === MotionMode.PLAIN ? MotionSpec.PLAIN_MS
      : (mode === MotionMode.FLUENT ? MotionSpec.COMMIT_MS : MotionSpec.LIQUID_MS));
    this.enterMs = this.scaled(WotaMotion.ENTER_MS);
    this.interactMs = this.scaled(WotaMotion.INTERACT_MS);
    this.exitMs = this.scaled(WotaMotion.EXIT_MS);
    this.intSizeDurationMs = this.scaled(WotaMotion.INTERACT_MS);
    this.wiggleHalfDurationMs = Math.max(1, this.scaled(120));

    // 标量变换（alpha / scale / 归一化位移）
    if (mode === MotionMode.PLAIN) {
      this.floatTiming = new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    } else if (mode === MotionMode.FLUENT) {
      this.floatTiming = new MotionTiming(this.fluentKind(), this.scaled(MotionSpec.COMMIT_MS));
    } else {
      this.floatTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.FLOAT);
    }

    // 像素位移（面板/抽屉）
    if (mode === MotionMode.PLAIN) {
      this.offsetTiming = new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    } else if (mode === MotionMode.FLUENT) {
      this.offsetTiming = new MotionTiming(this.fluentKind(), this.scaled(MotionSpec.COMMIT_MS));
    } else {
      this.offsetTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.OFFSET);
    }

    // 进场慢 / 项交互中 / 退出快
    this.enterTiming = new MotionTiming(this.fluentKind(), this.scaled(WotaMotion.ENTER_MS));
    this.interactTiming = new MotionTiming(this.fluentKind(), this.scaled(WotaMotion.INTERACT_MS));
    this.exitTiming = new MotionTiming(this.fluentKind(), this.scaled(WotaMotion.EXIT_MS));

    // 权限状态呼吸半程
    if (mode === MotionMode.LIQUID) {
      this.permBreathHalfTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.FLOAT);
    } else if (mode === MotionMode.FLUENT) {
      this.permBreathHalfTiming = new MotionTiming(this.fluentKind(), this.scaled(800));
    } else {
      this.permBreathHalfTiming = new MotionTiming(MotionCurveKind.LINEAR, 0);
    }

    // 错峰入场（单行）
    if (mode === MotionMode.LIQUID) {
      this.staggerInTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTimingOf(0.18, 0.65);
    } else if (mode === MotionMode.FLUENT) {
      this.staggerInTiming = new MotionTiming(this.fluentKind(), this.scaled(180));
    } else {
      this.staggerInTiming = new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    }

    // 顶栏返回磁吸
    if (mode === MotionMode.PLAIN) {
      this.magneticTiming = new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    } else if (mode === MotionMode.FLUENT) {
      this.magneticTiming = new MotionTiming(this.fluentKind(), this.scaled(MotionSpec.COMMIT_MS));
    } else {
      this.magneticTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.OFFSET);
    }

    // Toast 短位移
    if (mode === MotionMode.LIQUID) {
      this.toastRiseTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.FLOAT);
    } else if (mode === MotionMode.FLUENT) {
      this.toastRiseTiming = new MotionTiming(this.fluentKind(), this.scaled(MotionSpec.COMMIT_MS));
    } else {
      this.toastRiseTiming = new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    }

    // 容器随内容平滑变化宽高（统一 INTERACT_MS + S 曲线，reduced 恒 0）
    this.intSizeTiming = new MotionTiming(this.fluentKind(), this.scaled(WotaMotion.INTERACT_MS));

    // 按压反馈
    if (mode === MotionMode.LIQUID) {
      this.pressTiming = reduced
        ? new MotionTiming(MotionCurveKind.LINEAR, 0)
        : MotionSpec.springTiming(WotaSpring.PRESS);
    } else {
      this.pressTiming = new MotionTiming(this.fluentKind(), this.scaled(WotaMotion.INTERACT_MS));
    }

    this.wiggleHalfTiming = new MotionTiming(this.fluentKind(), this.wiggleHalfDurationMs);

    // 布尔/距离/幅度派生物
    this.magneticEnabled = !reduced;
    if (reduced) {
      this.toastRiseDp = 0;
    } else if (mode === MotionMode.LIQUID) {
      this.toastRiseDp = 8;
    } else if (mode === MotionMode.FLUENT) {
      this.toastRiseDp = 4;
    } else {
      this.toastRiseDp = 0;
    }
    this.titleRiseDp = this.toastRiseDp;
    this.permBreathEnabled = mode !== MotionMode.PLAIN && !reduced;
    this.emberSliderEnabled = mode !== MotionMode.PLAIN && !reduced;
    this.wiggleEnabled = mode !== MotionMode.PLAIN && !reduced;
    if (reduced) {
      this.pressScale = 1;
    } else if (mode === MotionMode.PLAIN) {
      this.pressScale = 0.98;
    } else {
      this.pressScale = 0.97;
    }
  }

  private scaled(ms: number): number {
    if (this.reduced) {
      return 0;
    }
    return Math.round(ms * this.scale);
  }

  private fluentKind(): MotionCurveKind {
    return this.reduced ? MotionCurveKind.LINEAR : MotionCurveKind.EASING;
  }

  private static springTiming(spring: WotaSpringSpec): MotionTiming {
    return new MotionTiming(MotionCurveKind.SPRING, 0, spring.response, spring.dampingFraction);
  }

  private static springTimingOf(response: number, damping: number): MotionTiming {
    return new MotionTiming(MotionCurveKind.SPRING, 0, response, damping);
  }

  /**
   * 设置页「动画风格」选中胶囊迁格：过渡由被点选项自身风格决定。
   * 液态 = spring 0.42/0.65；流畅 = 415ms S 曲线；无动画 = 120ms 线性；减少动效 = 0ms 直达。
   */
  capsuleTiming(clicked: MotionMode): MotionTiming {
    if (clicked === MotionMode.PLAIN) {
      return new MotionTiming(MotionCurveKind.LINEAR, this.scaled(MotionSpec.PLAIN_MS));
    }
    if (clicked === MotionMode.FLUENT) {
      return new MotionTiming(this.fluentKind(), this.scaled(MotionSpec.COMMIT_MS));
    }
    if (this.reduced) {
      return new MotionTiming(MotionCurveKind.LINEAR, 0);
    }
    return MotionSpec.springTimingOf(0.42, 0.65);
  }

  /** 内容错峰延迟：每行 +20ms、上限 60ms；PLAIN 或 reduced 恒 0 */
  staggerDelayMs(index: number): number {
    if (this.reduced || this.mode === MotionMode.PLAIN) {
      return 0;
    }
    return Math.min(60, Math.max(0, index) * 20);
  }
}

/** 菜单弹窗按三档解析出的入场与按压动效参数（纯数据） */
export class WotaMenuMotionParams {
  animateEntrance: boolean;
  initialScale: number;
  riseDp: number;
  staggerRows: boolean;
  rowPressScale: number;

  constructor(
    animateEntrance: boolean,
    initialScale: number,
    riseDp: number,
    staggerRows: boolean,
    rowPressScale: number
  ) {
    this.animateEntrance = animateEntrance;
    this.initialScale = initialScale;
    this.riseDp = riseDp;
    this.staggerRows = staggerRows;
    this.rowPressScale = rowPressScale;
  }
}

/** 菜单动效参数解析（对齐上游 menuMotionParamsFor） */
export function menuMotionParamsFor(motion: MotionSpec): WotaMenuMotionParams {
  if (!motion.magneticEnabled || motion.mode === MotionMode.PLAIN) {
    return new WotaMenuMotionParams(false, 1, 0, false, motion.pressScale);
  }
  if (motion.mode === MotionMode.FLUENT) {
    return new WotaMenuMotionParams(true, 0.95, motion.toastRiseDp, false, motion.pressScale);
  }
  return new WotaMenuMotionParams(true, 0.88, motion.toastRiseDp, true, motion.pressScale);
}
