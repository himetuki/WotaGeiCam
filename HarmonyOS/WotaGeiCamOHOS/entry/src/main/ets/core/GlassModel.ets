/**
 * 光学液态玻璃材质模型（上游 ui/design/Glass.kt 直译，2026-12-21 全界面改造）。
 *
 * 四档 alpha/blur（三端共用语义）：
 * - thin    0.28 / 20vp：边缘读数底衬、工具胶囊
 * - regular 0.42 / 32vp：控件弹窗、半模态
 * - thick   0.58 / 40vp：Dock、长文弹窗
 * - ultra   0.72 / 48vp：设置页卡片、强对比文本
 *
 * 不支持模糊或叠层 >= 2 时回退 0.72 实底（不允许假透明）；纯逻辑，不 import 平台 Kit。
 */

export const GLASS_FALLBACK_SOLID_ALPHA: number = 0.72;
export const GLASS_HIGHLIGHT_ALPHA: number = 0.30;
export const GLASS_BORDER_ALPHA: number = 0.20;
export const GLASS_MAX_LAYERS: number = 2;

/** 玻璃档位定义 */
export class GlassTier {
  name: string;
  alpha: number;
  blur: number;
  fallbackAlpha: number;
  highlightAlpha: number;
  borderAlpha: number;

  constructor(
    name: string,
    alpha: number,
    blur: number,
    fallbackAlpha: number = GLASS_FALLBACK_SOLID_ALPHA,
    highlightAlpha: number = GLASS_HIGHLIGHT_ALPHA,
    borderAlpha: number = GLASS_BORDER_ALPHA
  ) {
    this.name = name;
    this.alpha = alpha;
    this.blur = blur;
    this.fallbackAlpha = fallbackAlpha;
    this.highlightAlpha = highlightAlpha;
    this.borderAlpha = borderAlpha;
  }
}

export class WotaGlass {
  static readonly FALLBACK_SOLID_ALPHA: number = GLASS_FALLBACK_SOLID_ALPHA;
  static readonly HIGHLIGHT_ALPHA: number = GLASS_HIGHLIGHT_ALPHA;
  static readonly BORDER_ALPHA: number = GLASS_BORDER_ALPHA;
  static readonly MAX_LAYERS: number = GLASS_MAX_LAYERS;

  static readonly THIN: GlassTier = new GlassTier('glassThin', 0.28, 20);
  static readonly REGULAR: GlassTier = new GlassTier('glassRegular', 0.42, 32);
  static readonly THICK: GlassTier = new GlassTier('glassThick', 0.58, 40);
  static readonly ULTRA: GlassTier = new GlassTier('glassUltra', 0.72, 48);

  /** 从薄到厚的四档 */
  static readonly ALL: Array<GlassTier> = [
    WotaGlass.THIN, WotaGlass.REGULAR, WotaGlass.THICK, WotaGlass.ULTRA];
}

/** 叠层守卫：容器 + 内部控件 = 2 层，再往里就不再叠加玻璃 */
export function wotaGlassShouldDegrade(layer: number): boolean {
  return layer >= WotaGlass.MAX_LAYERS;
}

/** 实际生效 alpha：支持模糊且未超叠层时用档位 alpha，否则回退档位 fallbackAlpha */
export function glassAlphaFor(tier: GlassTier, layer: number, supportsBlur: boolean): number {
  const degrade: boolean = wotaGlassShouldDegrade(layer);
  return supportsBlur && !degrade ? tier.alpha : tier.fallbackAlpha;
}

/** 45° 渐变描边三段 alpha（左上主入射 / 中段通透 / 右下回光） */
export class GlassEdgeAlphas {
  primaryRim: number;
  midFaint: number;
  bounceRim: number;

  constructor(primaryRim: number, midFaint: number, bounceRim: number) {
    this.primaryRim = primaryRim;
    this.midFaint = midFaint;
    this.bounceRim = bounceRim;
  }
}

export function clamp01(v: number): number {
  if (!Number.isFinite(v)) {
    return 0;
  }
  return Math.min(1, Math.max(0, v));
}

export function glassEdgeAlphas(borderAlpha: number): GlassEdgeAlphas {
  const b: number = clamp01(borderAlpha);
  const primaryRim: number = Math.min(0.56, b * 1.45);
  const midFaint: number = Math.max(0.06, b * 0.34);
  const bounceRim: number = Math.min(0.32, b * 0.85);
  return new GlassEdgeAlphas(primaryRim, midFaint, bounceRim);
}

/** 解析 #RRGGBB 或 #AARRGGBB 的后 6 位，返回 [r, g, b]（0..255） */
export function parseHexRgb(hex: string): Array<number> {
  const clean: string = hex.startsWith('#') ? hex.substring(1) : hex;
  const rgb: string = clean.length >= 6 ? clean.substring(clean.length - 6) : clean.padStart(6, '0');
  const r: number = parseInt(rgb.substring(0, 2), 16);
  const g: number = parseInt(rgb.substring(2, 4), 16);
  const b: number = parseInt(rgb.substring(4, 6), 16);
  return [
    Number.isFinite(r) ? r : 0,
    Number.isFinite(g) ? g : 0,
    Number.isFinite(b) ? b : 0
  ];
}

function byteHex(n: number): string {
  const v: number = Math.min(255, Math.max(0, Math.round(n)));
  return v.toString(16).padStart(2, '0').toUpperCase();
}

/** RGB 十六进制（#RRGGBB） */
export function rgbToHex(r: number, g: number, b: number): string {
  return `#${byteHex(r)}${byteHex(g)}${byteHex(b)}`;
}

/** 给 RGB 色加上 alpha（输出 ArkUI #AARRGGBB） */
export function colorWithAlphaHex(rgbHex: string, alpha: number): string {
  const rgb: Array<number> = parseHexRgb(rgbHex);
  const a: string = byteHex(clamp01(alpha) * 255);
  return `#${a}${byteHex(rgb[0])}${byteHex(rgb[1])}${byteHex(rgb[2])}`;
}

/** 顶部霜白入射光泽色（每通道 +0.055，上限 1.0），返回 #RRGGBB */
export function glassTopSheenHex(tintRgbHex: string): string {
  const rgb: Array<number> = parseHexRgb(tintRgbHex);
  const dr: number = Math.min(1, rgb[0] / 255 + 0.055) * 255;
  const dg: number = Math.min(1, rgb[1] / 255 + 0.055) * 255;
  const db: number = Math.min(1, rgb[2] / 255 + 0.055) * 255;
  return rgbToHex(dr, dg, db);
}

/** 顶部光泽 alpha：alpha * 0.96（钳 0..1） */
export function glassTopSheenAlpha(alpha: number): number {
  return Math.min(1, Math.max(0, alpha * 0.96));
}

/** 玻璃本体 alpha：钳 0..0.96 */
export function glassBodyAlpha(alpha: number): number {
  return Math.min(0.96, Math.max(0, alpha));
}
