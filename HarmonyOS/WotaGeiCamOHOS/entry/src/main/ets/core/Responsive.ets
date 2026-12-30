/**
 * 统一响应式纯函数（上游 ui/design/Responsive.kt 直译，2026-12-21 全界面适配）。
 * 全为纯计算，不 import 平台 Kit，便于 pure-test 直接断言。
 */
export class ResponsiveBreakpoints {
  /** 播放器窄于该宽度时启用两行顶栏 / 两行底栏 */
  static readonly PLAYER_NARROW_WIDTH_DP: number = 560;
  /** 弹窗距窗口左右边缘的最小安全缝 */
  static readonly POPUP_EDGE_MARGIN_DP: number = 6;
}

/** 设计宽按实际可用窗口宽钳制（<=1 或 density<=0 时原样返回设计宽） */
export function clampPopupWidthDp(
  designWidthDp: number,
  availableWidthPx: number,
  density: number,
  marginDp: number = ResponsiveBreakpoints.POPUP_EDGE_MARGIN_DP,
  minWidthDp: number = 120
): number {
  if (designWidthDp <= 0) {
    return 0;
  }
  if (availableWidthPx <= 1 || density <= 0) {
    return designWidthDp;
  }
  const availableDp: number = availableWidthPx / density;
  const maxUsable: number = Math.max(minWidthDp, availableDp - marginDp * 2);
  return Math.min(designWidthDp, maxUsable);
}

/** 播放器窄屏判据：顶栏改两行、底栏改两行 */
export function isNarrowPlayerWidth(widthDp: number): boolean {
  return widthDp < ResponsiveBreakpoints.PLAYER_NARROW_WIDTH_DP;
}

/** 相册未显式设置列数时的自适应列数：<480 -> 2 列；480-719 -> 3 列；>=720 -> 4 列 */
export function galleryAutoColumns(widthDp: number): number {
  if (widthDp < 480) {
    return 2;
  }
  if (widthDp < 720) {
    return 3;
  }
  return 4;
}

function galleryMinCardWidthDp(fontScale: number): number {
  return 128 + Math.max(0, fontScale - 1) * 40;
}

function galleryPageMarginDp(widthDp: number): number {
  return widthDp < 480 ? 16 : 32;
}

function galleryEndMarginDp(widthDp: number): number {
  return widthDp >= 1200 ? 48 : galleryPageMarginDp(widthDp);
}

function galleryColumnGapDp(widthDp: number): number {
  return widthDp < 480 ? 12 : 16;
}

/** 当前可用宽度下允许的最大列数（由最小可读卡宽与列距推导） */
export function galleryMaxColumns(widthDp: number, fontScale: number = 1): number {
  if (widthDp <= 0) {
    return 1;
  }
  const inner: number = Math.max(1, widthDp - galleryPageMarginDp(widthDp) - galleryEndMarginDp(widthDp));
  const gap: number = galleryColumnGapDp(widthDp);
  const minCard: number = galleryMinCardWidthDp(fontScale);
  const raw: number = Math.trunc((inner + gap) / (minCard + gap));
  return Math.min(5, Math.max(1, raw));
}

/** 请求列数在当前屏宽下实际可用的列数：只能收窄不能放大 */
export function galleryEffectiveColumns(
  requestedColumns: number,
  widthDp: number,
  fontScale: number = 1
): number {
  const req: number = Math.min(5, Math.max(1, requestedColumns));
  return Math.max(1, Math.min(req, galleryMaxColumns(widthDp, fontScale)));
}

/** 竖屏/窄屏列数 chip 的下一档：2..maxColumns 循环 */
export function nextGalleryColumnsWithin(current: number, maxColumns: number): number {
  const cap: number = Math.min(5, Math.max(2, maxColumns));
  const allTiers: Array<number> = [2, 3, 4, 5];
  const tiers: Array<number> = [];
  for (const t of allTiers) {
    if (t <= cap) {
      tiers.push(t);
    }
  }
  const idx: number = tiers.indexOf(current);
  if (idx < 0) {
    return tiers[0];
  }
  return tiers[(idx + 1) % tiers.length];
}

/** 相册网格的响应式几何（纯数据） */
export class GalleryGridMetrics {
  columns: number;
  pageMarginDp: number;
  endMarginDp: number;
  columnGapDp: number;
  rowGapDp: number;
  topPadDp: number;
  bottomPadDp: number;
  cardWidthDp: number;
  thumbHeightDp: number;
  cornerDp: number;
  scrimHeightDp: number;
  compact: boolean;

  constructor(
    columns: number,
    pageMarginDp: number,
    endMarginDp: number,
    columnGapDp: number,
    rowGapDp: number,
    topPadDp: number,
    bottomPadDp: number,
    cardWidthDp: number,
    thumbHeightDp: number,
    cornerDp: number,
    scrimHeightDp: number,
    compact: boolean
  ) {
    this.columns = columns;
    this.pageMarginDp = pageMarginDp;
    this.endMarginDp = endMarginDp;
    this.columnGapDp = columnGapDp;
    this.rowGapDp = rowGapDp;
    this.topPadDp = topPadDp;
    this.bottomPadDp = bottomPadDp;
    this.cardWidthDp = cardWidthDp;
    this.thumbHeightDp = thumbHeightDp;
    this.cornerDp = cornerDp;
    this.scrimHeightDp = scrimHeightDp;
    this.compact = compact;
  }
}

/** 按实际网格可用宽度动态给出列数、卡片宽高、圆角与底遮罩高 */
export function galleryGridMetrics(
  widthDp: number,
  requestedColumns: number,
  fontScale: number = 1
): GalleryGridMetrics {
  const safeWidth: number = Math.max(1, widthDp);
  const margin: number = galleryPageMarginDp(safeWidth);
  const endMargin: number = galleryEndMarginDp(safeWidth);
  const gap: number = galleryColumnGapDp(safeWidth);
  const columns: number = galleryEffectiveColumns(requestedColumns, safeWidth, fontScale);
  const inner: number = Math.max(1, safeWidth - margin - endMargin);
  const cardWidth: number = Math.max(48, (inner - gap * (columns - 1)) / columns);
  const thumbHeight: number = cardWidth * 9 / 16;
  const compact: boolean = safeWidth < 520;
  const cornerMin: number = compact ? 10 : 8;
  const cornerRaw: number = cardWidth * 16 / 368;
  const corner: number = Math.min(16, Math.max(cornerMin, cornerRaw));
  const scrimRaw: number = thumbHeight * 46 / 207;
  const scrim: number = Math.min(46, Math.max(24, scrimRaw));
  return new GalleryGridMetrics(
    columns,
    margin,
    endMargin,
    gap,
    compact ? 20 : 28,
    compact ? 18 : 26,
    24,
    cardWidth,
    thumbHeight,
    corner,
    scrim,
    compact
  );
}
