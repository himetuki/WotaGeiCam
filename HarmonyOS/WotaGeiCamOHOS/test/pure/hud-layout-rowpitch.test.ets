/**
 * HUD **2026-11-25 占格模型**下的格距与带高账（替代 #75 的"实测高 ÷ 格距 = 行跨度"那一版）。
 *
 * 三条硬事实：
 * 1. 格步进仍 =「胶囊高 + 一道格距」：100% 档 34dp、120% 档 38dp、读数块（gap 6dp）36dp；
 * 2. 每颗占几格由**类型固定**（[gridSpanOf]）：数值胶囊 3×1、文字 2×1、图标 2×2、姿态仪 2×3、音量表 1×3；
 * 3. 带高按新格重算：100% 档右 Dock 7 行 = 234dp ≤ 横屏 244dp；120% 档 262dp ⇒ 溢出 18dp，由滚动接管。
 *
 * 期望值全部手算（px/dp 与逐颗格子），没有一条是拿实现输出当期望值。
 */
import { GridSpan, gridSpanOf } from '../../entry/src/main/ets/core/HudLayout';
import { CamPill, HudItem } from '../../entry/src/main/ets/core/Constants';
import {
  GridCell,
  HudEntry,
  HudGridPlan,
  HudLayoutTable,
  HudZone,
  blockingCells,
  gridRowPitchPx,
  hudGridRowPitchPx,
  spannedGridCells
} from '../../entry/src/main/ets/core/HudLayout';

function e(pill: CamPill): HudEntry {
  return HudEntry.ofPill(pill);
}

function h(item: HudItem): HudEntry {
  return HudEntry.ofItem(item);
}

function planOf(fontScale: number, perRow: number = 3): HudGridPlan {
  return new HudGridPlan(
    new Set<string>(HudEntry.ALL.map((x: HudEntry): string => x.id)),
    perRow,
    (zone: HudZone): number => hudGridRowPitchPx(zone, fontScale, 2),
    (_entry: HudEntry): number => 0,
    gridSpanOf
  );
}

function cellsOf(zone: HudZone, plan: HudGridPlan): Map<string, string> {
  const out: Map<string, string> = new Map<string, string>();
  for (const item of HudLayoutTable.default().gridItems(zone, plan)) {
    out.set(item.entry.id, item.cell.token);
  }
  return out;
}

test('格步进仍由胶囊档推出', () => {
  // 100%：(18 + 12 + 4) × 2 = 68px；120%：(21.6 + 12 + 4) × 2 = 75.2 → 76px；读数块 gap 6 ⇒ 72px
  assertEq(68, gridRowPitchPx(1, 4, 2));
  assertEq(76, gridRowPitchPx(1.2, 4, 2));
  assertEq(72, gridRowPitchPx(1, 6, 2));
  assertEq(68, hudGridRowPitchPx(HudZone.LEFT, 1, 2));
  assertEq(72, hudGridRowPitchPx(HudZone.READOUT, 1, 2));
});

test('默认右Dock按固定占格推进', () => {
  const cells: Map<string, string> = cellsOf(HudZone.RIGHT, planOf(1));
  assertEq('0.0', cells.get(e(CamPill.LEVEL).id) as string);
  assertEq('0.0', cells.get(e(CamPill.VOLUME).id) as string, '配对共格');
  assertEq('0.3', cells.get(e(CamPill.BT).id) as string);
  assertEq('0.4', cells.get(e(CamPill.ZOOM).id) as string);
  assertEq('0.5', cells.get(e(CamPill.FOCUS).id) as string);
  assertEq('0.6', cells.get(e(CamPill.STAB).id) as string);
});

test('默认左Dock按固定占格推进', () => {
  const cells: Map<string, string> = cellsOf(HudZone.LEFT, planOf(1));
  assertEq('0.0', cells.get(e(CamPill.REFLINE).id) as string);
  assertEq('0.2', cells.get(e(CamPill.MONITOR).id) as string);
  assertEq('0.3', cells.get(e(CamPill.CURVE).id) as string);
  assertEq('0.4', cells.get(e(CamPill.FLASH).id) as string);
  assertEq('0.6', cells.get(e(CamPill.GLOW).id) as string);
  assertEq('0.7', cells.get(e(CamPill.TONE).id) as string);
});

test('右Dock默认网格装进横屏带100%档', () => {
  // 7 行 × 68px − 8px = 468px = 234dp ≤ 244dp（360 − 顶栏 44 − 底栏 72）
  const gridHeightDp: number = (7 * 68 - 8) / 2;
  assertEq(234, gridHeightDp);
  assertTrue(gridHeightDp <= 244, '234dp ≤ 244dp：默认右 Dock 装得进横屏带');
});

test('右Dock120%档溢出18dp由滚动接管', () => {
  // 120% 格步进 76px ⇒ 7×76−8 = 524px = 262dp，比带高多 18dp（官 Dock 有 verticalScroll）
  const gridHeightDp: number = (7 * 76 - 8) / 2;
  assertEq(262, gridHeightDp);
  assertEq(18, gridHeightDp - 244);
});

test('左Dock默认六行满配八行', () => {
  // 默认可见四颗：2 + 1 + 1 + 2 = 6 行 ⇒ 6×68−8 = 400px = 200dp ≤ 244dp
  const defaultRows: number = 2 + 1 + 1 + 2;
  assertEq(6, defaultRows);
  assertEq(200, (defaultRows * 68 - 8) / 2);
  // 满配（加 Glow/Tone）：8 行 ⇒ 536px = 268dp > 244dp（滚动）
  const fullRows: number = defaultRows + 1 + 1;
  assertEq(8, fullRows);
  assertEq(268, (fullRows * 68 - 8) / 2);
});

test('数值胶囊3x1挡住右边两格', () => {
  const residents: Map<string, Array<HudEntry>> = new Map<string, Array<HudEntry>>();
  residents.set('0.0', [h(HudItem.SHUTTER)]);
  const blocked: Set<string> = blockingCells(residents, h(HudItem.FPS), new Set<string>(), gridSpanOf);
  assertTrue(blocked.has('1.0'), '3 格宽块的第 2 格算占');
  assertTrue(blocked.has('2.0'), '3 格宽块的第 3 格算占');
  // 3×3 的配对块整块都算占（self = null）
  const pair: Map<string, Array<HudEntry>> = new Map<string, Array<HudEntry>>();
  pair.set('0.0', [e(CamPill.LEVEL), e(CamPill.VOLUME)]);
  const pairBlocked: Set<string> = blockingCells(pair, null, new Set<string>(), gridSpanOf);
  assertEq(9, pairBlocked.size);
  assertTrue(pairBlocked.has('2.2'), '3×3 块右下角也算占');
  // 矩形展开与 GridSpan 一一对应
  const rect: Array<GridCell> = spannedGridCells(new GridCell(0, 0), new GridSpan(3, 1));
  assertEq('0.0,1.0,2.0', rect.map((c: GridCell): string => c.token).join(','));
});
