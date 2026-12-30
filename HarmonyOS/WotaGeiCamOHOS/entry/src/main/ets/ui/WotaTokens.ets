/**
 * 光学黑玻璃设计系统令牌（上游 Android ui/design/Tokens.kt v2.3，2026-12-21 全界面改造）的 OHOS 纯层。
 *
 * 与既有 HudTokens.ets 并存：HudTokens 的取值被 ui-tokens 守卫逐字钉死（迁移前页面语义），
 * 本文件承接上游新色板/字阶/4vp 栅格/圆角阶梯/霜透光档/缓动/命中区，供新组件与后续阶段逐步消费。
 * 纯常量/纯函数，不 import 平台 Kit。
 */

/** 光学黑玻璃深色色板（对应上游 WotaColor v2.3；8 位带 # 为 ArkUI #AARRGGBB） */
export class WotaColor {
  // 语义色
  static readonly BRAND: string = '#FF1F71FF';
  static readonly WARNING: string = '#FFE84026';
  static readonly ALERT: string = '#FFED6F21';
  static readonly CONFIRM: string = '#FF64BB5C';
  // 中性明度阶梯
  static readonly BG: string = '#FF000000';
  static readonly SURFACE: string = '#FF1A1A1A';
  static readonly LAYER: string = '#FF262626';
  static readonly SURFACE_HIGH: string = '#FF262626';
  static readonly SURFACE_HIGHER: string = '#FF2E2E2E';
  static readonly DIVIDER: string = '#FF3A3A3A';
  static readonly OUTLINE: string = '#FF3A3A3A';
  // 文本三档
  static readonly TEXT_PRIMARY: string = '#FFFFFFFF';
  static readonly TEXT_HI: string = '#FFFFFFFF';
  static readonly TEXT_SECONDARY: string = '#A8FFFFFF';
  static readonly TEXT_MID: string = '#A8FFFFFF';
  static readonly TEXT_TERTIARY: string = '#66FFFFFF';
  static readonly TEXT_LO: string = '#66FFFFFF';
  // 强调色族
  static readonly ACCENT: string = '#FF1F71FF';
  static readonly ACCENT_SURFACE: string = '#FF0A59F7';
  static readonly ACCENT_ACTIVE: string = '#FF1F71FF';
  /** accent 压到 45% 不透明的「这颗能点」提示描边 */
  static readonly ACCENT_HINT: string = '#731F71FF';
  static readonly ACCENT_DIM: string = '#FF1F71FF';
  static readonly CHIP_BG: string = '#0C182431';
  static readonly ON_ACCENT: string = '#FFFFFFFF';
  static readonly REC: string = '#FFE84026';
  static readonly WARN: string = '#FFED6F21';
  // 播放进度条
  static readonly SLIDER_FILL: string = '#FFFFFFFF';
  static readonly SLIDER_REST: string = '#FF333333';
  // 播放页拉出钮 / 对焦琥珀
  static readonly PULL_OUT: string = '#FF4CD07D';
  static readonly FOCUS: string = '#FFE8A33D';
  // 参考线 / 遮罩 / 描边
  static readonly REF_LINE: string = '#CCFFFFFF';
  static readonly REF_LINE_RED: string = '#FFE53935';
  static readonly SCRIM: string = '#B3000000';
  static readonly ACRYLIC_BORDER: string = '#26FFFFFF';
  static readonly HUD_SCRIM: string = '#BF14120F';
  static readonly OUTLINE_INK: string = '#FF14120F';
}

/** 字阶（对应上游 WotaType；fp 字号与行高，权重走 ArkUI 字符串） */
export class WotaType {
  static readonly LABEL_FP: number = 11;
  static readonly LABEL_LINE: number = 14;
  static readonly LABEL_WEIGHT: string = '500';
  static readonly VALUE_FP: number = 16;
  static readonly VALUE_LINE: number = 20;
  static readonly VALUE_WEIGHT: string = '700';
  static readonly CHIP_FP: number = 13;
  static readonly CHIP_LINE: number = 18;
  static readonly CHIP_WEIGHT: string = '500';
  static readonly CAPTION_FP: number = 12;
  static readonly CAPTION_LINE: number = 16;
  static readonly CAPTION_WEIGHT: string = '400';
  static readonly TITLE_FP: number = 17;
  static readonly TITLE_LINE: number = 22;
  static readonly TITLE_WEIGHT: string = '600';
  static readonly MONO_FAMILY: string = 'monospace';
  static readonly MONO_WEIGHT: string = '500';
}

/** 4vp 栅格（vp） */
export class WotaSpace {
  static readonly XXS: number = 2;
  static readonly XS: number = 4;
  static readonly S: number = 8;
  static readonly M: number = 12;
  static readonly L: number = 16;
  static readonly XL: number = 24;
  static readonly XXL: number = 32;
  static readonly XXXL: number = 48;
}

/** 官方圆角阶梯与件位圆角（vp；对应上游 WotaShape） */
export class WotaShape {
  static readonly LEVEL1: number = 2;
  static readonly LEVEL2: number = 4;
  static readonly LEVEL3: number = 6;
  static readonly LEVEL4: number = 8;
  static readonly LEVEL5: number = 12;
  static readonly LEVEL6: number = 16;
  static readonly LEVEL7: number = 24;
  static readonly SHEET: number = 32;

  static readonly RADIUS_CARD: number = 16;
  static readonly RADIUS_LARGE: number = 16;
  static readonly RADIUS_SMALL: number = 8;
  static readonly RADIUS_MEDIUM: number = 12;

  static readonly CARD: number = 24;
  static readonly DIALOG: number = 32;
  static readonly MENU: number = 24;
  static readonly BUTTON: number = 16;
  static readonly CHIP: number = 8;
  static readonly ICON: number = 8;
  static readonly CHECK: number = 4;
}

/** 霜底板承载文字档位（上游 HudInkLevel） */
export enum HudInkLevel {
  /** 只有主文本与自带实底的选中态 */
  PRIMARY = 'PRIMARY',
  /** 含次级文本或着色语义 */
  SECONDARY = 'SECONDARY'
}

/** 次级档底板不透明度（0..1，透光 = 1 - 它，AA 达标上限 0xB3） */
export const FROST_ALPHA_GUARDED: number = 0xB3 / 255;
/** 主文本档底板不透明度（0..1，AA 达标下限 0xA6） */
export const FROST_ALPHA_CLEAR: number = 0xA6 / 255;

/** 「这张板承载什么文字」→「该用哪档透光」的桥函数 */
export function frostScrimAlphaFor(ink: HudInkLevel): number {
  return ink === HudInkLevel.PRIMARY ? FROST_ALPHA_CLEAR : FROST_ALPHA_GUARDED;
}

/** 描边宽度（vp） */
export class WotaStroke {
  /** 卡片高光边 */
  static readonly HAIRLINE: number = 1;
  /** 液态玻璃 45° 渐变折射描边 */
  static readonly GLASS: number = 0.75;
}

/** 动效时长常量（ms） */
export class WotaMotion {
  static readonly PRESS_MS: number = 240;
  /** FLUENT 档收尾时长（v2.3 定稿） */
  static readonly COMMIT_MS: number = 415;
  static readonly ENTER_MS: number = 750;
  static readonly INTERACT_MS: number = 240;
  static readonly EXIT_MS: number = 180;
}

/** 全工程唯一 S 型缓动（0.65, 0, 0.35, 1，对应上游 WotaEasing） */
export class WotaEasing {
  static readonly X1: number = 0.65;
  static readonly Y1: number = 0;
  static readonly X2: number = 0.35;
  static readonly Y2: number = 1;
}

/** 触控命中区下限与录制键三态尺寸（vp） */
export class WotaHit {
  static readonly MIN: number = 48;
  static readonly ICON_BUTTON: number = 38;
  static readonly ICON_GLYPH: number = 19;
  static readonly RECORD_TOUCH: number = 50;
  static readonly RECORD_RING: number = 46;
  static readonly RECORD_DOT: number = 34;
  static readonly RECORD_STOP: number = 18;
}
