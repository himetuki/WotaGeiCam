/**
 * 录制页 Dock 与星环几何（上游 ui/design/DockSpec.kt 直译，三端共用默认值）。
 * 纯常建/纯数据，不 import 平台 Kit。
 */

/** 星环几何（对应上游 RingSpec；单位 vp / 度 / ms） */
export class RingSpec {
  planetDiameter: number;
  ringDiameter: number;
  ringStroke: number;
  gapDegrees: number;
  maxLayers: number;
  burstDurationMs: number;
  orbitWidth: number;
  orbitHeight: number;
  haloDiameter: number;

  constructor(
    planetDiameter: number = 56,
    ringDiameter: number = 88,
    ringStroke: number = 3,
    gapDegrees: number = 24,
    maxLayers: number = 2,
    burstDurationMs: number = 420,
    orbitWidth: number = 112,
    orbitHeight: number = 30,
    haloDiameter: number = 90
  ) {
    this.planetDiameter = planetDiameter;
    this.ringDiameter = ringDiameter;
    this.ringStroke = ringStroke;
    this.gapDegrees = gapDegrees;
    this.maxLayers = maxLayers;
    this.burstDurationMs = burstDurationMs;
    this.orbitWidth = orbitWidth;
    this.orbitHeight = orbitHeight;
    this.haloDiameter = haloDiameter;
  }
}

/** Dock 几何（对应上游 DockMetrics） */
export class DockMetrics {
  width: number;
  height: number;
  corner: number;
  padding: number;
  sideSlotWidth: number;
  sideSlotHeight: number;
  sideSlotCorner: number;
  slotGap: number;
  bodyAlpha: number;
  borderAlpha: number;
  ring: RingSpec;

  constructor(
    width: number = 334,
    height: number = 88,
    corner: number = 45,
    padding: number = 22,
    sideSlotWidth: number = 64,
    sideSlotHeight: number = 48,
    sideSlotCorner: number = 24,
    slotGap: number = 37,
    bodyAlpha: number = 0.55,
    borderAlpha: number = 0.49,
    ring: RingSpec = new RingSpec()
  ) {
    this.width = width;
    this.height = height;
    this.corner = corner;
    this.padding = padding;
    this.sideSlotWidth = sideSlotWidth;
    this.sideSlotHeight = sideSlotHeight;
    this.sideSlotCorner = sideSlotCorner;
    this.slotGap = slotGap;
    this.bodyAlpha = bodyAlpha;
    this.borderAlpha = borderAlpha;
    this.ring = ring;
  }
}

export class WotaDock {
  static readonly METRICS: DockMetrics = new DockMetrics();
}

export class WotaStarRing {
  static readonly SPEC: RingSpec = new RingSpec();
}
