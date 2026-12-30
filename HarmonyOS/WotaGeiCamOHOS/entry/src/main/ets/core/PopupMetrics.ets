/**
 * 弹窗尺寸与内距（上游 ui/design/PopupMetrics.kt 直译，设计规范 §3 / 画布 04）。
 * 纯数据，不 import 平台 Kit。
 */
export class PopupMetrics {
  width: number;
  minHeight: number;
  maxHeightFraction: number;
  padding: number;
  sectionGap: number;
  rowHeight: number;
  compactRowHeight: number;
  corner: number;
  anchorGap: number;

  constructor(
    width: number,
    minHeight: number = 320,
    maxHeightFraction: number = 0.90,
    padding: number = 20,
    sectionGap: number = 24,
    rowHeight: number = 48,
    compactRowHeight: number = 40,
    corner: number = 32,
    anchorGap: number = 8
  ) {
    this.width = width;
    this.minHeight = minHeight;
    this.maxHeightFraction = maxHeightFraction;
    this.padding = padding;
    this.sectionGap = sectionGap;
    this.rowHeight = rowHeight;
    this.compactRowHeight = compactRowHeight;
    this.corner = corner;
    this.anchorGap = anchorGap;
  }
}

export class Popups {
  /** 录制页弹窗：尽量窄，少遮挡取景器 */
  static readonly RECORDING: PopupMetrics = new PopupMetrics(340);
  /** 播放页弹窗：避开画面中心 */
  static readonly PLAYER: PopupMetrics = new PopupMetrics(380);
  /** 相册 / 设置弹窗 */
  static readonly PAPER: PopupMetrics = new PopupMetrics(440);
  /** 极窄场景（单项读数、开关） */
  static readonly COMPACT: PopupMetrics = new PopupMetrics(
    320, 320, 0.90, 20, 24, 40, 40, 32, 8);
}
