/**
 * 录制页 HUD 专用 token 与规格（直译上游 Android ui/design/HudP1.kt，零平台依赖）。
 * 口径：只新增常量，复用 P0 的 WotaDock.METRICS 与 WotaStarRing.SPEC 几何。
 */
import { WotaDock, WotaStarRing } from './DockSpec';
import { WotaShape } from '../ui/WotaTokens';

/** 录制页 HUD 颜色（ARGB 字符串，ArkUI #AARRGGBB） */
export class HudP1Colors {
  /** 左右轨道圆钮实底（画布 05：#0A0A0A） */
  static readonly railCircle: string = '#FF0A0A0A';
  /** 轨道标签 / 顶栏图标 / 读数标签（#A6A6A6） */
  static readonly textMid: string = '#FFA6A6A6';
  /** 读数主值 / 高亮纯白 */
  static readonly white: string = '#FFFFFFFF';
}

/** 左右工具列单件规格（画布 05 §1.2：圆钮 40×40 + 18 图标 + 圆下 3dp + 9sp 标签，步长 63） */
export class HudRailSpec {
  static readonly STANDARD: HudRailSpec = new HudRailSpec();
  static readonly COMPACT: HudRailSpec = new HudRailSpec(
    36, 16, 8, 2, 2, 20, 50,
    HudP1Colors.railCircle, 0.18, '#EBFFFFFF', HudP1Colors.textMid, 10, 0.18, 0.55
  );
  static readonly MINI: HudRailSpec = new HudRailSpec(
    30, 14, 7, 1, 4, 16, 43,
    HudP1Colors.railCircle, 0.18, '#EBFFFFFF', HudP1Colors.textMid, 9, 0.18, 0.55
  );

  button: number;
  icon: number;
  label: number;
  dotGap: number;
  itemGap: number;
  edgeInset: number;
  pitch: number;
  circleFill: string;
  borderAlpha: number;
  iconTint: string;
  labelColor: string;
  labelLineHeight: number;
  /** 选中态（brand 18% 底 + brand 55% 边） */
  selectedFillAlpha: number;
  selectedBorderAlpha: number;

  constructor(
    button: number = 40,
    icon: number = 18,
    label: number = 9,
    dotGap: number = 3,
    itemGap: number = 8,
    edgeInset: number = 24,
    pitch: number = 63,
    circleFill: string = HudP1Colors.railCircle,
    borderAlpha: number = 0.18,
    iconTint: string = '#EBFFFFFF',
    labelColor: string = HudP1Colors.textMid,
    labelLineHeight: number = 12,
    selectedFillAlpha: number = 0.18,
    selectedBorderAlpha: number = 0.55
  ) {
    this.button = button;
    this.icon = icon;
    this.label = label;
    this.dotGap = dotGap;
    this.itemGap = itemGap;
    this.edgeInset = edgeInset;
    this.pitch = pitch;
    this.circleFill = circleFill;
    this.borderAlpha = borderAlpha;
    this.iconTint = iconTint;
    this.labelColor = labelColor;
    this.labelLineHeight = labelLineHeight;
    this.selectedFillAlpha = selectedFillAlpha;
    this.selectedBorderAlpha = selectedBorderAlpha;
  }

  /**
   * 录制页与编辑页共享的精密对称轨规格（唯一真源）：
   * - 平板大屏 tallScreen=true：Standard（40dp 圆钮，步距 63）；
   * - 手机横屏 tallScreen=false：29dp 圆钮 + 1.5 间隙 + 9.5sp 标签 + 2 项间距 = 精确 42dp 步距。
   */
  static unifiedFor(tallScreen: boolean): HudRailSpec {
    if (tallScreen) {
      return HudRailSpec.STANDARD;
    }
    return new HudRailSpec(
      29, 14, 8, 1.5, 2, 14, 42,
      HudP1Colors.railCircle, 0.18, '#EBFFFFFF', HudP1Colors.textMid, 9.5, 0.18, 0.55
    );
  }
}

/**
 * 按实际可用宽高动态计算 Dock 视觉比例（相对画布 05 的 334×88dp）：
 * 高度基准 (heightDp/900) 钳 0.62..1；宽度基准横屏不超过 42%、竖屏不超过 76%（334 基准）；
 * 取小后钳在 0.58..1。不改变 WotaDock.METRICS 常量。
 */
export function dockScaleFor(widthDp: number, heightDp: number): number {
  if (widthDp <= 0 || heightDp <= 0) {
    return 1;
  }
  const landscape: boolean = widthDp >= heightDp;
  const byHeight: number = Math.max(0.62, Math.min(1, heightDp / 900));
  const maxWidth: number = widthDp * (landscape ? 0.42 : 0.76);
  const byWidth: number = maxWidth / 334;
  return Math.max(0.58, Math.min(1, Math.min(byHeight, byWidth)));
}

/** 按可用带高和条目数动态选轨道规格（总高 ≤ 带高 86% 才采用）：Standard → Compact → Mini */
export function railSpecFor(bandHeightDp: number, itemCount: number): HudRailSpec {
  if (itemCount <= 0) {
    return HudRailSpec.STANDARD;
  }
  const fits = (spec: HudRailSpec): boolean => {
    const itemH: number = spec.button + spec.dotGap + spec.labelLineHeight;
    const total: number = itemCount * itemH + (itemCount - 1) * spec.itemGap;
    return total <= bandHeightDp * 0.86;
  };
  if (fits(HudRailSpec.STANDARD)) {
    return HudRailSpec.STANDARD;
  }
  if (fits(HudRailSpec.COMPACT)) {
    return HudRailSpec.COMPACT;
  }
  return HudRailSpec.MINI;
}

/** 顶栏 4 钮规格（画布 05 §1.1：32×32，图标 14，token 圆角 level5=12，画布原值 r10 登记） */
export class HudTopButtonSpec {
  static readonly DEFAULT: HudTopButtonSpec = new HudTopButtonSpec();

  size: number;
  corner: number;
  canvasCorner: number;
  fillAlpha: number;
  borderAlpha: number;
  icon: number;
  iconTint: string;
  gap: number;
  selectedFillAlpha: number;
  selectedBorderAlpha: number;

  constructor(
    size: number = 32,
    corner: number = WotaShape.LEVEL5,
    canvasCorner: number = 10,
    fillAlpha: number = 0.08,
    borderAlpha: number = 0.18,
    icon: number = 14,
    iconTint: string = HudP1Colors.textMid,
    gap: number = 16,
    selectedFillAlpha: number = 0.18,
    selectedBorderAlpha: number = 0.55
  ) {
    this.size = size;
    this.corner = corner;
    this.canvasCorner = canvasCorner;
    this.fillAlpha = fillAlpha;
    this.borderAlpha = borderAlpha;
    this.icon = icon;
    this.iconTint = iconTint;
    this.gap = gap;
    this.selectedFillAlpha = selectedFillAlpha;
    this.selectedBorderAlpha = selectedBorderAlpha;
  }
}

/** 顶栏 4 钮顺序（画布 05：提示 / 线 / 分屏 / 设置） */
export class HudTopBar {
  static readonly BUTTON_COUNT: number = 4;
  static readonly BUTTON: HudTopButtonSpec = HudTopButtonSpec.DEFAULT;
  static readonly ORDER: Array<string> = ['stanceHint', 'stanceLine', 'split', 'settings'];
}

/** 右下读数规格（画布 05 §1.4：裸文字无底；标签 9sp #A6A6A6，值 15sp 白等宽；3 列×2 行） */
export class HudReadoutSpec {
  static readonly DEFAULT: HudReadoutSpec = new HudReadoutSpec();

  label: number;
  labelLineHeight: number;
  value: number;
  valueLineHeight: number;
  labelToValueGap: number;
  rowGap: number;
  rowPitch: number;
  columnPitch: number;
  wideColumns: number;
  wideRows: number;
  narrowColumns: number;
  itemCount: number;
  labelColor: string;
  valueColor: string;

  constructor(
    label: number = 9,
    labelLineHeight: number = 12,
    value: number = 15,
    valueLineHeight: number = 20,
    labelToValueGap: number = 4,
    rowGap: number = 15,
    rowPitch: number = 51,
    columnPitch: number = 139,
    wideColumns: number = 3,
    wideRows: number = 2,
    narrowColumns: number = 2,
    itemCount: number = 6,
    labelColor: string = HudP1Colors.textMid,
    valueColor: string = HudP1Colors.white
  ) {
    this.label = label;
    this.labelLineHeight = labelLineHeight;
    this.value = value;
    this.valueLineHeight = valueLineHeight;
    this.labelToValueGap = labelToValueGap;
    this.rowGap = rowGap;
    this.rowPitch = rowPitch;
    this.columnPitch = columnPitch;
    this.wideColumns = wideColumns;
    this.wideRows = wideRows;
    this.narrowColumns = narrowColumns;
    this.itemCount = itemCount;
    this.labelColor = labelColor;
    this.valueColor = valueColor;
  }

  /** 手机横屏紧凑档（总高 ≤ 28dp = 2×14dp；平板 ≤ 42dp = 2×21dp） */
  static unifiedFor(tallScreen: boolean): HudReadoutSpec {
    if (tallScreen) {
      return HudReadoutSpec.DEFAULT;
    }
    return new HudReadoutSpec(
      8.5, 10.5, 12.5, 15, 1.5, 7, 28,
      139, 3, 2, 2, 6,
      HudP1Colors.textMid, HudP1Colors.white
    );
  }
}

/** Dock 侧槽规格（画布 05 §1.5：64×48 r24，白 10% 底 + 白 16% 边；几何复用 WotaDock.METRICS） */
export class HudDockSlotSpec {
  static readonly WIDTH: number = WotaDock.METRICS.sideSlotWidth;
  static readonly HEIGHT: number = WotaDock.METRICS.sideSlotHeight;
  static readonly CORNER: number = WotaDock.METRICS.sideSlotCorner;
  static readonly CORNER_TOKEN: number = WotaShape.LEVEL7;

  static readonly FILL_ALPHA: number = 0.10;
  static readonly BORDER_ALPHA: number = 0.16;
  static readonly FILL: string = '#1AFFFFFF';
  static readonly BORDER: string = '#29FFFFFF';

  static readonly LABEL_SIZE: number = 10;
  static readonly LABEL_COLOR: string = '#FFFFFFFF';
  static readonly SUB_LABEL_SIZE: number = 7;
  static readonly SUB_LABEL_COLOR: string = '#FFA6A6A6';

  static readonly GALLERY_CARD: string = '#73ED6F21';
  static readonly GALLERY_TOP: string = '#661F71FF';
  static readonly GALLERY_BORDER: string = '#47FFFFFF';
  static readonly GALLERY_CARD_WIDTH: number = 30;
  static readonly GALLERY_CARD_HEIGHT: number = 16;
  static readonly GALLERY_CARD_CORNER: number = 4;
  static readonly GALLERY_TOP_HEIGHT: number = 7;
}

/** 星环动效常量（画布 22 参数表 + 05 静态几何；静态几何全部读 WotaStarRing.SPEC） */
export class StarRingMotion {
  static readonly IDLE_PERIOD_MS: number = 12000;
  static readonly RECORDING_PERIOD_MS: number = 4000;
  static readonly SATELLITE_DIAMETER: number = 6.8;
  static readonly TILT_DEG: number = 24;
  static readonly BREATH_SCALE: number = 0.02;
  static readonly BREATH_PERIOD_MS: number = 4000;
  static readonly BURST_MS: number = 420;
  static readonly STOP_SETTLE_MS: number = 160;

  /** 第二层内轨道：88×20、1vp、橙 22% */
  static readonly INNER_ORBIT_ALPHA: number = 0.22;
  /** 进度未满时蓝环底轨透明度（在 brand 90% 上再乘） */
  static readonly RING_TRACK_ALPHA: number = 0.22;

  static readonly ORBIT_STROKE: number = 2;
  static readonly INNER_ORBIT_STROKE: number = 1;
  static readonly INNER_ORBIT_WIDTH: number = 88;
  static readonly INNER_ORBIT_HEIGHT: number = 20;
  static readonly HIGHLIGHT_DIAMETER: number = 14;
  static readonly CANVAS_SIZE: number = 120;

  static readonly RING_COLOR: string = '#E61F71FF';
  static readonly ORBIT_COLOR: string = '#80ED6F21';
  static readonly INNER_ORBIT_COLOR: string = '#38ED6F21';
  static readonly HALO_COLOR: string = '#241F71FF';
  static readonly PLANET_COLOR: string = '#FFE84026';
  static readonly PLANET_HIGHLIGHT_COLOR: string = '#40FFFFFF';
  static readonly SATELLITE_COLOR: string = '#FFED6F21';

  /** 画布 22 的蓝环未录制淡态（35%）；默认用 05 的 90%（RING_COLOR） */
  static readonly WIREFRAME_RING_ALPHA: number = 0.35;

  // ---- 以下几何/时长直接派生自 P0 WotaStarRing.SPEC（不复制数值） ----
  static readonly PLANET_DIAMETER: number = WotaStarRing.SPEC.planetDiameter;
  static readonly RING_DIAMETER: number = WotaStarRing.SPEC.ringDiameter;
  static readonly RING_STROKE: number = WotaStarRing.SPEC.ringStroke;
  static readonly GAP_DEGREES: number = WotaStarRing.SPEC.gapDegrees;
  static readonly ORBIT_WIDTH: number = WotaStarRing.SPEC.orbitWidth;
  static readonly ORBIT_HEIGHT: number = WotaStarRing.SPEC.orbitHeight;
  static readonly HALO_DIAMETER: number = WotaStarRing.SPEC.haloDiameter;
  static readonly BURST_DURATION_MS: number = WotaStarRing.SPEC.burstDurationMs;
  static readonly MAX_LAYERS: number = WotaStarRing.SPEC.maxLayers;
}

/** 工具胶囊 87 三种主题（无效果 / 基础模糊 / 液态玻璃） */
export enum WotaToolCapsuleTheme {
  NONE = 'NONE',
  BASE = 'BASE',
  QUALITY = 'QUALITY'
}

/** 工具胶囊 87 规格：96×40 r20；常态白 7% + 白 12% 边；选中 brand 18% + brand 55% 边 */
export class WotaToolCapsuleSpec {
  static readonly WIDTH: number = 96;
  static readonly HEIGHT: number = 40;
  static readonly CORNER: number = 20;
  static readonly TEXT_SIZE: number = 11;
  static readonly TEXT_LINE_HEIGHT: number = 15;

  static readonly REST_FILL_ALPHA: number = 0.07;
  static readonly REST_BORDER_ALPHA: number = 0.12;
  static readonly SELECTED_FILL_ALPHA: number = 0.18;
  static readonly SELECTED_BORDER_ALPHA: number = 0.55;

  static readonly REST_FILL: string = '#12FFFFFF';
  static readonly REST_BORDER: string = '#1FFFFFFF';
  static readonly SELECTED_FILL: string = '#2E1F71FF';
  static readonly SELECTED_BORDER: string = '#8C1F71FF';

  static readonly BASE_BLUR_DP: number = 4;
  static readonly QUALITY_LIGHT_INTENSITY: number = 0.8;
  static readonly QUALITY_REFRACTION: number = 0.8;
  static readonly QUALITY_DEPTH: number = 20;
  static readonly QUALITY_SPLAY: number = 0.2;
  static readonly QUALITY_LIGHT_ANGLE_DEG: number = -45;
  static readonly DEFAULT_THEME: WotaToolCapsuleTheme = WotaToolCapsuleTheme.QUALITY;
}
