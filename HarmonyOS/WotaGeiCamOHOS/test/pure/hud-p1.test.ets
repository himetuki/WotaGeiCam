/**
 * 录制页 P1 HUD token 测试（对齐上游 HudP1.kt / HudP1TokensTest）+ 派生守卫。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  HudDockSlotSpec, HudP1Colors, HudRailSpec, HudReadoutSpec, HudTopBar, HudTopButtonSpec,
  StarRingMotion, WotaToolCapsuleSpec, WotaToolCapsuleTheme, dockScaleFor, railSpecFor
} from '../../entry/src/main/ets/core/HudP1';
import { WotaDock, WotaStarRing } from '../../entry/src/main/ets/core/DockSpec';
import { WotaShape } from '../../entry/src/main/ets/ui/WotaTokens';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/core/HudP1.ets'))) {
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

test('HudRailSpec 三档与 unifiedFor 对称轨', () => {
  assertEq('#FF0A0A0A', HudP1Colors.railCircle);
  assertEq('#FFA6A6A6', HudP1Colors.textMid);
  const std: HudRailSpec = HudRailSpec.STANDARD;
  assertEq(40, std.button);
  assertEq(18, std.icon);
  assertEq(9, std.label);
  assertEq(3, std.dotGap);
  assertEq(8, std.itemGap);
  assertEq(24, std.edgeInset);
  assertEq(63, std.pitch);
  assertEq(12, std.labelLineHeight);
  assertEq(0.18, std.borderAlpha);
  assertEq(0.18, std.selectedFillAlpha);
  assertEq(0.55, std.selectedBorderAlpha);

  const compact: HudRailSpec = HudRailSpec.COMPACT;
  assertEq(36, compact.button);
  assertEq(16, compact.icon);
  assertEq(8, compact.label);
  assertEq(2, compact.dotGap);
  assertEq(2, compact.itemGap);
  assertEq(20, compact.edgeInset);
  assertEq(50, compact.pitch);
  assertEq(10, compact.labelLineHeight);

  const mini: HudRailSpec = HudRailSpec.MINI;
  assertEq(30, mini.button);
  assertEq(14, mini.icon);
  assertEq(7, mini.label);
  assertEq(1, mini.dotGap);
  assertEq(4, mini.itemGap);
  assertEq(16, mini.edgeInset);
  assertEq(43, mini.pitch);
  assertEq(9, mini.labelLineHeight);

  const unifiedTall: HudRailSpec = HudRailSpec.unifiedFor(true);
  assertEq(40, unifiedTall.button);
  assertEq(63, unifiedTall.pitch);
  const unifiedPhone: HudRailSpec = HudRailSpec.unifiedFor(false);
  assertEq(29, unifiedPhone.button);
  assertEq(1.5, unifiedPhone.dotGap);
  assertEq(9.5, unifiedPhone.labelLineHeight);
  assertEq(2, unifiedPhone.itemGap);
  assertEq(42, unifiedPhone.pitch);
  assertEq(42, unifiedPhone.button + unifiedPhone.dotGap + unifiedPhone.labelLineHeight + unifiedPhone.itemGap,
    '29+1.5+9.5+2 = 精确 42 步距');
});

test('dockScaleFor 与 railSpecFor', () => {
  assertEq(1, dockScaleFor(0, 0));
  const phone: number = dockScaleFor(800, 360);
  assertTrue(Math.abs(phone - 0.62) < 1e-4, '手机横屏 800×360 → 0.62，实际=' + phone);
  const design: number = dockScaleFor(1600, 900);
  assertEq(1, design);
  const tiny: number = dockScaleFor(200, 200);
  assertEq(0.58, tiny, '极小屏钳到 0.58');
  const portrait: number = dockScaleFor(360, 800);
  assertTrue(Math.abs(portrait - (360 * 0.76 / 334)) < 1e-4, '竖屏按 76% 宽度基准');

  assertEq(HudRailSpec.STANDARD, railSpecFor(500, 0));
  assertEq(HudRailSpec.STANDARD, railSpecFor(500, 6));
  assertEq(HudRailSpec.COMPACT, railSpecFor(400, 6));
  assertEq(HudRailSpec.MINI, railSpecFor(300, 6));
});

test('顶栏与读数与 Dock 槽规格', () => {
  assertEq(WotaShape.LEVEL5, HudTopButtonSpec.DEFAULT.corner);
  assertEq(12, HudTopButtonSpec.DEFAULT.corner);
  assertEq(10, HudTopButtonSpec.DEFAULT.canvasCorner);
  assertEq(32, HudTopButtonSpec.DEFAULT.size);
  assertEq(14, HudTopButtonSpec.DEFAULT.icon);
  assertEq(0.08, HudTopButtonSpec.DEFAULT.fillAlpha);
  assertEq(0.18, HudTopButtonSpec.DEFAULT.borderAlpha);
  assertEq(16, HudTopButtonSpec.DEFAULT.gap);
  assertEq(4, HudTopBar.BUTTON_COUNT);
  assertEq(4, HudTopBar.ORDER.length);
  assertEq('stanceHint', HudTopBar.ORDER[0]);
  assertEq('stanceLine', HudTopBar.ORDER[1]);
  assertEq('split', HudTopBar.ORDER[2]);
  assertEq('settings', HudTopBar.ORDER[3]);

  const rd: HudReadoutSpec = HudReadoutSpec.DEFAULT;
  assertEq(9, rd.label);
  assertEq(12, rd.labelLineHeight);
  assertEq(15, rd.value);
  assertEq(20, rd.valueLineHeight);
  assertEq(4, rd.labelToValueGap);
  assertEq(15, rd.rowGap);
  assertEq(51, rd.rowPitch);
  assertEq(139, rd.columnPitch);
  assertEq(3, rd.wideColumns);
  assertEq(2, rd.wideRows);
  assertEq(2, rd.narrowColumns);
  assertEq(6, rd.itemCount);
  const rdPhone: HudReadoutSpec = HudReadoutSpec.unifiedFor(false);
  assertEq(8.5, rdPhone.label);
  assertEq(10.5, rdPhone.labelLineHeight);
  assertEq(12.5, rdPhone.value);
  assertEq(15, rdPhone.valueLineHeight);
  assertEq(1.5, rdPhone.labelToValueGap);
  assertEq(7, rdPhone.rowGap);
  assertEq(28, rdPhone.rowPitch);
  assertEq(51, HudReadoutSpec.unifiedFor(true).rowPitch);

  assertEq(WotaDock.METRICS.sideSlotWidth, HudDockSlotSpec.WIDTH);
  assertEq(WotaDock.METRICS.sideSlotHeight, HudDockSlotSpec.HEIGHT);
  assertEq(WotaDock.METRICS.sideSlotCorner, HudDockSlotSpec.CORNER);
  assertEq(64, HudDockSlotSpec.WIDTH);
  assertEq(48, HudDockSlotSpec.HEIGHT);
  assertEq(24, HudDockSlotSpec.CORNER);
  assertEq(0.10, HudDockSlotSpec.FILL_ALPHA);
  assertEq(0.16, HudDockSlotSpec.BORDER_ALPHA);
  assertEq(30, HudDockSlotSpec.GALLERY_CARD_WIDTH);
  assertEq(16, HudDockSlotSpec.GALLERY_CARD_HEIGHT);
  assertEq(7, HudDockSlotSpec.GALLERY_TOP_HEIGHT);
});

test('StarRingMotion 常量与 P0 几何派生', () => {
  assertEq(12000, StarRingMotion.IDLE_PERIOD_MS);
  assertEq(4000, StarRingMotion.RECORDING_PERIOD_MS);
  assertEq(6.8, StarRingMotion.SATELLITE_DIAMETER);
  assertEq(24, StarRingMotion.TILT_DEG);
  assertEq(0.02, StarRingMotion.BREATH_SCALE);
  assertEq(4000, StarRingMotion.BREATH_PERIOD_MS);
  assertEq(420, StarRingMotion.BURST_MS);
  assertEq(160, StarRingMotion.STOP_SETTLE_MS);
  assertEq(0.22, StarRingMotion.INNER_ORBIT_ALPHA);
  assertEq(0.22, StarRingMotion.RING_TRACK_ALPHA);
  assertEq(2, StarRingMotion.ORBIT_STROKE);
  assertEq(1, StarRingMotion.INNER_ORBIT_STROKE);
  assertEq(88, StarRingMotion.INNER_ORBIT_WIDTH);
  assertEq(20, StarRingMotion.INNER_ORBIT_HEIGHT);
  assertEq(14, StarRingMotion.HIGHLIGHT_DIAMETER);
  assertEq(120, StarRingMotion.CANVAS_SIZE);

  assertEq(WotaStarRing.SPEC.planetDiameter, StarRingMotion.PLANET_DIAMETER);
  assertEq(WotaStarRing.SPEC.ringDiameter, StarRingMotion.RING_DIAMETER);
  assertEq(WotaStarRing.SPEC.ringStroke, StarRingMotion.RING_STROKE);
  assertEq(WotaStarRing.SPEC.gapDegrees, StarRingMotion.GAP_DEGREES);
  assertEq(WotaStarRing.SPEC.orbitWidth, StarRingMotion.ORBIT_WIDTH);
  assertEq(WotaStarRing.SPEC.orbitHeight, StarRingMotion.ORBIT_HEIGHT);
  assertEq(WotaStarRing.SPEC.haloDiameter, StarRingMotion.HALO_DIAMETER);
  assertEq(WotaStarRing.SPEC.burstDurationMs, StarRingMotion.BURST_DURATION_MS);
  assertEq(WotaStarRing.SPEC.maxLayers, StarRingMotion.MAX_LAYERS);
  assertEq(56, StarRingMotion.PLANET_DIAMETER);
  assertEq(88, StarRingMotion.RING_DIAMETER);
  assertEq(3, StarRingMotion.RING_STROKE);
  assertEq(24, StarRingMotion.GAP_DEGREES);
  assertEq(112, StarRingMotion.ORBIT_WIDTH);
  assertEq(30, StarRingMotion.ORBIT_HEIGHT);
  assertEq(90, StarRingMotion.HALO_DIAMETER);
  assertEq(420, StarRingMotion.BURST_DURATION_MS);
  assertEq(2, StarRingMotion.MAX_LAYERS);
});

test('WotaToolCapsuleSpec 三主题规格', () => {
  assertEq(96, WotaToolCapsuleSpec.WIDTH);
  assertEq(40, WotaToolCapsuleSpec.HEIGHT);
  assertEq(20, WotaToolCapsuleSpec.CORNER);
  assertEq(11, WotaToolCapsuleSpec.TEXT_SIZE);
  assertEq(15, WotaToolCapsuleSpec.TEXT_LINE_HEIGHT);
  assertEq(0.07, WotaToolCapsuleSpec.REST_FILL_ALPHA);
  assertEq(0.12, WotaToolCapsuleSpec.REST_BORDER_ALPHA);
  assertEq(0.18, WotaToolCapsuleSpec.SELECTED_FILL_ALPHA);
  assertEq(0.55, WotaToolCapsuleSpec.SELECTED_BORDER_ALPHA);
  assertEq(4, WotaToolCapsuleSpec.BASE_BLUR_DP);
  assertEq(0.8, WotaToolCapsuleSpec.QUALITY_LIGHT_INTENSITY);
  assertEq(0.8, WotaToolCapsuleSpec.QUALITY_REFRACTION);
  assertEq(20, WotaToolCapsuleSpec.QUALITY_DEPTH);
  assertEq(0.2, WotaToolCapsuleSpec.QUALITY_SPLAY);
  assertEq(-45, WotaToolCapsuleSpec.QUALITY_LIGHT_ANGLE_DEG);
  assertEq(WotaToolCapsuleTheme.QUALITY, WotaToolCapsuleSpec.DEFAULT_THEME);
  assertEq('NONE', WotaToolCapsuleTheme.NONE);
  assertEq('BASE', WotaToolCapsuleTheme.BASE);
});

test('HudP1 纯层零平台依赖与组件守卫', () => {
  const p1: string = sourceText('entry/src/main/ets/core/HudP1.ets');
  assertTrue(p1.indexOf('@kit.') < 0 && p1.indexOf('@ohos.') < 0, 'HudP1 纯逻辑不得依赖平台 Kit');
  const widgets: string = sourceText('entry/src/main/ets/ui/HudP1Widgets.ets');
  assertTrue(widgets.indexOf('.roundRect(') < 0, '不得使用 API 20 不支持的 Canvas 2D roundRect');
  assertTrue(widgets.indexOf('clearInterval(') >= 0, '星环定时器必须在 aboutToDisappear 停止');
  assertTrue(widgets.indexOf('export struct WotaStarRingButton') >= 0, '星环录制键组件导出');
  assertTrue(widgets.indexOf('export struct WotaTopIconButton') >= 0, '顶栏图标按钮组件导出');
  assertTrue(widgets.indexOf('export struct WotaRoundToolButton') >= 0, '轨道圆钮组件导出');
  assertTrue(widgets.indexOf('export struct HudReadoutText') >= 0, '裸文字读数组件导出');
  assertTrue(widgets.indexOf('export struct WotaToolCapsule') >= 0, '工具胶囊组件导出');
  assertTrue(widgets.indexOf('export struct StanceLiteGuideDialog') >= 0, 'AI 站位 lite 说明弹窗导出');
});
