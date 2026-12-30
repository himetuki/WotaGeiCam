/**
 * 整页 GCD 细网格批（v3 `;G`/`;K`/`;A` 持久化 + 细网格几何 + 顶部动作/底 Dock 旋转避让）。
 *
 * 覆盖九组：
 * 1) v3 G/K/A 编解码往返、默认串逐字节不变、钳制、rotateDockCcw90、moveEntryTo 清 pageCell；
 * 2) GCD 14dp/21dp 与全站控件 span 整除；
 * 3) origin + box 不越界与 fineNearestCellForTopLeftPx ±0.5 格容差；
 * 4) 右上固定设置禁区与顶部动作避让；
 * 5) 底 Dock 旋转 span 与默认/有效落位；
 * 6) defaultFinePageCellsOf 两两不重叠且全在 box 内、拖走一颗其余坐标不变；
 * 7) 冲突就近吸附（不推挤、自身排除）；
 * 8) 镜头与底 Dock 双向磁滞；
 * 9) 底 Dock 旋转钮分级避让（右侧居中/贴右切左/被挡切上/全区/绝不越边界）。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { CamPill, HudItem } from '../../entry/src/main/ets/core/Constants';
import {
  FINE_PAGE_GRID_COL_CAP, FINE_PAGE_GRID_ROW_CAP, GridBox, GridSpan, HUD_TOP_ACTIONS,
  HudEntry, HudGridPlan, HudLayoutTable, HudPageCell, HudTopAction, HudZone,
  gridSpanOf, normalizeDockRotationDeg
} from '../../entry/src/main/ets/core/HudLayout';
import {
  FINE_GRID_MAJOR_STEP_CELLS, HudRectPx, defaultDockFineCellOf, defaultFinePageCellsOf,
  defaultTopActionCellsOf, effectiveDockFineCell, effectiveFinePageCells, effectiveTopActionCells,
  fineBlockDropOf, fineDockSpanOf, fineNearestCellForTopLeftPx, finePageCellOffsetPx,
  finePageCellPx, finePageDropOf, finePageGridBoxOf, finePageGridColCap, finePageGridOriginPx,
  finePageGridRowCap, finePageReservedChromeCells, finePageSpanOf, finePageUnitDp, fineSettingsReservedCells,
  fineSpannedPageCells, fineTopActionSpan, fixedSettingsCellOf, gcdInt, hudControlSizeDp,
  isLensInDockMagnet, resolveDockRotateButtonOffsetPx
} from '../../entry/src/main/ets/core/HudPageGrid';

function e(pill: CamPill): HudEntry {
  return HudEntry.ofPill(pill);
}

function h(item: HudItem): HudEntry {
  return HudEntry.ofItem(item);
}

function allEntryIds(): Set<string> {
  const out: Set<string> = new Set<string>();
  for (const entry of HudEntry.ALL) {
    out.add(entry.id);
  }
  return out;
}

// ================================================================== 一、v3 G/K/A 编解码与默认串不变

test('细网格默认表编码不含GKA且hasFineLayout为false', () => {
  const def: HudLayoutTable = HudLayoutTable.default();
  const raw: string = def.encode();
  assertEq(-1, raw.indexOf(';G'));
  assertEq(-1, raw.indexOf(';K'));
  assertEq(-1, raw.indexOf(';A'));
  assertFalse(def.hasFineLayout());
  // 默认串与既有手写契约逐字节一致（防新增字段改写默认串）
  const want: string = 'v3;T,-1,-1,P11,P12;' +
    'L,-1,-1,P6:-,P7:-,P8:-,P9:-,P14:-,P15:-;' +
    'R,-1,-1,P0:-,P1:-,P2:-,P3:-,P4:-,P5:-;' +
    'D,-1,-1,H0:-,H1:-,H2:-,H3:-,H4:-,H5:-,H6:-;' +
    'B,-1,-1,P16,P13,P10';
  assertEq(want, raw);
});

test('细网格GKA编解码往返与哨兵移除', () => {
  const ref = e(CamPill.REFLINE);
  const t1: HudLayoutTable = HudLayoutTable.default()
    .withPageCell(ref, new HudPageCell(5, 3))
    .withDockPageCell(new HudPageCell(20, 18))
    .withDockRotationDeg(90)
    .withTopActionCell(HudTopAction.MARKER, new HudPageCell(10, 0));
  assertTrue(t1.hasFineLayout());
  const enc: string = t1.encode();
  const wantSuffix: string = `;G,${ref.id}:5.3;K,20.18,90;A,MARKER:10.0`;
  assertTrue(enc.endsWith(wantSuffix), `GKA 段格式不符：${enc}`);
  const round: HudLayoutTable = HudLayoutTable.decode(enc);
  assertEq(enc, round.encode(), 'GKA 编解码往返必须逐字节无损');
  const pc: HudPageCell | undefined = round.pageCellOf(ref);
  assertTrue(pc !== undefined && pc.token === '5.3', 'G 段页格读回');
  const dc: HudPageCell | undefined = round.dockPageCellOf();
  assertTrue(dc !== undefined && dc.token === '20.18', 'K 段 Dock 页格读回');
  assertEq(90, round.dockRotationDeg, 'K 段旋转角读回');
  const tc: HudPageCell | undefined = round.topActionCellOf(HudTopAction.MARKER);
  assertTrue(tc !== undefined && tc.token === '10.0', 'A 段顶部动作读回');
  assertTrue(round.topActionCellOf(HudTopAction.SKILL) === undefined, '未摆过的顶部动作返回 undefined');

  // 多动作按 HUD_TOP_ACTIONS 固化顺序（SKILL, STANCE, MARKER, SPLIT）
  const t2: HudLayoutTable = t1
    .withTopActionCell(HudTopAction.SPLIT, new HudPageCell(15, 1))
    .withTopActionCell(HudTopAction.SKILL, new HudPageCell(3, 0));
  const enc2: string = t2.encode();
  assertTrue(enc2.indexOf(';A,SKILL:3.0,MARKER:10.0,SPLIT:15.1') >= 0, `A 段顺序不符：${enc2}`);
  assertEq('SKILL,STANCE,MARKER,SPLIT',
    HUD_TOP_ACTIONS.map((a: HudTopAction): string => a as string).join(','));

  // 传 DEFAULT 即移除 / 回默认
  const cleared: HudLayoutTable = t1
    .withPageCell(ref, HudPageCell.DEFAULT)
    .withDockPageCell(HudPageCell.DEFAULT)
    .withTopActionCell(HudTopAction.MARKER, HudPageCell.DEFAULT);
  assertTrue(cleared.pageCellOf(ref) === undefined);
  assertTrue(cleared.dockPageCellOf() === undefined);
  assertTrue(cleared.topActionCellOf(HudTopAction.MARKER) === undefined);
  assertEq(-1, cleared.encode().indexOf(';G'));
  // 清掉 Dock 落位不等于复位旋转角：旋转仍为 90°，故 K 段剩 `;K,-,90`；再归零后整段消失
  assertTrue(cleared.encode().indexOf(';K,-,90') >= 0, `Dock 落位清除后应保留旋转角：${cleared.encode()}`);
  assertEq(-1, cleared.encode().indexOf(';A'));
  const clearedAll: HudLayoutTable = cleared.withDockRotationDeg(0);
  assertEq(-1, clearedAll.encode().indexOf(';K'));
  assertFalse(clearedAll.hasFineLayout());
});

test('细网格坐标钳制与旋转角规整及rotateDockCcw90', () => {
  const curve = e(CamPill.CURVE);
  const big: HudLayoutTable = HudLayoutTable.default()
    .withPageCell(curve, new HudPageCell(9999, 9999));
  const pc: HudPageCell | undefined = big.pageCellOf(curve);
  assertTrue(pc !== undefined);
  assertEq(FINE_PAGE_GRID_COL_CAP - 1, pc.col, '页格列钳到 COL_CAP-1');
  assertEq(FINE_PAGE_GRID_ROW_CAP - 1, pc.row, '页格行钳到 ROW_CAP-1');
  const halfNeg: HudPageCell | undefined = HudLayoutTable.default()
    .withPageCell(curve, new HudPageCell(-3, 7)).pageCellOf(curve);
  assertTrue(halfNeg !== undefined && halfNeg.col === 0 && halfNeg.row === 7, '半负页格钳列到 0');
  const bigDock: HudLayoutTable = HudLayoutTable.default()
    .withDockPageCell(new HudPageCell(9999, 9999));
  const dc: HudPageCell | undefined = bigDock.dockPageCellOf();
  assertTrue(dc !== undefined && dc.col === 239 && dc.row === 159, 'Dock 页格同样钳制');
  const bigAction: HudTopAction = HudTopAction.SPLIT;
  const ac: HudPageCell | undefined = HudLayoutTable.default()
    .withTopActionCell(bigAction, new HudPageCell(9999, 9999)).topActionCellOf(bigAction);
  assertTrue(ac !== undefined && ac.col === 239 && ac.row === 159, '顶部动作页格同样钳制');

  // rotateDockCcw90: 0→90→180→270→0
  let rot: HudLayoutTable = HudLayoutTable.default();
  const degs: Array<number> = [];
  for (let i = 0; i < 4; i++) {
    rot = rot.rotateDockCcw90();
    degs.push(rot.dockRotationDeg);
  }
  assertEq('90,180,270,0', degs.join(','));
  // 任意角规整到最近 90°
  assertEq(0, normalizeDockRotationDeg(44));
  assertEq(90, normalizeDockRotationDeg(45));
  assertEq(180, normalizeDockRotationDeg(135), '135 恰好半格进位到 180（安卓同口径 +45 整除）');
  assertEq(180, normalizeDockRotationDeg(136));
  assertEq(270, normalizeDockRotationDeg(-90));
  assertEq(0, normalizeDockRotationDeg(359));
  assertEq(90, normalizeDockRotationDeg(450));
  assertEq(270, HudLayoutTable.default().withDockRotationDeg(-90).dockRotationDeg);
});

test('moveEntryTo清理源条目pageCell但保留其他细网格状态', () => {
  const curve = e(CamPill.CURVE);
  const refline = e(CamPill.REFLINE);
  const base: HudLayoutTable = HudLayoutTable.default()
    .withPageCell(curve, new HudPageCell(4, 6))
    .withPageCell(refline, new HudPageCell(2, 8))
    .withDockPageCell(new HudPageCell(18, 19))
    .withDockRotationDeg(180)
    .withTopActionCell(HudTopAction.SKILL, new HudPageCell(30, 0));
  const plan: HudGridPlan = new HudGridPlan(allEntryIds(), 3,
    (_z: HudZone): number => 30, (_e: HudEntry): number => 0, gridSpanOf);
  const moved: HudLayoutTable = base.moveEntryTo(curve, HudZone.TOP, 0, plan);
  assertTrue(moved.pageCellOf(curve) === undefined, '移动条目必须清掉它的整页细网格页格');
  const kept: HudPageCell | undefined = moved.pageCellOf(refline);
  assertTrue(kept !== undefined && kept.token === '2.8', '其他条目的页格必须保留');
  assertEq('18.19', moved.dockPageCellOf()?.token, 'Dock 细网格保留');
  assertEq(180, moved.dockRotationDeg);
  assertEq('30.0', moved.topActionCellOf(HudTopAction.SKILL)?.token);
  const back: HudLayoutTable = HudLayoutTable.decode(moved.encode());
  assertEq(moved.encode(), back.encode(), '移动后编码往返无损');
});

test('坏GKA段容错不抛且丢弃坏坐标与未知键', () => {
  const raw: string = 'v3;T,-1,-1,P11,P12;' +
    'L,-1,-1,P6:-,P7:-,P8:-,P9:-,P14:-,P15:-;' +
    'R,-1,-1,P0:-,P1:-,P2:-,P3:-,P4:-,P5:-;' +
    'D,-1,-1,H0:-,H1:-,H2:-,H3:-,H4:-,H5:-,H6:-;' +
    'B,-1,-1,P16,P13,P10;' +
    'G,P99:1.1,P6:bad,P8:3.4;K,bad,91;A,BOGUS:1.1,SKILL:x.y,SPLIT:2.3';
  const t: HudLayoutTable = HudLayoutTable.decode(raw);
  assertTrue(t.pageCellOf(e(CamPill.REFLINE)) === undefined, '坏 G 坐标丢弃');
  assertEq('3.4', t.pageCellOf(e(CamPill.CURVE))?.token, '合法 G 段保留');
  assertTrue(t.dockPageCellOf() === undefined, '坏 K 坐标回默认');
  assertEq(90, t.dockRotationDeg, 'K 旋转角 91 规整到 90');
  assertEq('2.3', t.topActionCellOf(HudTopAction.SPLIT)?.token, '合法 A 段保留');
  assertTrue(t.topActionCellOf(HudTopAction.SKILL) === undefined, '坏 A 坐标与未知键丢弃');
});

// ================================================================== 二、GCD 14 / 21 与 span 整除

test('GCD单元14与21及全部控件span精确整除', () => {
  assertEq(14, gcdInt(42, 28));
  assertEq(1, gcdInt(0, 0));
  assertEq(28, gcdInt(0, 28));
  assertEq(14, gcdInt(-42, 70));
  assertEq(14, finePageUnitDp(false));
  assertEq(21, finePageUnitDp(true));
  assertEq(3, FINE_GRID_MAJOR_STEP_CELLS);
  assertEq(240, finePageGridColCap());
  assertEq(160, finePageGridRowCap());
  assertEq(28, finePageCellPx(false, 2));
  assertEq(42, finePageCellPx(true, 2));
  assertEq(1, finePageCellPx(false, 0), 'density<=0 退化至少 1px');

  // 手算档：手机 vs 平板
  const sizePhone: HudControlSizeDp = hudControlSizeDp(e(CamPill.SIZE), false);
  assertEq('168x28', `${sizePhone.widthDp}x${sizePhone.heightDp}`);
  const sizeTablet: HudControlSizeDp = hudControlSizeDp(e(CamPill.SIZE), true);
  assertEq('252x42', `${sizeTablet.widthDp}x${sizeTablet.heightDp}`);
  const volTablet: HudControlSizeDp = hudControlSizeDp(e(CamPill.VOLUME), true);
  assertEq('42x105', `${volTablet.widthDp}x${volTablet.heightDp}`);

  // 每一种条目、两档屏幕：宽高均为 UNIT 整数倍，且 span*unit == size
  for (const tall of [false, true]) {
    const unit: number = finePageUnitDp(tall);
    for (const entry of HudEntry.ALL) {
      const sz: HudControlSizeDp = hudControlSizeDp(entry, tall);
      assertEq(0, sz.widthDp % unit, `${entry.id} tall=${tall} 宽未整除 GCD`);
      assertEq(0, sz.heightDp % unit, `${entry.id} tall=${tall} 高未整除 GCD`);
      const span: GridSpan = finePageSpanOf(entry, tall);
      assertEq(sz.widthDp, span.cols * unit, `${entry.id} span.cols*unit != widthDp`);
      assertEq(sz.heightDp, span.rows * unit, `${entry.id} span.rows*unit != heightDp`);
    }
  }
  assertEq('12x2', `${finePageSpanOf(e(CamPill.SIZE)).cols}x${finePageSpanOf(e(CamPill.SIZE)).rows}`);
  assertEq('8x2', `${finePageSpanOf(e(CamPill.STORAGE)).cols}x${finePageSpanOf(e(CamPill.STORAGE)).rows}`);
  assertEq('4x2', `${finePageSpanOf(h(HudItem.SHUTTER)).cols}x${finePageSpanOf(h(HudItem.SHUTTER)).rows}`);
  assertEq('2x5', `${finePageSpanOf(e(CamPill.VOLUME)).cols}x${finePageSpanOf(e(CamPill.VOLUME)).rows}`);
  assertEq('4x4', `${finePageSpanOf(e(CamPill.LENS)).cols}x${finePageSpanOf(e(CamPill.LENS)).rows}`);
  assertEq('3x3', `${finePageSpanOf(e(CamPill.LEVEL)).cols}x${finePageSpanOf(e(CamPill.LEVEL)).rows}`);
  assertEq('3x3', `${finePageSpanOf(e(CamPill.BT)).cols}x${finePageSpanOf(e(CamPill.BT)).rows}`);
  const topSpan: GridSpan = fineTopActionSpan(false);
  assertEq('3x3', `${topSpan.cols}x${topSpan.rows}`);
});

// ================================================================== 三、origin + box 不越界与最近格容差

test('细网格origin对称相位与box严格不越界', () => {
  // 横屏 766×360 vp，inset=8，cell=14：usableW=750 => 53 列，remX=24 => ox=12；remY=10 => oy=5
  const oLand: HudPointCellLike = point(finePageGridOriginPx(766, 360, 8, 14));
  assertEq('12x5', `${oLand.x}x${oLand.y}`);
  const boxLand: GridBox = finePageGridBoxOf(766, 360, 14, oLand.x, oLand.y);
  assertEq('53x25', `${boxLand.cols}x${boxLand.rows}`);
  assertTrue(oLand.x >= 0 && oLand.x + boxLand.cols * 14 <= 766, '横轴原点+整格不超安全区右缘');
  assertTrue(oLand.y >= 0 && oLand.y + boxLand.rows * 14 <= 360, '纵轴原点+整格不超安全区下缘');
  assertTrue(766 - (oLand.x + boxLand.cols * 14) < 14, '余量不足一格');
  // 竖屏 360×800：usableW=344 => 24 列，remX=24 => ox=12；remY=2 => oy=1
  const oPort: HudPointCellLike = point(finePageGridOriginPx(360, 800, 8, 14));
  assertEq('12x1', `${oPort.x}x${oPort.y}`);
  const boxPort: GridBox = finePageGridBoxOf(360, 800, 14, oPort.x, oPort.y);
  assertEq('24x57', `${boxPort.cols}x${boxPort.rows}`);
  assertTrue(oPort.x + boxPort.cols * 14 <= 360 && oPort.y + boxPort.rows * 14 <= 800, '竖屏不越界');
  // 三参重载：safeW=0 => ox=floorMod(8,14)=8，oy 仍为 5
  const o3: HudPointCellLike = point(finePageGridOriginPx(360, 8, 14));
  assertEq('8x5', `${o3.x}x${o3.y}`);
  // 退化输入
  const zeroOrigin: HudPointCellLike = point(finePageGridOriginPx(766, 360, 8, 0));
  assertEq('0x0', `${zeroOrigin.x}x${zeroOrigin.y}`);
  const degBox: GridBox = finePageGridBoxOf(766, 360, 0, 12, 5);
  assertEq('1x1', `${degBox.cols}x${degBox.rows}`);
});

class HudPointCellLike {
  x: number;
  y: number;

  constructor(x: number, y: number) {
    this.x = x;
    this.y = y;
  }
}

function point(p: { x: number; y: number }): HudPointCellLike {
  return new HudPointCellLike(p.x, p.y);
}

test('最近细格容差正负半格与偏移计算', () => {
  // 基准 (12,5)，格长 14，目标格 (3,2) 左上角 = (12+42, 5+28) = (54,33)
  assertEq('3.2', fineNearestCellForTopLeftPx(54, 33, 12, 5, 14).token);
  // ±0.486 格（6.8px）仍吸附同格
  assertEq('3.2', fineNearestCellForTopLeftPx(54 - 6.8, 33 - 6.8, 12, 5, 14).token);
  assertEq('3.2', fineNearestCellForTopLeftPx(54 + 6.8, 33 + 6.8, 12, 5, 14).token);
  // ±0.514 格（7.2px）跳到相邻格
  assertEq('2.2', fineNearestCellForTopLeftPx(54 - 7.2, 33, 12, 5, 14).token);
  assertEq('4.2', fineNearestCellForTopLeftPx(54 + 7.2, 33, 12, 5, 14).token);
  assertEq('3.1', fineNearestCellForTopLeftPx(54, 33 - 7.2, 12, 5, 14).token);
  assertEq('3.3', fineNearestCellForTopLeftPx(54, 33 + 7.2, 12, 5, 14).token);
  // 负坐标钳到 0，退化格长回 (0,0)
  assertEq('0.0', fineNearestCellForTopLeftPx(0, 0, 12, 5, 14).token);
  assertEq('0.0', fineNearestCellForTopLeftPx(50, 50, 12, 5, 0).token);
  // 带原点的格偏移
  const off = finePageCellOffsetPx(new HudPageCell(3, 2), 14, { x: 12, y: 5 });
  assertEq(54, off.x);
  assertEq(33, off.y);
  const offDef = finePageCellOffsetPx(HudPageCell.DEFAULT, 14, { x: 12, y: 5 });
  assertEq(12, offDef.x);
  assertEq(5, offDef.y);
});

// ================================================================== 四、固定设置禁区与顶部动作避让

test('右上固定设置禁区与顶部动作默认/避让', () => {
  const box: GridBox = new GridBox(53, 25);
  const fixed: HudPageCell = fixedSettingsCellOf(box);
  assertEq('50.0', fixed.token);
  const reserved: Set<string> = fineSettingsReservedCells(box);
  assertEq(9, reserved.size, '3x3 固定设置禁区');
  assertTrue(reserved.has('50.0') && reserved.has('52.2'));
  assertFalse(reserved.has('49.0'));

  const defExp: Map<string, HudPageCell> = defaultTopActionCellsOf(box, true);
  assertEq('38.0', defExp.get(HudTopAction.SKILL)?.token, '实验开 4 钮：SKILL 最左');
  assertEq('41.0', defExp.get(HudTopAction.STANCE)?.token);
  assertEq('44.0', defExp.get(HudTopAction.MARKER)?.token);
  assertEq('47.0', defExp.get(HudTopAction.SPLIT)?.token, 'SPLIT 紧贴设置禁区左侧');
  const defNoExp: Map<string, HudPageCell> = defaultTopActionCellsOf(box, false);
  assertEq('41.0', defNoExp.get(HudTopAction.SKILL)?.token);
  assertEq('44.0', defNoExp.get(HudTopAction.STANCE)?.token);
  assertEq('47.0', defNoExp.get(HudTopAction.MARKER)?.token);
  assertFalse(defNoExp.has(HudTopAction.SPLIT), '实验关不含分屏');

  // 把 MARKER 塞进设置禁区：必须避让且不破坏其他两钮
  const layout: HudLayoutTable = HudLayoutTable.default()
    .withTopActionCell(HudTopAction.MARKER, new HudPageCell(50, 0));
  const eff: Map<string, HudPageCell> = effectiveTopActionCells(layout, box, true);
  assertEq('38.0', eff.get(HudTopAction.SKILL)?.token);
  assertEq('41.0', eff.get(HudTopAction.STANCE)?.token);
  assertEq('47.0', eff.get(HudTopAction.MARKER)?.token, '被禁区挡住后左移让位到最近空位');
  // SPLIT 默认 47,0 被避让后的 MARKER 占据，继续左移让到 44,0
  assertEq('44.0', eff.get(HudTopAction.SPLIT)?.token);
  // 所有动作块两两不重叠且完全避开设置禁区
  const seen: Set<string> = new Set<string>();
  const actionSpan: GridSpan = fineTopActionSpan(false);
  for (const action of HUD_TOP_ACTIONS) {
    const cell: HudPageCell | undefined = eff.get(action);
    if (cell === undefined) {
      continue;
    }
    for (const c of fineSpannedPageCells(cell, actionSpan)) {
      assertFalse(reserved.has(c.token), `${action} 压入设置禁区 ${c.token}`);
      assertFalse(seen.has(c.token), `动作块重叠 ${c.token}`);
      seen.add(c.token);
    }
  }
  // 实验关：无 SPLIT 且避让仍有效
  const effNoExp: Map<string, HudPageCell> = effectiveTopActionCells(layout, box, false);
  assertFalse(effNoExp.has(HudTopAction.SPLIT));
  assertEq('41.0', effNoExp.get(HudTopAction.SKILL)?.token);
  assertEq('44.0', effNoExp.get(HudTopAction.STANCE)?.token);
  assertEq('47.0', effNoExp.get(HudTopAction.MARKER)?.token);
});

// ================================================================== 五、底 Dock 旋转 span 与落位

test('底Dock旋转span与默认及有效落位', () => {
  assertEq('13x4', `${fineDockSpanOf(true, 0).cols}x${fineDockSpanOf(true, 0).rows}`);
  assertEq('9x4', `${fineDockSpanOf(false, 0).cols}x${fineDockSpanOf(false, 0).rows}`);
  assertEq('4x13', `${fineDockSpanOf(true, 90).cols}x${fineDockSpanOf(true, 90).rows}`);
  assertEq('4x9', `${fineDockSpanOf(false, 270).cols}x${fineDockSpanOf(false, 270).rows}`);
  assertEq('13x4', `${fineDockSpanOf(true, 180).cols}x${fineDockSpanOf(true, 180).rows}`);
  assertEq('4x13', `${fineDockSpanOf(true, -90).cols}x${fineDockSpanOf(true, -90).rows}`);

  const box: GridBox = new GridBox(53, 25);
  // 横 13x4：col=floor((53-13)/2)=20，row=25-4-1=20
  assertEq('20.20', defaultDockFineCellOf(box, true, 0, false).token);
  // 无镜头 9x4：col=floor((53-9)/2)=22，row=20
  assertEq('22.20', defaultDockFineCellOf(box, false, 0, false).token);
  // 旋转 90：4x13，col=floor((53-4)/2)=24，row=25-13-1=11
  assertEq('24.11', defaultDockFineCellOf(box, true, 90, false).token);
  assertEq('24.11', defaultDockFineCellOf(box, true, 270, false).token);
  // 行高 < 23 时不留底边余量
  assertEq('20.16', defaultDockFineCellOf(new GridBox(53, 20), true, 0, false).token);

  // 默认表有效落位 = 默认居中贴底
  assertEq('20.20', effectiveDockFineCell(HudLayoutTable.default(), box, true, false).token);
  // 自定义越界按当前旋转 span 钳进 box：90° span 4x13 => maxCol=49, maxRow=12
  const custom: HudLayoutTable = HudLayoutTable.default()
    .withDockPageCell(new HudPageCell(999, 999))
    .withDockRotationDeg(90);
  assertEq('49.12', effectiveDockFineCell(custom, box, true, false).token);
  // 自定义合法落位原样保留
  const atCustom: HudLayoutTable = HudLayoutTable.default().withDockPageCell(new HudPageCell(10, 5));
  assertEq('10.5', effectiveDockFineCell(atCustom, box, true, false).token);
});

// ================================================================== 六、默认细网格布局与解耦

test('默认细网格全站控件两两不重叠且在box内且拖一颗其余不动', () => {
  const box: GridBox = new GridBox(53, 25);
  const visible: Set<string> = allEntryIds();
  const defs: Map<string, HudPageCell> = defaultFinePageCellsOf(visible, box, false, true, false, 5);
  assertEq(23, defs.size, '24 颗减去默认归底栏的 LENS = 23 颗独立控件');
  assertFalse(defs.has(e(CamPill.LENS).id), 'LENS 默认留在底栏不进独立细网格');
  const reserved: Set<string> = finePageReservedChromeCells(box, false, 5);
  const used: Set<string> = new Set<string>();
  defs.forEach((cell: HudPageCell, id: string): void => {
    const entry: HudEntry | undefined = HudEntry.fromId(id);
    assertTrue(entry !== undefined, `未知条目 ${id}`);
    if (entry === undefined) {
      return;
    }
    const span: GridSpan = finePageSpanOf(entry, false);
    assertTrue(cell.col >= 0 && cell.row >= 0, `${id} 坐标负值`);
    assertTrue(cell.col + span.cols <= box.cols && cell.row + span.rows <= box.rows,
      `${id} 越出 box: ${cell.token} span ${span.cols}x${span.rows}`);
    for (const c of fineSpannedPageCells(cell, span)) {
      assertFalse(used.has(c.token), `${id} 与其他控件占格重叠 ${c.token}`);
      assertFalse(reserved.has(c.token), `${id} 压入保留禁区 ${c.token}`);
      used.add(c.token);
    }
  });

  // 拖走一颗（REFLINE 到 (20,12)）：其余 22 颗坐标 100% 不变
  const dragged: HudLayoutTable = HudLayoutTable.default()
    .withPageCell(e(CamPill.REFLINE), new HudPageCell(20, 12));
  const eff: Map<string, HudPageCell> = effectiveFinePageCells(dragged, defs, visible, box, false);
  assertEq(defs.size, eff.size, '有效细网格数量不变');
  assertEq('20.12', eff.get(e(CamPill.REFLINE).id)?.token, '被拖走那颗采用自定义坐标');
  defs.forEach((defCell: HudPageCell, id: string): void => {
    if (id === e(CamPill.REFLINE).id) {
      return;
    }
    assertEq(defCell.token, eff.get(id)?.token, `${id} 不得因拖走其他控件而位移`);
  });

  // 自定义拖入底栏 LENS：第二趟补入有效集
  const withLens: HudLayoutTable = dragged.withPageCell(e(CamPill.LENS), new HudPageCell(25, 10));
  const effLens: Map<string, HudPageCell> = effectiveFinePageCells(withLens, defs, visible, box, false);
  assertEq('25.10', effLens.get(e(CamPill.LENS).id)?.token, '自定义拖入的 LENS 必须进入有效细网格');
});

// ================================================================== 七、冲突就近吸附

test('细网格冲突就近吸附且绝不推挤已有控件', () => {
  const box: GridBox = new GridBox(53, 25);
  const span3: GridSpan = new GridSpan(3, 3);
  // 只占 (10,10) 一格，目标 3x3 块 (10,10) 冲突 => 最近空位为 (11,10)
  const occOne: Set<string> = new Set<string>();
  occOne.add('10.10');
  assertEq('11.10', fineBlockDropOf(new HudPageCell(10, 10), span3, occOne, box).token);
  // 目标 (0,0) 被占 => 最近空位为 (1,0)
  const occZero: Set<string> = new Set<string>();
  occZero.add('0.0');
  assertEq('1.0', fineBlockDropOf(new HudPageCell(0, 0), span3, occZero, box).token);
  // 整块钳制在 box 内：越界目标回落边界内
  const occEmpty: Set<string> = new Set<string>();
  assertEq('50.22', fineBlockDropOf(new HudPageCell(999, 999), span3, occEmpty, box).token);

  // finePageDropOf: 已有 BT (3x3) 整块在 (10,10)，ZOOM (3x3) 想落 (10,10) => 整块避让，最近距离 3 格：
  // 候选 (10,7)/(13,10)/(10,13)/(7,10) 同为 9；行优先扫描先命中 r=7 的 (10,7)，且不修改原表
  const pageCells: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  pageCells.set(e(CamPill.BT).id, new HudPageCell(10, 10));
  const dropped: HudPageCell = finePageDropOf(new HudPageCell(10, 10), pageCells, e(CamPill.ZOOM), box);
  assertEq('10.7', dropped.token);
  assertEq(1, pageCells.size, '落点裁决不得修改已有页格表');
  assertEq('10.10', pageCells.get(e(CamPill.BT).id)?.token, '已有控件位置不动');

  // 自身排除：self 自己在 (10,10) 时原地重落合法
  const selfCells: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  selfCells.set(e(CamPill.ZOOM).id, new HudPageCell(10, 10));
  assertEq('10.10', finePageDropOf(new HudPageCell(10, 10), selfCells, e(CamPill.ZOOM), box).token);

  // 保留禁区冲突同样就近让位
  const reserved: Set<string> = new Set<string>();
  reserved.add('10.10');
  assertEq('11.10',
    finePageDropOf(new HudPageCell(10, 10), new Map<string, HudPageCell>(), e(CamPill.ZOOM), box, reserved).token);

  // 宽幅条目 SIZE (12x2) 越界钳到 (41,23)
  assertEq('41.23',
    finePageDropOf(new HudPageCell(999, 999), new Map<string, HudPageCell>(), e(CamPill.SIZE), box).token);
});

// ================================================================== 八、镜头与 Dock 双向磁滞

test('镜头Dock双向磁滞吸附', () => {
  const dockL: number = 100;
  const dockT: number = 200;
  const dockR: number = 200;
  const dockB: number = 260;
  const detach: number = 20;
  const attach: number = 10;

  // 已在 Dock 内：外扩 detach=20 才脱离
  assertTrue(isLensInDockMagnet(80, 230, dockL, dockT, dockR, dockB, true, detach, attach));
  assertFalse(isLensInDockMagnet(79, 230, dockL, dockT, dockR, dockB, true, detach, attach));
  assertTrue(isLensInDockMagnet(150, 180, dockL, dockT, dockR, dockB, true, detach, attach));
  assertFalse(isLensInDockMagnet(150, 179, dockL, dockT, dockR, dockB, true, detach, attach));

  // 已在 Dock 外：进入外扩 attach=10 即吸附
  assertTrue(isLensInDockMagnet(91, 230, dockL, dockT, dockR, dockB, false, detach, attach));
  assertFalse(isLensInDockMagnet(89, 230, dockL, dockT, dockR, dockB, false, detach, attach));
  assertTrue(isLensInDockMagnet(150, 209, dockL, dockT, dockR, dockB, false, detach, attach));
  assertFalse(isLensInDockMagnet(150, 189, dockL, dockT, dockR, dockB, false, detach, attach));

  // 同一点 x=85（距左缘 15px）：在内仍吸（<20），在外不吸（>10）——双向滞回
  assertTrue(isLensInDockMagnet(85, 230, dockL, dockT, dockR, dockB, true, detach, attach));
  assertFalse(isLensInDockMagnet(85, 230, dockL, dockT, dockR, dockB, false, detach, attach));

  // 负 pad 钳成 0
  assertTrue(isLensInDockMagnet(dockL, 230, dockL, dockT, dockR, dockB, false, detach, -5));
  assertFalse(isLensInDockMagnet(dockL - 1, 230, dockL, dockT, dockR, dockB, false, detach, -5));
});

// ================================================================== 九、底 Dock 旋转按钮防裁切

function assertInsideEdge(pos: { x: number; y: number }, areaW: number, areaH: number,
  size: number, edgePad: number): void {
  assertTrue(pos.x >= edgePad && pos.y >= edgePad, `按钮触及左上边留白: (${pos.x},${pos.y})`);
  assertTrue(pos.x + size <= areaW - edgePad && pos.y + size <= areaH - edgePad,
    `按钮触及右下边留白: (${pos.x},${pos.y})`);
}

test('旋转钮防裁切_右侧居中与贴右切左', () => {
  const areaW: number = 200;
  const areaH: number = 100;
  const size: number = 30;
  const gap: number = 8;
  const edge: number = 6;

  // 场景 A：右侧空间充足 → 右侧居中紧贴（right=140+8=148，centerY=55-15=40）
  const dockA: HudRectPx = new HudRectPx(40, 30, 140, 80);
  const posA = resolveDockRotateButtonOffsetPx(dockA, [], areaW, areaH, size, gap, edge, 0, 10);
  assertEq('148x40', `${posA.x}x${posA.y}`);
  assertInsideEdge(posA, areaW, areaH, size, edge);

  // 场景 B：Dock 贴右（right=200），右侧越界 → 切到左侧居中（left=120-8-30=82，centerY=40）
  const dockB: HudRectPx = new HudRectPx(120, 30, 200, 80);
  const posB = resolveDockRotateButtonOffsetPx(dockB, [], areaW, areaH, size, gap, edge, 0, 10);
  assertEq('82x40', `${posB.x}x${posB.y}`);
  assertInsideEdge(posB, areaW, areaH, size, edge);
});

test('旋转钮防裁切_被挡切上与全区网格与去pad重试', () => {
  // 场景 C1：右侧被障碍堵死，但上方空间足够 → 切到上方居中
  const areaW: number = 200;
  const areaH: number = 140;
  const size: number = 30;
  const gap: number = 8;
  const edge: number = 6;
  const dockC: HudRectPx = new HudRectPx(40, 70, 140, 120);
  const blockerC: HudRectPx = new HudRectPx(145, 60, 180, 130);
  const posC = resolveDockRotateButtonOffsetPx(dockC, [blockerC], areaW, areaH, size, gap, edge, 0, 10);
  // topY=70-8-30=32，centerX=90-15=75
  assertEq('75x32', `${posC.x}x${posC.y}`);
  assertInsideEdge(posC, areaW, areaH, size, edge);

  // 场景 C2：上下左右四个紧贴侧位都不可行 → 进入全区网格就近寻找空位
  // 高度 100：dock (40,30,140,80)，上下各留 30/20 不足 30+6，左侧只剩 x=6 可行
  const areaH2: number = 100;
  const dockC2: HudRectPx = new HudRectPx(40, 30, 140, 80);
  const blockerC2: HudRectPx = new HudRectPx(145, 25, 180, 75);
  const posC2 = resolveDockRotateButtonOffsetPx(dockC2, [blockerC2], areaW, areaH2, size, gap, edge, 0, 10);
  assertEq('6x36', `${posC2.x}x${posC2.y}`);
  assertInsideEdge(posC2, areaW, areaH2, size, edge);

  // 场景 C3：obstaclePad=6 挡住右侧唯一中点，去掉 pad 后 Tier3 新尝试回右侧中点
  const dockC3: HudRectPx = new HudRectPx(40, 30, 140, 80);
  const nearObs: HudRectPx = new HudRectPx(180, 40, 190, 70); // 距按钮右边 2px，不被 pad 时不相交
  const posPad0 = resolveDockRotateButtonOffsetPx(dockC3, [nearObs], areaW, areaH2, size, gap, edge, 0, 10);
  assertEq('148x40', `${posPad0.x}x${posPad0.y}`, 'pad=0 时右侧中点可用');
  const posPad6 = resolveDockRotateButtonOffsetPx(dockC3, [nearObs], areaW, areaH2, size, gap, edge, 6, 10);
  assertTrue(posPad6.x !== 148 || posPad6.y !== 40, 'pad=6 时右侧中点被挡，应避让');
  assertInsideEdge(posPad6, areaW, areaH2, size, edge);
});

test('旋转钮防裁切_绝不越出安全区边界', () => {
  const areaW: number = 200;
  const areaH: number = 100;
  const size: number = 30;
  const edge: number = 6;
  const dock: HudRectPx = new HudRectPx(40, 30, 140, 80);
  // 全屏障碍物堵死所有空位 → Tier 4 保底也必须留在安全边界内
  const fullBlock: HudRectPx = new HudRectPx(0, 0, areaW, areaH);
  const posFull = resolveDockRotateButtonOffsetPx(dock, [fullBlock], areaW, areaH, size, 8, edge, 0, 10);
  assertInsideEdge(posFull, areaW, areaH, size, edge);
  // 极小安全区（宽高恰等按钮尺寸）→ 仅能落 (0,0)
  const posTiny = resolveDockRotateButtonOffsetPx(dock, [fullBlock], 30, 30, size, 8, edge, 0, 10);
  assertEq('0x0', `${posTiny.x}x${posTiny.y}`);
  // 退化安全区（<=0）→ (0,0) 不抛
  const posZero = resolveDockRotateButtonOffsetPx(dock, [], 0, 0, size, 8, edge, 0, 10);
  assertEq('0x0', `${posZero.x}x${posZero.y}`);
});

// ================================================================== 十、接线守卫

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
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

test('接线_编辑器接入整页细网格与旋转避让及镜头磁滞', () => {
  const ed: string = sourceText('entry/src/main/ets/pages/HudEditor.ets');
  const tokens: Array<string> = [
    'finePageGridOriginPx', 'effectiveFinePageCells', 'effectiveTopActionCells', 'effectiveDockFineCell',
    'resolveDockRotateButtonOffsetPx', 'isLensInDockMagnet', 'rotateDockCcw90', 'withTopActionCell',
    'withDockPageCell', '.withPageCell('
  ];
  for (const tok of tokens) {
    assertTrue(ed.indexOf(tok) >= 0, `HudEditor.ets 缺细网格接线：${tok}`);
  }
});

test('接线_录制页与底栏支持细网格落位与旋转', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const camTokens: Array<string> = [
    'hasFineLayout', 'effectiveFinePageCells', 'effectiveTopActionCells', 'effectiveDockFineCell',
    'fixedSettingsCellOf'
  ];
  for (const tok of camTokens) {
    assertTrue(cam.indexOf(tok) >= 0, `Camera.ets 缺细网格接线：${tok}`);
  }
  const zones: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const zoneTokens: Array<string> = ['rotationDeg', 'showLens', 'HudTopActionButton'];
  for (const tok of zoneTokens) {
    assertTrue(zones.indexOf(tok) >= 0, `HudZones.ets 缺细网格接线：${tok}`);
  }
});
