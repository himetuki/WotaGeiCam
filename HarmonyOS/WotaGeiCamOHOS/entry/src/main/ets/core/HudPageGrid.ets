/**
 * **整页网格**的坐标数学（纯函数层，全部能在 `test/pure` 里真跑）。
 *
 * 直译自上游 `ui/HudPageGrid.kt`（docs/plan/17 §六 P1 落地 + 后续细网格 GCD 模型）。
 *
 * ## 页格与 Dock 内格**同源同尺**（拍板①甲案）
 * 页格边长 = 竖 Dock 那一档纵向格距：`hudChipHeightDp(fontScale) + 4dp（WotaSpace.xs）`，再乘 density
 * 向上取整（100% 档 34dp、120% 档 38dp，随系统字号一起涨）。页格与 Dock 内格大小相同但**坐标空间不同**
 * （页格原点 = 安全区左上角，Dock 内格原点 = 那枚底板），所以这一层用独立的 [HudPageCell] 而不是复用
 * [GridCell]——两个坐标空间混型正是「渲染格 ≠ 存储格」那一族自相矛盾表的入口。
 * 2026-11 起 [HudPageCell] 与 [HudTopAction] 定义在 `core/HudLayout`（位置表 schema 需要同时消费），
 * 本文件继续 re-export 保持既有 import 路径兼容。
 *
 * ## 细网格（GCD）模型
 * 单颗 HUD 控件标准尺寸（dp）全部为 GCD 单元格整数倍：
 * - 手机横屏：GCD = 14dp（圆钮 42×42 / 音量表 28×70 / 读数 56×28 / 镜头 56×56 /
 *   容量 112×28 / 画幅 168×28）
 * - 平板大屏：GCD = 21dp（全部 ×1.5）
 * 整页细网格 origin 按安全区对称均分余量、纵向居中取相位；落点由 [fineBlockDropOf] 整块吸附，
 * 绝不推挤已有控件。底 Dock 支持 0/90/180/270 旋转与整块落位，旋转钮采用分层避让策略。
 *
 * ## 与 HudLayout 的分工
 * [HudLayoutTable] 管五枚容器内的格与整页细网格存储字段；本文件管**整页**几何与细网格坐标数学。
 * 行跨度、占用判据这些已有件一律复用（[blockingCells] / [clampCellToBox]），不在本文件造第二份算式。
 *
 * ## 零平台 import
 * 只引 `core/HudLayout`、`core/HudMetrics`、`core/Constants`（都是纯逻辑）。
 */
import { CamPill, HudItem } from './Constants';
import {
  FINE_PAGE_GRID_COL_CAP, FINE_PAGE_GRID_ROW_CAP, GridBox, GridCell, GridSpan, HUD_TOP_ACTIONS,
  HudEntry, HudEntryKind, HudLayoutTable, HudPageCell, HudPointPx, HudTopAction, HudZone,
  blockingCells, clampCellToBox, gridRowHardCap, gridSpanOf, hudGridGapDp,
  hudTopActionKey, normalizeDockRotationDeg
} from './HudLayout';
import { hudChipHeightDp } from './HudMetrics';

export { FINE_PAGE_GRID_COL_CAP, FINE_PAGE_GRID_ROW_CAP, HudPageCell, HudPointPx, HudTopAction };

/** 页格坐标 → Dock 内格坐标的桥（同一对整数、两个坐标空间；**只在复用既有算式时用**） */
export function pageCellToGridCell(cell: HudPageCell): GridCell {
  return new GridCell(cell.col, cell.row);
}

/** Dock 内格坐标 → 页格坐标的桥（[pageCellToGridCell] 的逆） */
export function gridCellToPageCell(cell: GridCell): HudPageCell {
  return new HudPageCell(cell.col, cell.row);
}

/**
 * **页格边长**（px）= 与两枚竖 Dock 同源同尺的那一档格距。
 *
 * 直接复用 [hudChipHeightDp]（胶囊高）+ [hudGridGapDp] 的 Dock 档（4dp，**不是**读数块的 6dp
 * ——页格跟着 Dock 走）：
 * - 100% 档：(18 + 12 + 4) × 2 = **68px = 34dp**
 * - 120% 档：(21.6 + 12 + 4) × 2 = 75.2 → **76px = 38dp**
 * - 系统字号低于 100% 被 [hudChipHeightDp] 夹回 1f ⇒ 仍是 68px
 */
export function pageCellPx(fontScale: number, density: number): number {
  const pitch: number = Math.ceil((hudChipHeightDp(fontScale) + hudGridGapDp(HudZone.LEFT)) * density);
  return pitch > 1 ? pitch : 1;
}

/**
 * 安全区 → 页格盒（**列数 / 行数**，floor）。
 *
 * 末格不足一格的部分**弃掉，不补一个窄格**。
 * `cellPx <= 0`（格长没算出来）时给 1×1。
 */
export function pageGridBoxOf(safeWPx: number, safeHPx: number, cellPx: number): GridBox {
  if (cellPx <= 0) {
    return new GridBox(1, 1);
  }
  const cols: number = Math.floor(safeWPx / cellPx);
  const rows: number = Math.floor(safeHPx / cellPx);
  return new GridBox(cols > 1 ? cols : 1, rows > 1 ? rows : 1);
}

/**
 * 指针 → 它**压住的那一个页格**（[pageCellOffsetPx] 的逆）。
 * 取"压住"（floor）而不是"中心最近"（round）；负的局部坐标钳到 0；上界不钳。
 */
export function pageCellAtPointer(
  pointerX: number, pointerY: number, originX: number, originY: number, cellPx: number
): HudPageCell {
  if (cellPx <= 0) {
    return new HudPageCell(0, 0);
  }
  const col: number = Math.floor((pointerX - originX) / cellPx);
  const row: number = Math.floor((pointerY - originY) / cellPx);
  return new HudPageCell(col > 0 ? col : 0, row > 0 ? row : 0);
}

/** 一个页格的左上角相对**页格原点**（px，[pageCellAtPointer] 的正算式） */
export function pageCellOffsetPx(cell: HudPageCell, cellPx: number): HudPointPx {
  const col: number = cell.col > 0 ? cell.col : 0;
  const row: number = cell.row > 0 ? cell.row : 0;
  return new HudPointPx(col * cellPx, row * cellPx);
}

/**
 * 页格占用判据：**哪些档被占**（挡不挡 [self] 的路），判据整块不相交。
 *
 * 就是 `blockingCells` 的页格版：行人复用 [blockingCells]，只在两侧过
 * [pageCellToGridCell] / [gridCellToPageCell] 这一座桥。
 * 返回值是被占档的 token 集（页格 token 与 Dock 格 token 同语法，桥两侧逐字相同）。
 */
export function pageCellsBlocked(
  residents: Map<string, Array<HudEntry>>,
  self: HudEntry | null,
  mates: Set<string>,
  _cellHeightPx: (entry: HudEntry) => number,
  _rowPitchPx: number
): Set<string> {
  // 2026-11-25 占格模型：占格由类型固定（gridSpanOf），实测高/格距不再参与判据
  return blockingCells(residents, self, mates, gridSpanOf);
}

/**
 * 页格**列**的存储层上限（`G` 段钳制用）。
 * 取"条目数 × 2"而不是手写一个魔法数。
 */
export function pageGridColCap(): number {
  return gridRowHardCap() * 2;
}

/** 页格**行**的存储层上限：沿用 [gridRowHardCap] 的量级（= 条目总数）。 */
export function pageGridRowCap(): number {
  return gridRowHardCap();
}

// ------------------------------------------------------------------ 基于默认控件尺寸 GCD 的细网格模型

/** 单颗 HUD 控件在自由网格中的标准组合宽高（dp），全部为 GCD 单元格的精确整数倍。 */
export class HudControlSizeDp {
  readonly widthDp: number;
  readonly heightDp: number;

  constructor(widthDp: number, heightDp: number) {
    this.widthDp = widthDp;
    this.heightDp = heightDp;
  }

  equals(other: HudControlSizeDp): boolean {
    return this.widthDp === other.widthDp && this.heightDp === other.heightDp;
  }
}

/** 欧几里得最大公因数（非负整数；任一为 0 返回另一方，全 0 返回 1）。 */
export function gcdInt(a: number, b: number): number {
  let x: number = Math.abs(Math.trunc(a));
  let y: number = Math.abs(Math.trunc(b));
  if (x === 0 && y === 0) {
    return 1;
  }
  while (y !== 0) {
    const t: number = x % y;
    x = y;
    y = t;
  }
  return x > 1 ? x : 1;
}

/** 计算一组控件所有宽与高的最大公因数（dp）：细网格单元格尺寸的数学真源。 */
export function gcdOfControlDimensionsDp(sizes: Array<HudControlSizeDp>): number {
  let g: number = 0;
  for (const s of sizes) {
    if (s.widthDp > 0) {
      g = gcdInt(g, s.widthDp);
    }
    if (s.heightDp > 0) {
      g = gcdInt(g, s.heightDp);
    }
  }
  return g > 1 ? g : 1;
}

/**
 * 全站所有 HUD 控件的标准组合尺寸（dp）：
 * - 手机横屏（tallScreen = false）：圆钮/俯仰仪 42×42、音量表 28×70、读数项 56×28、
 *   镜头槽 56×56、顶栏容量 112×28、顶栏画幅 168×28 → GCD = 14dp；
 * - 平板大屏（tallScreen = true，1.5× 等比）：63×63 / 42×105 / 84×42 / 84×84 / 168×42 / 252×42 → GCD = 21dp。
 */
export function hudControlSizeDp(entry: HudEntry, tallScreen: boolean = false): HudControlSizeDp {
  const scale2: number = tallScreen ? 3 : 2; // 平板 = 手机 × 3/2（保持全整数运算）
  const sc = (phoneDp: number): number => Math.trunc(phoneDp * scale2 / 2);
  if (entry.kind === HudEntryKind.READOUT) {
    return new HudControlSizeDp(sc(56), sc(28));
  }
  const pill: CamPill | undefined = entry.pill;
  if (pill === CamPill.SIZE) {
    return new HudControlSizeDp(sc(168), sc(28));
  }
  if (pill === CamPill.STORAGE) {
    return new HudControlSizeDp(sc(112), sc(28));
  }
  if (pill === CamPill.VOLUME) {
    return new HudControlSizeDp(sc(28), sc(70));
  }
  if (pill === CamPill.LENS) {
    return new HudControlSizeDp(sc(56), sc(56));
  }
  if (pill === CamPill.LEVEL) {
    return new HudControlSizeDp(sc(42), sc(42));
  }
  return new HudControlSizeDp(sc(42), sc(42));
}

/** 细网格单一单元格尺寸（dp）= 全站所有控件高宽的最大公因数（手机 14dp / 平板 21dp）。 */
export function finePageUnitDp(tallScreen: boolean = false): number {
  const sizes: Array<HudControlSizeDp> = [];
  for (const e of HudEntry.ALL) {
    sizes.push(hudControlSizeDp(e, tallScreen));
  }
  return gcdOfControlDimensionsDp(sizes);
}

/** 细网格单一单元格像素边长（px）。 */
export function finePageCellPx(tallScreen: boolean, density: number): number {
  const px: number = Math.ceil(finePageUnitDp(tallScreen) * density);
  return px > 1 ? px : 1;
}

/** 每颗控件在 GCD 细网格中的精确整数占格（`span.cols * unitDp == widthDp`、`span.rows * unitDp == heightDp`）。 */
export function finePageSpanOf(entry: HudEntry, tallScreen: boolean = false): GridSpan {
  const unit: number = Math.max(1, finePageUnitDp(tallScreen));
  const sz: HudControlSizeDp = hudControlSizeDp(entry, tallScreen);
  const cols: number = Math.trunc(sz.widthDp / unit);
  const rows: number = Math.trunc(sz.heightDp / unit);
  return new GridSpan(cols > 1 ? cols : 1, rows > 1 ? rows : 1);
}

/** 细网格主辅线步进（3 细格 = 1 颗默认轨道圆钮 / 俯仰仪的精确步距 42dp / 63dp）。 */
export const FINE_GRID_MAJOR_STEP_CELLS: number = 3;

/** 细网格持久化列/行护栏（足以容纳超宽屏 240×14dp = 3360dp、160×14dp = 2240dp）。 */
export function finePageGridColCap(): number {
  return FINE_PAGE_GRID_COL_CAP;
}

export function finePageGridRowCap(): number {
  return FINE_PAGE_GRID_ROW_CAP;
}

function fineClampInt(v: number, lo: number, hi: number): number {
  return v < lo ? lo : (v > hi ? hi : v);
}

function fineFloorModInt(a: number, m: number): number {
  if (m <= 0) {
    return 0;
  }
  const r: number = a % m;
  return r < 0 ? r + m : r;
}

/**
 * 将控件块左上角像素坐标四舍五入吸附到最近的细网格格位（±0.5 格对称容差，
 * 消除 floor 整除造成的 -0.5 格向左上偏移）。
 */
export function fineNearestCellForTopLeftPx(
  topLeftX: number,
  topLeftY: number,
  originX: number,
  originY: number,
  cellPx: number
): HudPageCell {
  if (cellPx <= 0) {
    return new HudPageCell(0, 0);
  }
  const col: number = Math.max(0, Math.round((topLeftX - originX) / cellPx));
  const row: number = Math.max(0, Math.round((topLeftY - originY) / cellPx));
  return new HudPageCell(col, row);
}

function finePageGridOriginCore(
  safeWPx: number,
  safeHPx: number,
  defaultLeftInsetPx: number,
  cellPx: number
): HudPointPx {
  if (cellPx <= 0) {
    return new HudPointPx(0, 0);
  }
  let ox: number;
  if (safeWPx > cellPx) {
    const usableW: number = Math.max(cellPx, safeWPx - defaultLeftInsetPx * 2);
    const cols: number = Math.max(1, Math.trunc(usableW / cellPx));
    const remX: number = Math.max(0, safeWPx - cols * cellPx);
    ox = fineClampInt(Math.trunc(remX / 2), 0, Math.max(0, cellPx - 1));
  } else {
    ox = fineFloorModInt(defaultLeftInsetPx, cellPx);
  }
  const remY: number = fineFloorModInt(safeHPx, cellPx);
  const oy: number = fineClampInt(Math.trunc(remY / 2), 0, Math.max(0, cellPx - 1));
  return new HudPointPx(ox, oy);
}

/**
 * 确定性细网格相位原点（∈ `[0, cellPx)`）：
 * - 横轴按左右对称安全留白（优先保障两侧各留至少 [defaultLeftInsetPx]）均分余量，确保左轨与右轨
 *   距屏幕左右边缘误差 ≤ 1px 绝对对称，彻底消除右轨贴边偏紧；
 * - 纵轴按整格最大容纳高度垂直居中取相位 `((safeHPx % cellPx) / 2)`，保证屏幕上下留白均衡；
 * - 完全不依赖可变控件数，拖走或显隐任何控件绝不导致基准网格漂移。
 *
 * ArkTS 适配（无函数重载）：
 * - 四参：`finePageGridOriginPx(safeWPx, safeHPx, defaultLeftInsetPx, cellPx)`
 * - 三参兼容：`finePageGridOriginPx(safeHPx, defaultLeftInsetPx, cellPx)`（等价 safeWPx=0）
 */
export function finePageGridOriginPx(
  safeWOrH: number,
  safeHOrInset: number,
  insetOrCell: number,
  cellPxOpt?: number
): HudPointPx {
  if (cellPxOpt === undefined) {
    return finePageGridOriginCore(0, safeWOrH, safeHOrInset, insetOrCell);
  }
  return finePageGridOriginCore(safeWOrH, safeHOrInset, insetOrCell, cellPxOpt);
}

/**
 * 基于默认控件基准原点 [origin] 的安全区可用网格盒（只限制控件本身不出画面，网格线本身自由横跨画面内外）：
 * 因为 `origin.x ∈ [0, cellPx)` 且 `origin.y ∈ [0, cellPx)`，任意落入 `[0..cols-span.cols, 0..rows-span.rows]`
 * 的控件，其左上角 `origin + cell * cellPx >= 0` 且右下角 `<= safeWPx / safeHPx`，严格保证控件不出画面。
 */
export function finePageGridBoxOf(
  safeWPx: number, safeHPx: number, cellPx: number, originX: number, originY: number
): GridBox {
  if (cellPx <= 0) {
    return new GridBox(1, 1);
  }
  const ox: number = fineClampInt(originX, 0, Math.max(0, cellPx - 1));
  const oy: number = fineClampInt(originY, 0, Math.max(0, cellPx - 1));
  const cols: number = Math.max(1, Math.trunc(Math.max(0, safeWPx - ox) / cellPx));
  const rows: number = Math.max(1, Math.trunc(Math.max(0, safeHPx - oy) / cellPx));
  return new GridBox(cols, rows);
}

/** 带默认控件基准原点 [origin] 的页格左上角像素坐标（编辑页画框/渲染与录制页渲染共用）。 */
export function finePageCellOffsetPx(
  cell: HudPageCell, cellPx: number, origin: HudPointPx
): HudPointPx {
  const col: number = cell.col > 0 ? cell.col : 0;
  const row: number = cell.row > 0 ? cell.row : 0;
  return new HudPointPx(origin.x + col * cellPx, origin.y + row * cellPx);
}

/** 将给定的页格块展开成所覆盖的全部细格集合（哨兵返回空集）。 */
export function fineSpannedPageCells(cell: HudPageCell, span: GridSpan): Array<HudPageCell> {
  const out: Array<HudPageCell> = [];
  if (cell.isDefault) {
    return out;
  }
  for (let dr = 0; dr < span.rows; dr++) {
    for (let dc = 0; dc < span.cols; dc++) {
      out.push(new HudPageCell(cell.col + dc, cell.row + dr));
    }
  }
  return out;
}

function fineBlockFits(
  col: number, row: number, span: GridSpan, occupied: Set<string>
): boolean {
  for (let dc = 0; dc < span.cols; dc++) {
    for (let dr = 0; dr < span.rows; dr++) {
      if (occupied.has(new HudPageCell(col + dc, row + dr).token)) {
        return false;
      }
    }
  }
  return true;
}

/**
 * 细网格落点吸附：严格将控件整块钳制在画面安全区 [box] 内（绝不出画面），
 * 避开已有落位控件与保留禁区，冲突时就近吸附到最近空细格块，绝不推挤已有控件。
 *
 * ArkTS 适配：[pageCells] 键为条目 id；[reservedCells] 为被占细格 token 集。
 */
export function finePageDropOf(
  wanted: HudPageCell,
  pageCells: Map<string, HudPageCell>,
  self: HudEntry,
  box: GridBox,
  reservedCells: Set<string> = new Set<string>(),
  tallScreen: boolean = false
): HudPageCell {
  const span: GridSpan = finePageSpanOf(self, tallScreen);
  const maxCol: number = Math.max(0, box.cols - span.cols);
  const maxRow: number = Math.max(0, box.rows - span.rows);
  const targetCol: number = fineClampInt(wanted.col, 0, maxCol);
  const targetRow: number = fineClampInt(wanted.row, 0, maxRow);
  const occupied: Set<string> = new Set<string>();
  reservedCells.forEach((token: string): void => {
    if (token !== '-') {
      occupied.add(token);
    }
  });
  pageCells.forEach((c: HudPageCell, id: string): void => {
    if (id !== self.id && !c.isDefault) {
      const entry: HudEntry | undefined = HudEntry.fromId(id);
      if (entry === undefined) {
        return;
      }
      const sp: GridSpan = finePageSpanOf(entry, tallScreen);
      for (const cell of fineSpannedPageCells(c, sp)) {
        occupied.add(cell.token);
      }
    }
  });
  if (fineBlockFits(targetCol, targetRow, span, occupied)) {
    return new HudPageCell(targetCol, targetRow);
  }
  let bestCol: number = targetCol;
  let bestRow: number = targetRow;
  let bestDistSq: number = Number.MAX_SAFE_INTEGER;
  for (let r = 0; r <= maxRow; r++) {
    const dr: number = r - targetRow;
    const drSq: number = dr * dr;
    if (drSq > bestDistSq) {
      continue;
    }
    for (let c = 0; c <= maxCol; c++) {
      const dc: number = c - targetCol;
      const dSq: number = dc * dc + drSq;
      if (dSq < bestDistSq && fineBlockFits(c, r, span, occupied)) {
        bestDistSq = dSq;
        bestCol = c;
        bestRow = r;
      }
    }
  }
  return new HudPageCell(bestCol, bestRow);
}

/** 右上角可编辑功能按钮（选择技 / AI站位提示 / 站位线 / 分屏）在细网格中的固定 3×3 占格。 */
export function fineTopActionSpan(tallScreen: boolean = false): GridSpan {
  return new GridSpan(3, 3);
}

/** 右上角固定设置按钮在细网格中的占格（不可拖动，常驻右上角 3×3）。 */
export function fixedSettingsCellOf(box: GridBox, tallScreen: boolean = false): HudPageCell {
  if (box.cols <= 0 || box.rows <= 0) {
    return new HudPageCell(0, 0);
  }
  return new HudPageCell(Math.max(0, box.cols - 3), 0);
}

/** 右上角固定设置按钮占用的禁止覆盖细格（返回被占细格 token 集，任何其他控件不得压入此区域）。 */
export function fineSettingsReservedCells(box: GridBox, tallScreen: boolean = false): Set<string> {
  const out: Set<string> = new Set<string>();
  if (box.cols <= 0 || box.rows <= 0) {
    return out;
  }
  const s: GridSpan = fineTopActionSpan(tallScreen);
  const cell: HudPageCell = fixedSettingsCellOf(box, tallScreen);
  for (const c of fineSpannedPageCells(cell, s)) {
    out.add(c.token);
  }
  return out;
}

/** 右上角 4 颗可编辑顶部功能按钮（选择技 / AI站位提示 / 站位线 / 分屏，实验关时不含分屏）的默认细网格落位。 */
export function defaultTopActionCellsOf(
  box: GridBox,
  experimentalOn: boolean,
  tallScreen: boolean = false
): Map<string, HudPageCell> {
  const out: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  if (box.cols <= 0 || box.rows <= 0) {
    return out;
  }
  const step: number = fineTopActionSpan(tallScreen).cols;
  if (experimentalOn) {
    out.set(hudTopActionKey(HudTopAction.SPLIT),
      new HudPageCell(Math.max(0, box.cols - step * 2), 0));
    out.set(hudTopActionKey(HudTopAction.MARKER),
      new HudPageCell(Math.max(0, box.cols - step * 3), 0));
    out.set(hudTopActionKey(HudTopAction.STANCE),
      new HudPageCell(Math.max(0, box.cols - step * 4), 0));
    out.set(hudTopActionKey(HudTopAction.SKILL),
      new HudPageCell(Math.max(0, box.cols - step * 5), 0));
  } else {
    out.set(hudTopActionKey(HudTopAction.MARKER),
      new HudPageCell(Math.max(0, box.cols - step * 2), 0));
    out.set(hudTopActionKey(HudTopAction.STANCE),
      new HudPageCell(Math.max(0, box.cols - step * 3), 0));
    out.set(hudTopActionKey(HudTopAction.SKILL),
      new HudPageCell(Math.max(0, box.cols - step * 4), 0));
  }
  return out;
}

/** 右上角可编辑顶部功能按钮的有效细网格落位（自定义优先，严格钳入 box 且避让固定设置禁区）。 */
export function effectiveTopActionCells(
  layout: HudLayoutTable,
  box: GridBox,
  experimentalOn: boolean,
  tallScreen: boolean = false
): Map<string, HudPageCell> {
  const out: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  if (box.cols <= 0 || box.rows <= 0) {
    return out;
  }
  const defaults: Map<string, HudPageCell> = defaultTopActionCellsOf(box, experimentalOn, tallScreen);
  const span: GridSpan = fineTopActionSpan(tallScreen);
  const occupied: Set<string> = new Set<string>();
  fineSettingsReservedCells(box, tallScreen).forEach((token: string): void => {
    occupied.add(token);
  });
  for (const action of HUD_TOP_ACTIONS) {
    if (!experimentalOn && action === HudTopAction.SPLIT) {
      continue;
    }
    const key: string = hudTopActionKey(action);
    const defCell: HudPageCell | undefined = defaults.get(key);
    if (defCell === undefined) {
      continue;
    }
    const custom: HudPageCell | undefined = layout.topActionCellOf(action);
    const raw: HudPageCell = custom !== undefined ? custom : defCell;
    const clamped: HudPageCell = gridCellToPageCell(
      clampCellToBox(pageCellToGridCell(raw), box, span));
    let blocked: boolean = false;
    for (const c of fineSpannedPageCells(clamped, span)) {
      if (occupied.has(c.token)) {
        blocked = true;
        break;
      }
    }
    const landed: HudPageCell = blocked ? fineBlockDropOf(clamped, span, occupied, box) : clamped;
    out.set(key, landed);
    for (const c of fineSpannedPageCells(landed, span)) {
      occupied.add(c.token);
    }
  }
  return out;
}

/** 底 Dock 在当前旋转态下的细网格占格（横向 3 槽 13×4 / 2 槽 9×4；90°/270° 时宽高互换）。 */
export function fineDockSpanOf(showLens: boolean, rotationDeg: number, tallScreen: boolean = false): GridSpan {
  const norm: number = normalizeDockRotationDeg(rotationDeg);
  const baseCols: number = showLens ? 13 : 9;
  const baseRows: number = 4;
  if (norm === 90 || norm === 270) {
    return new GridSpan(baseRows, baseCols);
  }
  return new GridSpan(baseCols, baseRows);
}

/** 底 Dock 默认细网格落位（水平居中、贴底留窄空隙、不出画面）。 */
export function defaultDockFineCellOf(
  box: GridBox,
  showLens: boolean,
  rotationDeg: number = 0,
  tallScreen: boolean = false
): HudPageCell {
  if (box.cols <= 0 || box.rows <= 0) {
    return new HudPageCell(0, 0);
  }
  const span: GridSpan = fineDockSpanOf(showLens, rotationDeg, tallScreen);
  const col: number = Math.max(0, Math.trunc((box.cols - span.cols) / 2));
  const bottomMargin: number = box.rows >= 23 ? 1 : 0;
  const row: number = Math.max(0, box.rows - span.rows - bottomMargin);
  return gridCellToPageCell(clampCellToBox(pageCellToGridCell(new HudPageCell(col, row)), box, span));
}

/** 底 Dock 的有效细网格落位（自定义优先，按当前旋转态占格钳入 box，不出画面）。 */
export function effectiveDockFineCell(
  layout: HudLayoutTable,
  box: GridBox,
  showLens: boolean,
  tallScreen: boolean = false
): HudPageCell {
  if (box.cols <= 0 || box.rows <= 0) {
    return new HudPageCell(0, 0);
  }
  const span: GridSpan = fineDockSpanOf(showLens, layout.dockRotationDeg, tallScreen);
  const custom: HudPageCell | undefined = layout.dockPageCellOf();
  const raw: HudPageCell = custom !== undefined
    ? custom
    : defaultDockFineCellOf(box, showLens, layout.dockRotationDeg, tallScreen);
  return gridCellToPageCell(clampCellToBox(pageCellToGridCell(raw), box, span));
}

/** 通用细网格整块落点：优先目标块，若被占则就近吸附到最近不重叠空位，绝不出画面。 */
export function fineBlockDropOf(
  wanted: HudPageCell,
  span: GridSpan,
  occupiedCells: Set<string>,
  box: GridBox
): HudPageCell {
  if (box.cols <= 0 || box.rows <= 0) {
    return new HudPageCell(0, 0);
  }
  const maxCol: number = Math.max(0, box.cols - span.cols);
  const maxRow: number = Math.max(0, box.rows - span.rows);
  const targetCol: number = fineClampInt(wanted.col, 0, maxCol);
  const targetRow: number = fineClampInt(wanted.row, 0, maxRow);
  if (fineBlockFits(targetCol, targetRow, span, occupiedCells)) {
    return new HudPageCell(targetCol, targetRow);
  }
  let bestCol: number = targetCol;
  let bestRow: number = targetRow;
  let bestDistSq: number = Number.MAX_SAFE_INTEGER;
  for (let r = 0; r <= maxRow; r++) {
    const dr: number = r - targetRow;
    const drSq: number = dr * dr;
    if (drSq > bestDistSq) {
      continue;
    }
    for (let c = 0; c <= maxCol; c++) {
      const dc: number = c - targetCol;
      const dSq: number = dc * dc + drSq;
      if (dSq < bestDistSq && fineBlockFits(c, r, span, occupiedCells)) {
        bestDistSq = dSq;
        bestCol = c;
        bestRow = r;
      }
    }
  }
  return new HudPageCell(bestCol, bestRow);
}

/** 计算全页联合占格集合（普通控件 + 顶栏 4 钮 + 底 Dock + 固定设置禁区），支持按条目/动作/Dock 排除自身。 */
export function fineOccupiedPageCells(
  effectiveEntryCells: Map<string, HudPageCell>,
  topActionCells: Map<string, HudPageCell>,
  dockCell: HudPageCell | undefined,
  dockSpan: GridSpan | undefined,
  settingsReserved: Set<string>,
  excludeEntryId: string,
  excludeTopAction: string,
  excludeDock: boolean,
  tallScreen: boolean
): Set<string> {
  const out: Set<string> = new Set<string>();
  settingsReserved.forEach((token: string): void => {
    out.add(token);
  });
  effectiveEntryCells.forEach((cell: HudPageCell, id: string): void => {
    if (id === excludeEntryId || cell.isDefault) {
      return;
    }
    const entry: HudEntry | undefined = HudEntry.fromId(id);
    if (entry === undefined) {
      return;
    }
    for (const c of fineSpannedPageCells(cell, finePageSpanOf(entry, tallScreen))) {
      out.add(c.token);
    }
  });
  const actionSpan: GridSpan = fineTopActionSpan(tallScreen);
  topActionCells.forEach((cell: HudPageCell, action: string): void => {
    if (action === excludeTopAction || cell.isDefault) {
      return;
    }
    for (const c of fineSpannedPageCells(cell, actionSpan)) {
      out.add(c.token);
    }
  });
  if (!excludeDock && dockCell !== undefined && !dockCell.isDefault && dockSpan !== undefined) {
    for (const c of fineSpannedPageCells(dockCell, dockSpan)) {
      out.add(c.token);
    }
  }
  return out;
}

/**
 * 镜头控件与底 Dock 的双向磁滞吸附判定：
 * - 当前已在 Dock 内：指针离开 Dock 外扩 [detachPadPx] 才判定脱离；
 * - 当前在 Dock 外：指针进入 Dock 外扩 [attachPadPx] 即判定可重新吸附回 Dock。
 */
export function isLensInDockMagnet(
  pointerX: number,
  pointerY: number,
  dockL: number,
  dockT: number,
  dockR: number,
  dockB: number,
  currentlyInDock: boolean,
  detachPadPx: number,
  attachPadPx: number
): boolean {
  const pad: number = currentlyInDock ? Math.max(0, detachPadPx) : Math.max(0, attachPadPx);
  return pointerX >= dockL - pad && pointerX <= dockR + pad &&
    pointerY >= dockT - pad && pointerY <= dockB + pad;
}

/** 固定系统件（右上按钮带 + 底部居中快门胶囊）在细网格中对应的参考保留区（返回被占细格 token 集）。 */
export function finePageReservedChromeCells(
  box: GridBox,
  tallScreen: boolean = false,
  topButtonsCount: number = 5
): Set<string> {
  const out: Set<string> = new Set<string>();
  if (box.cols <= 0 || box.rows <= 0) {
    return out;
  }
  // 顶部右侧固定按钮带：按真实 3×3 细格占格精算，不使用经验浮点系数
  const topCols: number = Math.min(Math.max(1, topButtonsCount) * fineTopActionSpan(tallScreen).cols, box.cols);
  const topRows: number = Math.min(3, box.rows);
  for (let c = Math.max(0, box.cols - topCols); c < box.cols; c++) {
    for (let r = 0; r < topRows; r++) {
      out.add(new HudPageCell(c, r).token);
    }
  }
  // 底部居中录制键胶囊：底部中段左右各 7~8 细格 × 底部 5 细格
  const mid: number = Math.trunc(box.cols / 2);
  const botHalfW: number = Math.min(tallScreen ? 7 : 8, Math.max(0, Math.trunc(box.cols / 4)));
  const botRows: number = Math.min(5, box.rows);
  const colStart: number = Math.max(0, mid - botHalfW);
  const colEnd: number = Math.min(mid + botHalfW, box.cols - 1);
  for (let c = colStart; c <= colEnd; c++) {
    for (let r = Math.max(0, box.rows - botRows); r < box.rows; r++) {
      out.add(new HudPageCell(c, r).token);
    }
  }
  return out;
}

/**
 * 默认状态下全站所有独立 HUD 控件在 GCD 细网格中的确定性初始格位：
 * - 每颗默认控件从初始态起就已经严丝合缝落在细网格格位内，与默认录制页视觉布局同源一致；
 * - 水平俯仰仪默认位于顶栏「选择技」按钮正左侧、与右上固定按钮成同一水平行；
 * - 所有控件位置彼此完全解耦：任意一颗被拖走后其余未动控件仍读各自固定默认细格位；
 * - 任意两颗默认控件占格矩形互不重叠，且整块严格位于安全区 [box] 内（绝不出画面）。
 *
 * ArkTS 适配：[visibleEntries] 为条目 id 集。
 */
export function defaultFinePageCellsOf(
  visibleEntries: Set<string>,
  box: GridBox,
  tallScreen: boolean = false,
  isLandscape: boolean = true,
  includeLens: boolean = false,
  topButtonsCount: number = 5
): Map<string, HudPageCell> {
  const placed: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  if (box.cols <= 0 || box.rows <= 0) {
    return placed;
  }
  const reserved: Set<string> = finePageReservedChromeCells(box, tallScreen, topButtonsCount);
  const place = (entry: HudEntry, wantedCol: number, wantedRow: number,
    honorReserved: boolean = true): void => {
    if (!visibleEntries.has(entry.id) || placed.has(entry.id)) {
      return;
    }
    const reservedCells: Set<string> = honorReserved ? reserved : new Set<string>();
    const cell: HudPageCell = finePageDropOf(
      new HudPageCell(wantedCol, wantedRow), placed, entry, box, reservedCells, tallScreen);
    placed.set(entry.id, cell);
  };

  // 1. 顶栏信息段（左上：保留 1 细格左距防大 R 曲面圆角裁切）
  const topStartCol: number = box.cols >= 16 ? 1 : 0;
  place(HudEntry.ofPill(CamPill.SIZE), topStartCol, 0);
  place(HudEntry.ofPill(CamPill.STORAGE), topStartCol, 2);

  // 2. 水平俯仰仪（3×3）：位于顶栏「选择技」正左侧同行（row = 0），随实验钮数量（5 钮/4 钮）严格紧邻
  const levelEntry: HudEntry = HudEntry.ofPill(CamPill.LEVEL);
  if (visibleEntries.has(levelEntry.id)) {
    const experiment: boolean = topButtonsCount >= 5;
    const actionDefaults: Map<string, HudPageCell> = defaultTopActionCellsOf(box, experiment, tallScreen);
    const skillCell: HudPageCell | undefined = actionDefaults.get(hudTopActionKey(HudTopAction.SKILL));
    const skillCol: number = skillCell !== undefined
      ? skillCell.col
      : (box.cols - (experiment ? 15 : 12));
    const levelCol: number = Math.max(0, skillCol - 3);
    place(levelEntry, levelCol, 0);
  }

  // 3. 左轨 6 颗工具圆钮（每颗 3×3，列 0 紧贴默认左缘）
  const leftOrder: Array<HudEntry> = [
    HudEntry.ofPill(CamPill.DENOISE), HudEntry.ofPill(CamPill.STAB), HudEntry.ofPill(CamPill.ECHO),
    HudEntry.ofPill(CamPill.TONE), HudEntry.ofPill(CamPill.GLOW), HudEntry.ofPill(CamPill.CURVE)
  ].filter((e: HudEntry): boolean => visibleEntries.has(e.id));
  const leftTotalRows: number = leftOrder.length * 3;
  const topFloor: number = (visibleEntries.has(HudEntry.ofPill(CamPill.STORAGE).id) ||
    visibleEntries.has(HudEntry.ofPill(CamPill.SIZE).id)) ? 4 : 3;
  let leftStartRow: number;
  if (tallScreen) {
    leftStartRow = Math.max(4, Math.trunc((box.rows - leftTotalRows) / 2));
  } else {
    const usable: number = Math.max(0, box.rows - topFloor);
    const centered: number = topFloor + Math.trunc((usable - leftTotalRows) / 2);
    const totalLeftMax: number = Math.max(0, box.rows - leftTotalRows);
    const rawMax: number = Math.max(topFloor, Math.max(0, box.rows - leftTotalRows - 1));
    const maxRow: number = rawMax > totalLeftMax ? totalLeftMax : rawMax;
    const loRow: number = topFloor < totalLeftMax ? topFloor : totalLeftMax;
    leftStartRow = fineClampInt(centered, loRow, maxRow);
  }
  for (let idx = 0; idx < leftOrder.length; idx++) {
    place(leftOrder[idx], 0, leftStartRow + idx * 3);
  }

  // 4. 右轨 6 颗工具圆钮（3×3，贴右缘；与左轨严格水平对称居中）
  const rightCol: number = Math.max(0, box.cols - 3);
  const rightOrder: Array<HudEntry> = [
    HudEntry.ofPill(CamPill.FOCUS), HudEntry.ofPill(CamPill.ZOOM), HudEntry.ofPill(CamPill.FLASH),
    HudEntry.ofPill(CamPill.REFLINE), HudEntry.ofPill(CamPill.MONITOR), HudEntry.ofPill(CamPill.BT)
  ].filter((e: HudEntry): boolean => visibleEntries.has(e.id));
  const rightTotalRows: number = rightOrder.length * 3;
  let rightStartRow: number;
  if (tallScreen) {
    rightStartRow = Math.max(4, Math.trunc((box.rows - rightTotalRows) / 2));
  } else {
    const rightMax: number = Math.max(0, box.rows - rightTotalRows);
    rightStartRow = fineClampInt(leftStartRow, Math.min(3, rightMax), rightMax);
  }
  for (let idx = 0; idx < rightOrder.length; idx++) {
    place(rightOrder[idx], rightCol, rightStartRow + idx * 3);
  }

  // 5. 右下参数读数（每颗 4×2；横屏默认 3 列 × 2 行，与右轨留 1 细格呼吸缝）
  const readoutOrder: Array<HudEntry> = [
    HudEntry.ofItem(HudItem.SHUTTER), HudEntry.ofItem(HudItem.ISO), HudEntry.ofItem(HudItem.EV),
    HudEntry.ofItem(HudItem.WB), HudEntry.ofItem(HudItem.BITRATE), HudEntry.ofItem(HudItem.FPS)
  ].filter((e: HudEntry): boolean => visibleEntries.has(e.id));
  if (readoutOrder.length > 0) {
    const perRow: number = isLandscape && box.cols >= 32 ? 3 : 2;
    const rowCount: number = Math.trunc((readoutOrder.length + perRow - 1) / perRow);
    const totalCols: number = perRow * 4;
    const startCol: number = Math.max(0, rightCol - 1 - totalCols);
    const bottomMargin: number = box.rows >= 23 ? 1 : 0;
    const startRow: number = Math.max(0, box.rows - bottomMargin - rowCount * 2);
    for (let idx = 0; idx < readoutOrder.length; idx++) {
      const c: number = startCol + (idx % perRow) * 4;
      const r: number = startRow + Math.trunc(idx / perRow) * 2;
      place(readoutOrder[idx], c, r);
    }
  }

  // 6. 音量表（2×5，左轨右侧留 1 细格呼吸缝）
  const volEntry: HudEntry = HudEntry.ofPill(CamPill.VOLUME);
  if (visibleEntries.has(volEntry.id)) {
    place(volEntry, fineClampInt(4, 0, Math.max(0, box.cols - 2)), leftStartRow);
  }

  // 7. 可选镜头槽（默认保留在居中底栏快门胶囊内；仅在显式请求独立网格时分配）
  const lensEntry: HudEntry = HudEntry.ofPill(CamPill.LENS);
  if (includeLens && visibleEntries.has(lensEntry.id)) {
    const mid: number = Math.trunc(box.cols / 2);
    place(lensEntry, Math.max(4, mid - 12), Math.max(0, box.rows - 4));
  }

  // 8. 兜底：若可见集中有其他尚未映射的独立条目（排除默认归底栏的 LENS），自动寻空格落定
  visibleEntries.forEach((id: string): void => {
    if (placed.has(id)) {
      return;
    }
    if (!includeLens && id === lensEntry.id) {
      return;
    }
    const entry: HudEntry | undefined = HudEntry.fromId(id);
    if (entry !== undefined) {
      place(entry, 4, 4);
    }
  });

  return placed;
}

/**
 * 解析当前所有独立控件在 GCD 细网格中的有效格位：
 * - 用户拖动过的控件（位于 `layout.pageCells`）使用其保存格位并严格钳制在画面 [box] 内；
 * - 未拖动过的控件始终保持各自的独立默认格位（拖走任何一颗，其余所有控件坐标 100% 不变）。
 */
export function effectiveFinePageCells(
  layout: HudLayoutTable,
  defaultCells: Map<string, HudPageCell>,
  visibleEntries: Set<string>,
  box: GridBox,
  tallScreen: boolean = false
): Map<string, HudPageCell> {
  const result: Map<string, HudPageCell> = new Map<string, HudPageCell>();
  if (box.cols <= 0 || box.rows <= 0) {
    return result;
  }
  // 先铺入所有默认独立控件（若已有自定义格位则被用户格位覆盖）
  defaultCells.forEach((defCell: HudPageCell, id: string): void => {
    if (!visibleEntries.has(id)) {
      return;
    }
    const entry: HudEntry | undefined = HudEntry.fromId(id);
    if (entry === undefined) {
      return;
    }
    const custom: HudPageCell | undefined = layout.pageCellOf(entry);
    const raw: HudPageCell = custom !== undefined ? custom : defCell;
    const span: GridSpan = finePageSpanOf(entry, tallScreen);
    result.set(id, gridCellToPageCell(clampCellToBox(pageCellToGridCell(raw), box, span)));
  });
  // 再补入原本在底栏（如 LENS）但被用户手动拖到细网格里的自定义控件
  layout.pageCells.forEach((customCell: HudPageCell, id: string): void => {
    if (!visibleEntries.has(id) || result.has(id) || customCell.isDefault) {
      return;
    }
    const entry: HudEntry | undefined = HudEntry.fromId(id);
    if (entry === undefined) {
      return;
    }
    const span: GridSpan = finePageSpanOf(entry, tallScreen);
    result.set(id, gridCellToPageCell(clampCellToBox(pageCellToGridCell(customCell), box, span)));
  });
  return result;
}

// ------------------------------------------------------------------ 底 Dock 旋转按钮自适应避让

/** 安全区局部像素矩形（左/上含，右/下开）；用于编辑页底 Dock 旋转按钮的自适应避让。 */
export class HudRectPx {
  readonly left: number;
  readonly top: number;
  readonly right: number;
  readonly bottom: number;

  constructor(left: number, top: number, right: number, bottom: number) {
    this.left = left;
    this.top = top;
    this.right = right;
    this.bottom = bottom;
  }

  get width(): number {
    return Math.max(0, this.right - this.left);
  }

  get height(): number {
    return Math.max(0, this.bottom - this.top);
  }

  get centerX(): number {
    return Math.trunc((this.left + this.right) / 2);
  }

  get centerY(): number {
    return Math.trunc((this.top + this.bottom) / 2);
  }

  inflate(pad: number): HudRectPx {
    return pad <= 0 ? this : new HudRectPx(this.left - pad, this.top - pad,
      this.right + pad, this.bottom + pad);
  }

  intersects(other: HudRectPx): boolean {
    return this.left < other.right && other.left < this.right &&
      this.top < other.bottom && other.top < this.bottom;
  }

  intersectionArea(other: HudRectPx): number {
    const w: number = Math.min(this.right, other.right) - Math.max(this.left, other.left);
    const h: number = Math.min(this.bottom, other.bottom) - Math.max(this.top, other.top);
    return w > 0 && h > 0 ? w * h : 0;
  }
}

/**
 * 计算编辑页底 Dock 悬浮旋转按钮的自适应落点（安全区局部 px）。
 *
 * 约束优先级：
 * 1. 严格保持安全区边缘留白 `x in minX..maxX && y in minY..maxY`，绝不触边；
 * 2. 严格不压录制 Dock 自身、不与任何 [obstacles] 相交；
 * 3. 默认优先右侧居中紧贴 Dock，靠右/靠左越界或受阻时依次尝试左侧、上方、下方，
 *    并沿当前合法侧边滑移错位；四周均被围堵时在全安全区网格内就近寻找空位；
 * 4. 优先绕开带 [obstaclePadPx] 的障碍，无解时去掉 pad 重试；仍无解则取 Dock/障碍重叠面积
 *    最小（其次距 Dock 中心最近）的合法点，始终不越出安全区边界。
 */
export function resolveDockRotateButtonOffsetPx(
  dockRect: HudRectPx,
  obstacles: Array<HudRectPx>,
  areaW: number,
  areaH: number,
  buttonSizePx: number,
  gapPx: number,
  edgePadPx: number,
  obstaclePadPx: number = 0,
  stepPx?: number
): HudPointPx {
  if (areaW <= 0 || areaH <= 0) {
    return new HudPointPx(0, 0);
  }
  const size: number = Math.max(1, buttonSizePx);
  const half: number = Math.trunc(size / 2);
  const padCapX: number = Math.max(0, Math.trunc((areaW - size) / 2));
  const padCapY: number = Math.max(0, Math.trunc((areaH - size) / 2));
  const effPadX: number = fineClampInt(Math.max(0, edgePadPx), 0, padCapX);
  const effPadY: number = fineClampInt(Math.max(0, edgePadPx), 0, padCapY);
  const minX: number = effPadX;
  const maxX: number = Math.max(minX, areaW - effPadX - size);
  const minY: number = effPadY;
  const maxY: number = Math.max(minY, areaH - effPadY - size);
  const gap: number = Math.max(0, gapPx);
  const step: number = stepPx === undefined
    ? Math.max(1, Math.trunc(size / 3))
    : Math.max(1, stepPx);
  const safeObstacles: Array<HudRectPx> = obstacles.filter((o: HudRectPx): boolean =>
    o.width > 0 && o.height > 0);

  const rectAt = (x: number, y: number): HudRectPx =>
    new HudRectPx(x, y, x + size, y + size);

  const fits = (x: number, y: number, pad: number): boolean => {
    if (x < minX || x > maxX || y < minY || y > maxY) {
      return false;
    }
    const cand: HudRectPx = rectAt(x, y);
    if (cand.intersects(dockRect)) {
      return false;
    }
    for (const obs of safeObstacles) {
      const blocked: HudRectPx = pad > 0 ? obs.inflate(pad) : obs;
      if (cand.intersects(blocked)) {
        return false;
      }
    }
    return true;
  };

  const addVerticalLine = (
    out: Array<HudPointPx>,
    x: number,
    centerY: number,
    dockTop: number,
    dockBottom: number
  ): void => {
    const anchors: Set<number> = new Set<number>();
    anchors.add(fineClampInt(centerY, minY, maxY));
    anchors.add(fineClampInt(dockTop, minY, maxY));
    anchors.add(fineClampInt(dockBottom - size, minY, maxY));
    const span: number = Math.max(maxY - minY, (dockBottom - dockTop) + step * 2);
    let k: number = 1;
    while (k * step <= span) {
      const dy: number = k * step;
      anchors.add(fineClampInt(centerY - dy, minY, maxY));
      anchors.add(fineClampInt(centerY + dy, minY, maxY));
      k++;
    }
    anchors.forEach((y: number): void => {
      out.push(new HudPointPx(x, y));
    });
  };

  const addHorizontalLine = (
    out: Array<HudPointPx>,
    y: number,
    centerX: number,
    dockLeft: number,
    dockRight: number
  ): void => {
    const anchors: Set<number> = new Set<number>();
    anchors.add(fineClampInt(centerX, minX, maxX));
    anchors.add(fineClampInt(dockLeft, minX, maxX));
    anchors.add(fineClampInt(dockRight - size, minX, maxX));
    const span: number = Math.max(maxX - minX, (dockRight - dockLeft) + step * 2);
    let k: number = 1;
    while (k * step <= span) {
      const dx: number = k * step;
      anchors.add(fineClampInt(centerX - dx, minX, maxX));
      anchors.add(fineClampInt(centerX + dx, minX, maxX));
      k++;
    }
    anchors.forEach((x: number): void => {
      out.push(new HudPointPx(x, y));
    });
  };

  const scanSidePass = (pad: number): HudPointPx | undefined => {
    const rightX: number = dockRect.right + gap;
    const leftX: number = dockRect.left - gap - size;
    const topY: number = dockRect.top - gap - size;
    const bottomY: number = dockRect.bottom + gap;
    const centerY: number = fineClampInt(dockRect.centerY - half, minY, maxY);
    const centerX: number = fineClampInt(dockRect.centerX - half, minX, maxX);

    // Tier 1：四向紧贴正中锚位（右 → 左 → 上 → 下）
    if (rightX >= minX && rightX <= maxX && fits(rightX, centerY, pad)) {
      return new HudPointPx(rightX, centerY);
    }
    if (leftX >= minX && leftX <= maxX && fits(leftX, centerY, pad)) {
      return new HudPointPx(leftX, centerY);
    }
    if (topY >= minY && topY <= maxY && fits(centerX, topY, pad)) {
      return new HudPointPx(centerX, topY);
    }
    if (bottomY >= minY && bottomY <= maxY && fits(centerX, bottomY, pad)) {
      return new HudPointPx(centerX, bottomY);
    }

    // Tier 2：四边沿边对称错位扫描 + 四个外角位，取与 Dock 中心距离最近者
    const candidates: Array<HudPointPx> = [];
    if (rightX >= minX && rightX <= maxX) {
      addVerticalLine(candidates, rightX, centerY, dockRect.top, dockRect.bottom);
    }
    if (leftX >= minX && leftX <= maxX) {
      addVerticalLine(candidates, leftX, centerY, dockRect.top, dockRect.bottom);
    }
    if (topY >= minY && topY <= maxY) {
      addHorizontalLine(candidates, topY, centerX, dockRect.left, dockRect.right);
    }
    if (bottomY >= minY && bottomY <= maxY) {
      addHorizontalLine(candidates, bottomY, centerX, dockRect.left, dockRect.right);
    }

    const topAnchorY: number = fineClampInt(dockRect.top, minY, maxY);
    const bottomAnchorY: number = fineClampInt(dockRect.bottom - size, minY, maxY);
    const leftAnchorX: number = fineClampInt(dockRect.left, minX, maxX);
    const rightAnchorX: number = fineClampInt(dockRect.right - size, minX, maxX);
    if (rightX >= minX && rightX <= maxX) {
      candidates.push(new HudPointPx(rightX, topAnchorY));
      candidates.push(new HudPointPx(rightX, bottomAnchorY));
    }
    if (leftX >= minX && leftX <= maxX) {
      candidates.push(new HudPointPx(leftX, topAnchorY));
      candidates.push(new HudPointPx(leftX, bottomAnchorY));
    }
    if (topY >= minY && topY <= maxY) {
      candidates.push(new HudPointPx(leftAnchorX, topY));
      candidates.push(new HudPointPx(rightAnchorX, topY));
    }
    if (bottomY >= minY && bottomY <= maxY) {
      candidates.push(new HudPointPx(leftAnchorX, bottomY));
      candidates.push(new HudPointPx(rightAnchorX, bottomY));
    }

    let best: HudPointPx | undefined = undefined;
    let bestDistSq: number = Number.MAX_SAFE_INTEGER;
    for (const p of candidates) {
      if (!fits(p.x, p.y, pad)) {
        continue;
      }
      const dx: number = (p.x + half) - dockRect.centerX;
      const dy: number = (p.y + half) - dockRect.centerY;
      const dSq: number = dx * dx + dy * dy;
      if (dSq < bestDistSq) {
        bestDistSq = dSq;
        best = p;
      }
    }
    return best;
  };

  const axisSamples = (min: number, max: number, stride: number): Array<number> => {
    const list: Array<number> = [];
    if (min >= max) {
      list.push(min);
      return list;
    }
    let v: number = min;
    while (v < max) {
      list.push(v);
      v += stride;
    }
    list.push(max);
    return list;
  };

  const scanGlobalPass = (pad: number): HudPointPx | undefined => {
    const xs: Array<number> = axisSamples(minX, maxX, step);
    const ys: Array<number> = axisSamples(minY, maxY, step);
    let best: HudPointPx | undefined = undefined;
    let bestDistSq: number = Number.MAX_SAFE_INTEGER;
    for (const y of ys) {
      for (const x of xs) {
        if (!fits(x, y, pad)) {
          continue;
        }
        const dx: number = (x + half) - dockRect.centerX;
        const dy: number = (y + half) - dockRect.centerY;
        const dSq: number = dx * dx + dy * dy;
        if (dSq < bestDistSq) {
          bestDistSq = dSq;
          best = new HudPointPx(x, y);
        }
      }
    }
    return best;
  };

  const preferredPad: number = Math.max(0, obstaclePadPx);
  const sideA: HudPointPx | undefined = scanSidePass(preferredPad);
  const passA: HudPointPx | undefined = sideA !== undefined ? sideA : scanGlobalPass(preferredPad);
  if (passA !== undefined) {
    return passA;
  }
  const sideB: HudPointPx | undefined = scanSidePass(0);
  const passB: HudPointPx | undefined = sideB !== undefined ? sideB : scanGlobalPass(0);
  if (passB !== undefined) {
    return passB;
  }

  // Tier 4：极端满屏保底，优先 Dock 重叠最小、其次障碍重叠最小、再次距中心最近；仍严格不触边
  let best: HudPointPx = new HudPointPx(minX, minY);
  let bestDockOverlap: number = Number.MAX_SAFE_INTEGER;
  let bestObsOverlap: number = Number.MAX_SAFE_INTEGER;
  let bestDistSq: number = Number.MAX_SAFE_INTEGER;
  const xs: Array<number> = axisSamples(minX, maxX, step);
  const ys: Array<number> = axisSamples(minY, maxY, step);
  for (const y of ys) {
    for (const x of xs) {
      const cand: HudRectPx = rectAt(x, y);
      const dOverlap: number = cand.intersectionArea(dockRect);
      let oOverlap: number = 0;
      for (const obs of safeObstacles) {
        oOverlap += cand.intersectionArea(obs);
      }
      const dx: number = (x + half) - dockRect.centerX;
      const dy: number = (y + half) - dockRect.centerY;
      const dSq: number = dx * dx + dy * dy;
      if (dOverlap < bestDockOverlap ||
        (dOverlap === bestDockOverlap && oOverlap < bestObsOverlap) ||
        (dOverlap === bestDockOverlap && oOverlap === bestObsOverlap && dSq < bestDistSq)) {
        bestDockOverlap = dOverlap;
        bestObsOverlap = oOverlap;
        bestDistSq = dSq;
        best = new HudPointPx(x, y);
      }
    }
  }
  return best;
}
