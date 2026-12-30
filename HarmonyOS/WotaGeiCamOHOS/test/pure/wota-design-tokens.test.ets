/**
 * 光学黑玻璃设计系统（v2.3）纯层测试：
 * - WotaTokens 色板 / 字阶 / 4vp 栅格 / 圆角阶梯 / 动效令牌 / 命中区 / 霜底板档；
 * - GlassModel 液态玻璃四档 / 叠层回退 / 边缘折射描边 / 色值桥函数；
 * - DockSpec / PopupMetrics / NoticeModel 数值真源；
 * - Responsive 统一响应式纯函数（对齐上游 GlassTokensTest.kt 与 ResponsiveLayoutTest.kt 全量断言）；
 * - 纯逻辑层零平台 Kit import 源码守卫。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  FROST_ALPHA_CLEAR, FROST_ALPHA_GUARDED, HudInkLevel, WotaColor, WotaEasing, WotaHit, WotaMotion,
  WotaShape, WotaSpace, WotaStroke, WotaType, frostScrimAlphaFor
} from '../../entry/src/main/ets/ui/WotaTokens';
import { DockMetrics, RingSpec, WotaDock, WotaStarRing } from '../../entry/src/main/ets/core/DockSpec';
import { PopupMetrics, Popups } from '../../entry/src/main/ets/core/PopupMetrics';
import {
  ResponsiveBreakpoints, clampPopupWidthDp, galleryAutoColumns, galleryEffectiveColumns,
  galleryGridMetrics, galleryMaxColumns, isNarrowPlayerWidth, nextGalleryColumnsWithin
} from '../../entry/src/main/ets/core/Responsive';
import {
  GLASS_BORDER_ALPHA, GLASS_FALLBACK_SOLID_ALPHA, GLASS_HIGHLIGHT_ALPHA, GLASS_MAX_LAYERS,
  GlassTier, WotaGlass, clamp01, colorWithAlphaHex, glassAlphaFor, glassBodyAlpha,
  glassEdgeAlphas, glassTopSheenAlpha, glassTopSheenHex, parseHexRgb, rgbToHex,
  wotaGlassShouldDegrade
} from '../../entry/src/main/ets/core/GlassModel';
import {
  NoticeSpec, NoticeTone, WotaNoticeData, noticeToneColor, trimVisibleNotices
} from '../../entry/src/main/ets/core/NoticeModel';

function assertNear(expected: number, actual: number, eps: number = 0.0001, msg: string = ''): void {
  assertTrue(Math.abs(expected - actual) <= eps, `${msg} expected≈${expected} actual=${actual}`);
}

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/WotaTokens.ets'))) {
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

// ------------------------------------------------------------------ WotaTokens

test('WotaColor_v2点3深色色板与旧字段映射逐字', () => {
  assertEq('#FF1F71FF', WotaColor.BRAND);
  assertEq('#FFE84026', WotaColor.WARNING);
  assertEq('#FFED6F21', WotaColor.ALERT);
  assertEq('#FF64BB5C', WotaColor.CONFIRM);
  assertEq('#FF000000', WotaColor.BG);
  assertEq('#FF1A1A1A', WotaColor.SURFACE);
  assertEq('#FF262626', WotaColor.LAYER);
  assertEq('#FF262626', WotaColor.SURFACE_HIGH);
  assertEq('#FF2E2E2E', WotaColor.SURFACE_HIGHER);
  assertEq('#FF3A3A3A', WotaColor.DIVIDER);
  assertEq('#FF3A3A3A', WotaColor.OUTLINE);
  assertEq('#FFFFFFFF', WotaColor.TEXT_PRIMARY);
  assertEq('#FFFFFFFF', WotaColor.TEXT_HI);
  assertEq('#A8FFFFFF', WotaColor.TEXT_SECONDARY);
  assertEq('#A8FFFFFF', WotaColor.TEXT_MID);
  assertEq('#66FFFFFF', WotaColor.TEXT_TERTIARY);
  assertEq('#66FFFFFF', WotaColor.TEXT_LO);
  assertEq('#FF1F71FF', WotaColor.ACCENT);
  assertEq('#FF1F71FF', WotaColor.ACCENT_ACTIVE);
  assertEq('#FF1F71FF', WotaColor.ACCENT_DIM);
  assertEq('#731F71FF', WotaColor.ACCENT_HINT);
  assertEq('#FF0A59F7', WotaColor.ACCENT_SURFACE);
  assertEq('#FFE84026', WotaColor.REC);
  assertEq('#FFED6F21', WotaColor.WARN);
  assertEq('#FFFFFFFF', WotaColor.ON_ACCENT);
  assertEq('#FFFFFFFF', WotaColor.SLIDER_FILL);
  assertEq('#FF333333', WotaColor.SLIDER_REST);
  assertEq('#FF4CD07D', WotaColor.PULL_OUT);
  assertEq('#FFE8A33D', WotaColor.FOCUS);
  assertEq('#CCFFFFFF', WotaColor.REF_LINE);
  assertEq('#FFE53935', WotaColor.REF_LINE_RED);
  assertEq('#B3000000', WotaColor.SCRIM);
  assertEq('#26FFFFFF', WotaColor.ACRYLIC_BORDER);
  assertEq('#BF14120F', WotaColor.HUD_SCRIM);
  assertEq('#FF14120F', WotaColor.OUTLINE_INK);
  assertEq('#0C182431', WotaColor.CHIP_BG);
});

test('WotaType字阶_WotaSpace四vp栅格与WotaShape圆角八档', () => {
  assertEq(11, WotaType.LABEL_FP);
  assertEq(14, WotaType.LABEL_LINE);
  assertEq('500', WotaType.LABEL_WEIGHT);
  assertEq(16, WotaType.VALUE_FP);
  assertEq(20, WotaType.VALUE_LINE);
  assertEq('700', WotaType.VALUE_WEIGHT);
  assertEq(13, WotaType.CHIP_FP);
  assertEq(18, WotaType.CHIP_LINE);
  assertEq('500', WotaType.CHIP_WEIGHT);
  assertEq(12, WotaType.CAPTION_FP);
  assertEq(16, WotaType.CAPTION_LINE);
  assertEq('400', WotaType.CAPTION_WEIGHT);
  assertEq(17, WotaType.TITLE_FP);
  assertEq(22, WotaType.TITLE_LINE);
  assertEq('600', WotaType.TITLE_WEIGHT);
  assertEq('monospace', WotaType.MONO_FAMILY);
  assertEq('500', WotaType.MONO_WEIGHT);

  assertEq('2,4,8,12,16,24,32,48', [
    WotaSpace.XXS, WotaSpace.XS, WotaSpace.S, WotaSpace.M,
    WotaSpace.L, WotaSpace.XL, WotaSpace.XXL, WotaSpace.XXXL
  ].join(','));

  assertEq('2,4,6,8,12,16,24,32', [
    WotaShape.LEVEL1, WotaShape.LEVEL2, WotaShape.LEVEL3, WotaShape.LEVEL4,
    WotaShape.LEVEL5, WotaShape.LEVEL6, WotaShape.LEVEL7, WotaShape.SHEET
  ].join(','));
  // 旧字段全部落回合法 token
  assertEq(WotaShape.LEVEL7, WotaShape.CARD);
  assertEq(WotaShape.SHEET, WotaShape.DIALOG);
  assertEq(WotaShape.LEVEL7, WotaShape.MENU);
  assertEq(WotaShape.LEVEL6, WotaShape.BUTTON);
  assertEq(WotaShape.LEVEL4, WotaShape.CHIP);
  assertEq(WotaShape.LEVEL4, WotaShape.ICON);
  assertEq(WotaShape.LEVEL2, WotaShape.CHECK);
  assertEq(WotaShape.LEVEL6, WotaShape.RADIUS_CARD);
  assertEq(WotaShape.LEVEL6, WotaShape.RADIUS_LARGE);
  assertEq(WotaShape.LEVEL4, WotaShape.RADIUS_SMALL);
  assertEq(WotaShape.LEVEL5, WotaShape.RADIUS_MEDIUM);
});

test('WotaMotion_WotaEasing_WotaHit_描边与霜底板档位', () => {
  assertEq(240, WotaMotion.PRESS_MS);
  assertEq(415, WotaMotion.COMMIT_MS);
  assertEq(750, WotaMotion.ENTER_MS);
  assertEq(240, WotaMotion.INTERACT_MS);
  assertEq(180, WotaMotion.EXIT_MS);

  assertEq(0.65, WotaEasing.X1);
  assertEq(0, WotaEasing.Y1);
  assertEq(0.35, WotaEasing.X2);
  assertEq(1, WotaEasing.Y2);

  assertEq(48, WotaHit.MIN);
  assertEq(38, WotaHit.ICON_BUTTON);
  assertEq(19, WotaHit.ICON_GLYPH);
  assertEq(50, WotaHit.RECORD_TOUCH);
  assertEq(46, WotaHit.RECORD_RING);
  assertEq(34, WotaHit.RECORD_DOT);
  assertEq(18, WotaHit.RECORD_STOP);

  assertEq(1, WotaStroke.HAIRLINE);
  assertEq(0.75, WotaStroke.GLASS);

  assertEq(0xB3 / 255, FROST_ALPHA_GUARDED);
  assertEq(0xA6 / 255, FROST_ALPHA_CLEAR);
  assertEq(FROST_ALPHA_CLEAR, frostScrimAlphaFor(HudInkLevel.PRIMARY));
  assertEq(FROST_ALPHA_GUARDED, frostScrimAlphaFor(HudInkLevel.SECONDARY));
  assertTrue(FROST_ALPHA_CLEAR < FROST_ALPHA_GUARDED, '主文本档透光更多（底板 alpha 更低）');
});

// ------------------------------------------------------------------ GlassModel

test('液态玻璃四档与叠层回退符合规范', () => {
  const all: Array<GlassTier> = WotaGlass.ALL;
  assertEq(4, all.length);
  assertEq('0.28,0.42,0.58,0.72', all.map((t: GlassTier): string => `${t.alpha}`).join(','));
  assertEq('20,32,40,48', all.map((t: GlassTier): string => `${t.blur}`).join(','));
  assertEq('glassThin,glassRegular,glassThick,glassUltra',
    all.map((t: GlassTier): string => t.name).join(','));
  assertEq(0.30, WotaGlass.HIGHLIGHT_ALPHA);
  assertEq(0.20, WotaGlass.BORDER_ALPHA);
  assertEq(0.72, WotaGlass.FALLBACK_SOLID_ALPHA);
  assertEq(2, WotaGlass.MAX_LAYERS);
  assertEq(0.30, GLASS_HIGHLIGHT_ALPHA);
  assertEq(0.20, GLASS_BORDER_ALPHA);
  assertEq(0.72, GLASS_FALLBACK_SOLID_ALPHA);
  assertEq(2, GLASS_MAX_LAYERS);
  for (const t of all) {
    assertEq(0.30, t.highlightAlpha);
    assertEq(0.20, t.borderAlpha);
    assertEq(0.72, t.fallbackAlpha);
  }

  assertFalse(wotaGlassShouldDegrade(0));
  assertFalse(wotaGlassShouldDegrade(1));
  assertTrue(wotaGlassShouldDegrade(2));
  assertTrue(wotaGlassShouldDegrade(3));

  assertEq(0.28, glassAlphaFor(WotaGlass.THIN, 0, true));
  assertEq(0.42, glassAlphaFor(WotaGlass.REGULAR, 0, true));
  assertEq(0.58, glassAlphaFor(WotaGlass.THICK, 1, true));
  assertEq(0.72, glassAlphaFor(WotaGlass.ULTRA, 1, true));
  // 不支持模糊 → 回退 0.72 实底
  assertEq(0.72, glassAlphaFor(WotaGlass.THIN, 0, false));
  assertEq(0.72, glassAlphaFor(WotaGlass.REGULAR, 1, false));
  // 叠层 >= 2 → 回退 0.72 实底
  assertEq(0.72, glassAlphaFor(WotaGlass.THIN, 2, true));
  assertEq(0.72, glassAlphaFor(WotaGlass.REGULAR, 2, true));
  assertEq(0.72, glassAlphaFor(WotaGlass.THICK, 3, false));
});

test('玻璃边缘折射描边与色值桥函数', () => {
  const e02 = glassEdgeAlphas(0.2);
  assertNear(0.29, e02.primaryRim, 1e-9, '0.2 描边主入射');
  assertNear(0.068, e02.midFaint, 1e-9, '0.2 描边中段');
  assertNear(0.17, e02.bounceRim, 1e-9, '0.2 描边回光');

  const e50 = glassEdgeAlphas(0.5);
  assertEq(0.56, e50.primaryRim);
  assertNear(0.17, e50.midFaint, 1e-9);
  assertEq(0.32, e50.bounceRim);

  const e01 = glassEdgeAlphas(0.01);
  assertEq(0.06, e01.midFaint);
  assertNear(0.0145, e01.primaryRim, 1e-9);
  assertNear(0.0085, e01.bounceRim, 1e-9);

  const e1 = glassEdgeAlphas(1);
  assertEq(0.56, e1.primaryRim);
  assertNear(0.34, e1.midFaint, 1e-9);
  assertEq(0.32, e1.bounceRim);

  const rgb1 = parseHexRgb('#1A1A1A');
  assertEq(26, rgb1[0]);
  assertEq(26, rgb1[1]);
  assertEq(26, rgb1[2]);
  const rgb2 = parseHexRgb('#FF1F71FF');
  assertEq(31, rgb2[0]);
  assertEq(113, rgb2[1]);
  assertEq(255, rgb2[2]);
  const rgb3 = parseHexRgb('FFFFFF');
  assertEq(255, rgb3[0]);
  assertEq(255, rgb3[1]);
  assertEq(255, rgb3[2]);

  assertEq('#1A1A1A', rgbToHex(26, 26, 26));
  assertEq('#FF0010', rgbToHex(300, -5, 15.6));
  assertEq('#4DFFFFFF', colorWithAlphaHex('#FFFFFF', 0.30));
  assertEq('#FFFF0000', colorWithAlphaHex('#FF0000', 1));
  assertEq('#00FF0000', colorWithAlphaHex('#FF0000', 0));
  assertEq('#FFFF0000', colorWithAlphaHex('#FF0000', 2));
  assertEq('#00FF0000', colorWithAlphaHex('#FF0000', -1));
  assertEq('#8F10151F', colorWithAlphaHex('#10151F', 0.56));

  assertEq('#282828', glassTopSheenHex('#1A1A1A'));
  assertEq('#0E0E0E', glassTopSheenHex('#000000'));
  assertEq('#FFFFFF', glassTopSheenHex('#FFFFFF'));

  assertNear(0.48, glassTopSheenAlpha(0.5), 1e-9);
  assertEq(0, glassTopSheenAlpha(0));
  assertEq(0.96, glassTopSheenAlpha(1));
  assertEq(1, glassTopSheenAlpha(2));
  assertEq(0, glassTopSheenAlpha(-1));

  assertEq(0.42, glassBodyAlpha(0.42));
  assertEq(0.96, glassBodyAlpha(1));
  assertEq(0.96, glassBodyAlpha(2));
  assertEq(0, glassBodyAlpha(-1));

  assertEq(0, clamp01(Number.NaN));
  assertEq(0, clamp01(-1));
  assertEq(1, clamp01(2));
  assertEq(0.5, clamp01(0.5));
});

// ------------------------------------------------------------------ DockSpec / PopupMetrics

test('Dock与星环几何采用画布334x88与行星56默认', () => {
  const d = WotaDock.METRICS;
  assertEq(334, d.width);
  assertEq(88, d.height);
  assertEq(45, d.corner);
  assertEq(22, d.padding);
  assertEq(64, d.sideSlotWidth);
  assertEq(48, d.sideSlotHeight);
  assertEq(24, d.sideSlotCorner);
  assertEq(37, d.slotGap);
  assertEq(0.55, d.bodyAlpha);
  assertEq(0.49, d.borderAlpha);
  // 三段账：22 + 64 + 37 + 88 + 37 + 64 + 22 = 334
  assertEq(334, d.padding * 2 + d.sideSlotWidth * 2 + d.slotGap * 2 + d.ring.ringDiameter);

  assertEq(56, d.ring.planetDiameter);
  assertEq(88, d.ring.ringDiameter);
  assertEq(3, d.ring.ringStroke);
  assertEq(24, d.ring.gapDegrees);
  assertEq(2, d.ring.maxLayers);
  assertEq(420, d.ring.burstDurationMs);
  assertEq(112, d.ring.orbitWidth);
  assertEq(30, d.ring.orbitHeight);
  assertEq(90, d.ring.haloDiameter);

  const spec = WotaStarRing.SPEC;
  assertEq(56, spec.planetDiameter);
  assertEq(88, spec.ringDiameter);
  assertEq(3, spec.ringStroke);
  assertEq(24, spec.gapDegrees);
  assertEq(2, spec.maxLayers);
  assertEq(420, spec.burstDurationMs);
  assertEq(112, spec.orbitWidth);
  assertEq(30, spec.orbitHeight);
  assertEq(90, spec.haloDiameter);

  const customRing = new RingSpec(52);
  assertEq(52, customRing.planetDiameter);
  assertEq(88, customRing.ringDiameter);
  const customDock = new DockMetrics(300);
  assertEq(300, customDock.width);
  assertEq(88, customDock.height);
  assertEq(56, customDock.ring.planetDiameter);
});

test('弹窗尺寸与内距默认值符合规范', () => {
  const rec = Popups.RECORDING;
  assertEq(340, rec.width);
  assertEq(380, Popups.PLAYER.width);
  assertEq(440, Popups.PAPER.width);
  assertEq(320, Popups.COMPACT.width);
  assertEq(40, Popups.COMPACT.rowHeight);
  assertEq(0.90, Popups.COMPACT.maxHeightFraction);

  assertEq(320, rec.minHeight);
  assertEq(0.90, rec.maxHeightFraction);
  assertEq(20, rec.padding);
  assertEq(24, rec.sectionGap);
  assertEq(48, rec.rowHeight);
  assertEq(40, rec.compactRowHeight);
  assertEq(32, rec.corner);
  assertEq(8, rec.anchorGap);
  assertTrue(rec.width >= 320 && rec.width <= 380);
  assertTrue(Popups.PLAYER.width >= 360 && Popups.PLAYER.width <= 420);
  assertTrue(Popups.PAPER.width >= 400 && Popups.PAPER.width <= 560);

  const m = new PopupMetrics(400, 300, 0.8, 16, 20, 44, 36, 24, 6);
  assertEq(400, m.width);
  assertEq(300, m.minHeight);
  assertEq(0.8, m.maxHeightFraction);
  assertEq(16, m.padding);
  assertEq(20, m.sectionGap);
  assertEq(44, m.rowHeight);
  assertEq(36, m.compactRowHeight);
  assertEq(24, m.corner);
  assertEq(6, m.anchorGap);
});

// ------------------------------------------------------------------ Responsive

test('响应式_弹窗宽钳制按窗口收敛且留6dp边缝', () => {
  assertEq(560, ResponsiveBreakpoints.PLAYER_NARROW_WIDTH_DP);
  assertEq(6, ResponsiveBreakpoints.POPUP_EDGE_MARGIN_DP);

  // 360dp 竖屏（720px / density 2）：380/400/420 都钳到 348；200 保持
  assertNear(348, clampPopupWidthDp(380, 720, 2), 0.01);
  assertNear(348, clampPopupWidthDp(400, 720, 2), 0.01);
  assertNear(348, clampPopupWidthDp(420, 720, 2), 0.01);
  assertNear(200, clampPopupWidthDp(200, 720, 2), 0.01);

  // 320dp 小屏（640px / density 2）：钳到 308
  assertNear(308, clampPopupWidthDp(360, 640, 2), 0.01);
  assertNear(308, clampPopupWidthDp(380, 640, 2), 0.01);

  // 800dp 横屏（1600px / density 2）：保持设计宽不误缩
  assertNear(380, clampPopupWidthDp(380, 1600, 2), 0.01);
  assertNear(400, clampPopupWidthDp(400, 1600, 2), 0.01);
  assertNear(420, clampPopupWidthDp(420, 1600, 2), 0.01);

  // 不同密度按 dp 换算一致：1080/3=360dp → 348；1440/2=720dp → 保持 400
  assertNear(348, clampPopupWidthDp(400, 1080, 3), 0.01);
  assertNear(400, clampPopupWidthDp(400, 1440, 2), 0.01);

  // 首帧未量到宽或异常密度 → 回退设计宽
  assertNear(400, clampPopupWidthDp(400, 0, 2), 0.01);
  assertNear(400, clampPopupWidthDp(400, 1, 2), 0.01);
  assertNear(400, clampPopupWidthDp(400, 720, 0), 0.01);
  assertEq(0, clampPopupWidthDp(0, 720, 2));

  // 极窄仍保留最小可用宽 120
  assertTrue(clampPopupWidthDp(400, 100, 2) >= 120);
});

test('响应式_相册网格列数与几何', () => {
  assertEq(2, galleryAutoColumns(360));
  assertEq(2, galleryAutoColumns(411));
  assertEq(2, galleryAutoColumns(479));
  assertEq(3, galleryAutoColumns(480));
  assertEq(3, galleryAutoColumns(600));
  assertEq(3, galleryAutoColumns(719));
  assertEq(4, galleryAutoColumns(720));
  assertEq(4, galleryAutoColumns(800));
  assertEq(4, galleryAutoColumns(1600));

  // 竖屏 360dp 即使偏好 4 列也收窄到 2 列且卡片清晰可读
  assertEq(2, galleryEffectiveColumns(4, 360));
  const m360 = galleryGridMetrics(360, 4);
  assertEq(2, m360.columns);
  assertNear(16, m360.pageMarginDp, 0.01);
  assertNear(12, m360.columnGapDp, 0.01);
  assertNear(158, m360.cardWidthDp, 0.01);
  assertNear(158 * 9 / 16, m360.thumbHeightDp, 0.01);
  assertNear(10, m360.cornerDp, 0.01);
  assertNear(24, m360.scrimHeightDp, 0.01);
  assertTrue(m360.cornerDp <= 10.5, '竖屏小卡圆角收窄');
  assertTrue(m360.scrimHeightDp <= 30, '竖屏底遮罩不占满缩略图');
  assertTrue(m360.compact);

  // 320dp 2 列、卡宽 138
  assertEq(2, galleryEffectiveColumns(5, 320));
  const m320 = galleryGridMetrics(320, 5);
  assertEq(2, m320.columns);
  assertNear(138, m320.cardWidthDp, 0.01);

  // 411dp 仍 2 列，卡片更宽
  const m411 = galleryGridMetrics(411, 4);
  assertEq(2, m411.columns);
  assertTrue(m411.cardWidthDp > 180);
  assertTrue(m411.compact);

  // 480 / 600 → 3 列；720 / 800 → 4 列
  assertEq(3, galleryEffectiveColumns(4, 480));
  assertEq(3, galleryEffectiveColumns(4, 600));
  assertEq(4, galleryEffectiveColumns(4, 720));
  assertEq(4, galleryEffectiveColumns(4, 800));

  // 1600dp 设计基准：4 列卡片 368x207、r16、遮罩 46（逐值对齐 Pixso 01）
  const m1600 = galleryGridMetrics(1600, 4);
  assertEq(4, m1600.columns);
  assertEq(32, m1600.pageMarginDp);
  assertEq(48, m1600.endMarginDp);
  assertEq(16, m1600.columnGapDp);
  assertNear(368, m1600.cardWidthDp, 0.01);
  assertNear(207, m1600.thumbHeightDp, 0.01);
  assertNear(16, m1600.cornerDp, 0.01);
  assertNear(46, m1600.scrimHeightDp, 0.01);
  assertFalse(m1600.compact);

  // 只能收窄不能放大；请求值钳在 1..5
  assertEq(2, galleryEffectiveColumns(4, 360));
  assertEq(2, galleryEffectiveColumns(2, 1600));
  assertEq(5, galleryEffectiveColumns(10, 1600));
  assertEq(1, galleryEffectiveColumns(0, 360));
});

test('响应式_列数chip循环与播放器窄屏分档', () => {
  assertEq(2, galleryMaxColumns(360));
  assertEq(1, galleryMaxColumns(0));
  assertEq(5, galleryMaxColumns(1600));
  assertTrue(galleryMaxColumns(360, 1.5) <= 2, '字体放大时最小卡宽增大，列数不强行增加');

  assertEq(2, nextGalleryColumnsWithin(2, 2));
  assertEq(3, nextGalleryColumnsWithin(2, 3));
  assertEq(2, nextGalleryColumnsWithin(3, 3));
  assertEq(4, nextGalleryColumnsWithin(3, 10));
  assertEq(5, nextGalleryColumnsWithin(4, 5));
  assertEq(2, nextGalleryColumnsWithin(5, 5));
  assertEq(2, nextGalleryColumnsWithin(2, 1));
  assertEq(2, nextGalleryColumnsWithin(7, 4));

  assertTrue(isNarrowPlayerWidth(360));
  assertTrue(isNarrowPlayerWidth(411));
  assertTrue(isNarrowPlayerWidth(559));
  assertFalse(isNarrowPlayerWidth(560));
  assertFalse(isNarrowPlayerWidth(800));
  assertFalse(isNarrowPlayerWidth(1600));
});

// ------------------------------------------------------------------ NoticeModel

test('提示条语义色与可见栈截取', () => {
  assertEq('#FF1F71FF', noticeToneColor(NoticeTone.INFO));
  assertEq('#FF64BB5C', noticeToneColor(NoticeTone.SUCCESS));
  assertEq('#FFED6F21', noticeToneColor(NoticeTone.WARN));
  assertEq('#FFE84026', noticeToneColor(NoticeTone.ERROR));
  assertEq('#FFA6A6A6', noticeToneColor(NoticeTone.NEUTRAL));

  assertEq(2600, NoticeSpec.DEFAULT_DURATION_MS);
  assertEq(2, NoticeSpec.MAX_VISIBLE);
  assertEq(8, NoticeSpec.STACK_GAP);
  assertEq(40, NoticeSpec.NOTICE_MIN_HEIGHT);
  assertEq(420, NoticeSpec.NOTICE_MAX_WIDTH);
  assertEq(44, NoticeSpec.BANNER_MIN_HEIGHT);
  assertEq(48, NoticeSpec.FULL_STATE_ICON_SIZE);

  const a = new WotaNoticeData(1, 'a', NoticeTone.INFO);
  const b = new WotaNoticeData(2, 'b', NoticeTone.WARN);
  const c = new WotaNoticeData(3, 'c', NoticeTone.ERROR);
  const d = new WotaNoticeData(9, 'x');
  assertEq(NoticeTone.NEUTRAL, d.tone);
  assertEq(2, d.maxLines);

  const trimmed = trimVisibleNotices([a, b, c], 2);
  assertEq(2, trimmed.length);
  assertEq(2, trimmed[0].key);
  assertEq(3, trimmed[1].key);
  // 默认上限 = MAX_VISIBLE
  const byDefault = trimVisibleNotices([a, b, c]);
  assertEq(2, byDefault.length);
  assertEq(3, byDefault[1].key);
  // 上限 0 / 负值 / 空数组 → 空
  assertEq(0, trimVisibleNotices([a, b, c], 0).length);
  assertEq(0, trimVisibleNotices([a, b, c], -3).length);
  assertEq(0, trimVisibleNotices([], 2).length);
  // 未超限原样返回
  const all = trimVisibleNotices([a, b], 10);
  assertEq(2, all.length);
  assertEq(1, all[0].key);
  assertEq(2, all[1].key);
});

// ------------------------------------------------------------------ 纯逻辑守卫

test('纯逻辑层零平台Kit依赖', () => {
  const pureFiles: Array<string> = [
    'entry/src/main/ets/ui/WotaTokens.ets',
    'entry/src/main/ets/core/DockSpec.ets',
    'entry/src/main/ets/core/PopupMetrics.ets',
    'entry/src/main/ets/core/Responsive.ets',
    'entry/src/main/ets/core/MotionSpec.ets',
    'entry/src/main/ets/core/GlassModel.ets',
    'entry/src/main/ets/core/NoticeModel.ets',
    'entry/src/main/ets/core/EmberSliderMath.ets'
  ];
  for (const rel of pureFiles) {
    const code: string = sourceText(rel);
    assertEq(-1, code.indexOf('@kit.'), `${rel} 不得 import 平台 Kit`);
    assertEq(-1, code.indexOf('@ohos.'), `${rel} 不得 import 平台 Kit`);
  }
});
