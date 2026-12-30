/**
 * 取景 HUD 编辑页（整页 GCD 细网格自由编排 + 顺序/显隐编辑）。
 *
 * 布局编辑（默认）：全页 GCD 细网格（14vp/21vp 格）自由摆放——普通条目、右上 4 颗可编辑顶部按钮、
 * 右上固定设置禁区、底栏 Dock（可拖动、可 90° 旋转、镜头可拖入/拖出磁吸）；落点一律走
 * core/HudPageGrid 纯函数（就近吸附、禁区避让、旋转钮自适应避让），持久化一律走
 * HudLayoutTable 的 v3 `;G`/`;K`/`;A`/`withPageCell`/`withDockPageCell`/`withTopActionCell`/`rotateDockCcw90`。
 * 顺序编辑：保留原有 READOUT 顺序/显隐列表与 ↑/↓/⇄/长按纵拖（`HudDragOrder` + `withZoneOrder`）。
 * 每次动作即存（SettingsStore.save 串行化）。
 */
import { common } from '@kit.AbilityKit';
import { CameraSettings, SettingsStore } from '../ui/SettingsStore';
import { CamPill, CamPills, HudItem, HudItems } from '../core/Constants';
import {
  GridBox, GridCell, GridSpan, HUD_TOP_ACTIONS, HudEntry, HudGridItem, HudGridPlan, HudLayoutTable,
  HudPageCell, HudTopAction, HudZone, editorVisibleEntries, gridSpanOf, hudTopActionFromKey,
  hudTopActionKey, hudZoneAll, hudZoneKey
} from '../core/HudLayout';
import {
  FINE_GRID_MAJOR_STEP_CELLS, HudPointPx, HudRectPx, defaultDockFineCellOf, defaultFinePageCellsOf,
  defaultTopActionCellsOf, effectiveDockFineCell, effectiveFinePageCells, effectiveTopActionCells,
  fineBlockDropOf, fineDockSpanOf, fineNearestCellForTopLeftPx, fineOccupiedPageCells,
  finePageCellOffsetPx, finePageCellPx, finePageGridBoxOf, finePageGridOriginPx, finePageSpanOf,
  fineSettingsReservedCells, fineTopActionSpan, fixedSettingsCellOf, isLensInDockMagnet,
  resolveDockRotateButtonOffsetPx
} from '../core/HudPageGrid';
import { HudDragOrder } from '../core/HudDragOrder';
import { HudColor, HudShape, HudSpace, HudTouch, HudType } from '../ui/HudTokens';
import { WindowChrome } from '../ui/WindowChrome';

/** 细网格画布：一颗普通控件瓦片 */
class FineTile {
  entry: HudEntry;
  cell: HudPageCell;
  span: GridSpan;
  label: string;

  constructor(entry: HudEntry, cell: HudPageCell, span: GridSpan, label: string) {
    this.entry = entry;
    this.cell = cell;
    this.span = span;
    this.label = label;
  }

  key(): string {
    return `${this.entry.id}_${this.cell.token}_${this.span.cols}x${this.span.rows}`;
  }
}

/** 细网格画布：一颗右上可编辑顶部按钮瓦片 */
class FineActionTile {
  action: HudTopAction;
  key: string;
  cell: HudPageCell;
  span: GridSpan;
  label: string;

  constructor(action: HudTopAction, key: string, cell: HudPageCell, span: GridSpan, label: string) {
    this.action = action;
    this.key = key;
    this.cell = cell;
    this.span = span;
    this.label = label;
  }

  forKey(): string {
    return `${this.key}_${this.cell.token}`;
  }
}

/** 细网格画布：一条网格线 */
class FineLine {
  key: string;
  x: number;
  y: number;
  w: number;
  h: number;
  major: boolean;

  constructor(key: string, x: number, y: number, w: number, h: number, major: boolean) {
    this.key = key;
    this.x = x;
    this.y = y;
    this.w = w;
    this.h = h;
    this.major = major;
  }
}

@Entry
@Component
struct HudEditor {
  @State settings: CameraSettings = new CameraSettings();
  /** 当前 hud_layout 原文镜像（驱动细网格画布状态刷新） */
  @State hudLayoutRaw: string = '';
  /** READOUT 容器的完整顺序（含被隐藏的条目；隐藏只影响渲染，不改变顺序） */
  @State order: Array<HudEntry> = [];
  /** HDG 批：拖拽状态（-1 = 未拖）。按下记起下标，移动时按位移算目标下标，释放落位 */
  @State dragFrom: number = -1;
  @State dragTo: number = -1;
  /** 画布尺寸（vp） */
  @State stageW: number = 640;
  @State stageH: number = 320;
  /** 整页细网格拖拽状态 */
  @State dragKind: string = '';
  @State dragKey: string = '';
  @State dragDx: number = 0;
  @State dragDy: number = 0;
  @State lensMagnetActive: boolean = false;
  /** 底栏旋转按钮显示状态（3 秒自隐） */
  @State dockRotateVisible: boolean = false;
  /** 拖拽目标预览虚框 */
  @State previewActive: boolean = false;
  @State previewX: number = 0;
  @State previewY: number = 0;
  @State previewW: number = 0;
  @State previewH: number = 0;
  /** true = 布局编辑（整页细网格自由编排）；false = 顺序编辑（原 READOUT 列表） */
  @State layoutMode: boolean = true;
  private rowHeightVp: number = 0;
  @State loading: boolean = true;
  @State message: string = '';
  private saving: boolean = false;
  private pendingSave: boolean = false;
  private ctx: common.Context | undefined = undefined;
  /** 细网格拖拽起点与当前落点（非 @State，仅在释放时消费） */
  private dragStartX: number = 0;
  private dragStartY: number = 0;
  private dragW: number = 0;
  private dragH: number = 0;
  private dropCell: HudPageCell = HudPageCell.DEFAULT;
  private dragStartLensLeft: number = 0;
  private dragStartLensTop: number = 0;
  private dockRotateTimer: number = -1;

  aboutToAppear(): void {
    this.ctx = this.getUIContext().getHostContext() as common.Context | undefined;
    if (this.ctx === undefined) {
      this.loading = false;
      this.message = 'no host context';
      return;
    }
    WindowChrome.lastWindow(this.ctx).then((win): Promise<void> =>
      WindowChrome.applyStandardDark(win)).catch((e: Object): void => {
    });
    SettingsStore.load(this.ctx).then((s: CameraSettings): void => {
      this.settings = s;
      this.reloadOrder();
      this.loading = false;
    }).catch((e: Object): void => {
      this.loading = false;
      this.message = `读取设置失败: ${e}`;
    });
  }

  aboutToDisappear(): void {
    if (this.dockRotateTimer >= 0) {
      clearTimeout(this.dockRotateTimer);
      this.dockRotateTimer = -1;
    }
  }

  /** 从 hud_layout 原文解出 READOUT 顺序（坏串/空串 = 默认表 = HudItem 枚举声明序） */
  private reloadOrder(): void {
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    this.order = table.orderOf(HudZone.READOUT);
    this.hudLayoutRaw = this.settings.hudLayout;
  }

  /** 保存串行化（与 Settings 页同款）：连点只落最后一次快照 */
  private persist(): void {
    if (this.ctx === undefined) {
      return;
    }
    this.pendingSave = true;
    if (!this.saving) {
      this.drainSave();
    }
  }

  private async drainSave(): Promise<void> {
    const ctx: common.Context | undefined = this.ctx;
    if (ctx === undefined) {
      this.saving = false;
      this.pendingSave = false;
      return;
    }
    this.saving = true;
    while (this.pendingSave) {
      this.pendingSave = false;
      const ok: boolean = await SettingsStore.save(ctx, this.settings);
      if (!ok) {
        this.saving = false;
        this.pendingSave = false;
        this.message = '保存失败';
        return;
      }
    }
    this.saving = false;
    this.message = '已保存';
  }

  /** 统一写表：编码入 settings 与镜像串，触发画布刷新并持久化 */
  private commitLayout(table: HudLayoutTable, note: string): void {
    const encoded: string = table.encode();
    this.settings.hudLayout = encoded;
    this.hudLayoutRaw = encoded;
    this.order = table.orderOf(HudZone.READOUT);
    this.message = note;
    this.persist();
  }

  /** 顺序写回：withZoneOrder（normalize 收口）→ encode → hud_layout 原文 */
  private writeOrder(next: Array<HudEntry>): void {
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    const rewritten: HudLayoutTable = table.withZoneOrder(HudZone.READOUT, next);
    this.commitLayout(rewritten, '已保存');
  }

  /** 换区用的最小格网计划（换区写表用：可见集 + 固定占格；格距只影响渲染层，写表只读 span） */
  private zonePlan(): HudGridPlan {
    return new HudGridPlan(
      editorVisibleEntries(this.settings.levelEnabled),
      3,
      (_zone: HudZone): number => 56,
      (_entry: HudEntry): number => 48,
      gridSpanOf
    );
  }

  /** 某容器这一帧的格子清单（顺序已按格子解析，跨组撞格会就近让位） */
  private gridItemsOf(zone: HudZone): Array<HudGridItem> {
    return HudLayoutTable.decode(this.settings.hudLayout).gridItems(zone, this.zonePlan());
  }

  private layoutLabel(entry: HudEntry): string {
    const item: HudItem | undefined = entry.item;
    if (item !== undefined) {
      return HudItems.label(item);
    }
    const pill: CamPill | undefined = entry.pill;
    return pill === undefined ? entry.id : CamPills.label(pill);
  }

  /**
   * 换区（上游 HudLayoutEditor 跨五容器拖拽的表驱动 OHOS 面，用户 2026-11-02 裁决实现）：
   * 条目按 hudZoneAll 顺序循环到下一容器并追加到该容器末尾——`moveEntryTo` 纯层负责
   * 归一化/去重/格子书写，本页不手写串拼接；完整拖拽手感与真机视觉验收留真机。
   */
  private onMoveZone(entry: HudEntry): void {
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    const zones: Array<HudZone> = hudZoneAll();
    const current: HudZone = table.sourceZoneOf(entry);
    const at: number = zones.indexOf(current);
    const next: HudZone = zones[(at + 1 + zones.length) % zones.length];
    const targetLen: number = table.orderOf(next).length;
    const rewritten: HudLayoutTable = table.moveEntryTo(entry, next, targetLen, this.zonePlan());
    this.commitLayout(rewritten, `已移到 ${hudZoneKey(next)} 区`);
  }

  private onMoveUp(index: number): void {
    if (index <= 0 || index >= this.order.length) {
      return;
    }
    const next: Array<HudEntry> = this.order.slice();
    const tmp: HudEntry = next[index - 1];
    next[index - 1] = next[index];
    next[index] = tmp;
    this.writeOrder(next);
  }

  private onMoveDown(index: number): void {
    if (index < 0 || index >= this.order.length - 1) {
      return;
    }
    const next: Array<HudEntry> = this.order.slice();
    const tmp: HudEntry = next[index + 1];
    next[index + 1] = next[index];
    next[index] = tmp;
    this.writeOrder(next);
  }

  /**
   * HDG 批：拖拽落位（长按拾起 → 上下拖 → 释放）。
   * 落点算式走 `HudDragOrder`（纯逻辑，单一真源）；顺序改写仍走 `writeOrder`
   * （`HudLayoutTable.withZoneOrder` 同容器路径），本页不手写任何位运算/串拼接。
   */
  private beginRowDrag(index: number): void {
    this.dragFrom = index;
    this.dragTo = index;
  }

  private updateRowDrag(offsetY: number): void {
    if (this.dragFrom < 0) {
      return;
    }
    this.dragTo = HudDragOrder.targetIndex(this.dragFrom, offsetY,
      this.rowHeightVp > 0 ? this.rowHeightVp : HudTouch.BUTTON_HEIGHT + HudSpace.S,
      this.order.length);
  }

  private finishRowDrag(): void {
    const from: number = this.dragFrom;
    const to: number = this.dragTo;
    this.dragFrom = -1;
    this.dragTo = -1;
    if (!HudDragOrder.changed(from, to)) {
      return; // 没换位：不写盘（免无谓保存与 IO）
    }
    this.writeOrder(HudDragOrder.moveTo(this.order, from, to));
    this.message = `已移到第 ${to + 1} 位`;
  }

  /** 行高实测（onAreaChange 落值；量不到时落价用兜底行高） */
  private onRowArea(area: Area): void {
    const h: number = Number(area.height);
    if (Number.isFinite(h) && h > 0) {
      this.rowHeightVp = h;
    }
  }

  private onToggleVisible(item: HudItem): void {
    this.settings.hudItems = HudItems.toggle(this.settings.hudItems, item);
    this.persist();
  }

  /** 恢复默认：整表回默认（顺序 + 整页细网格 + 顶部动作 + 底栏旋转一并复位） */
  private onResetOrder(): void {
    const table: HudLayoutTable = HudLayoutTable.default();
    this.commitLayout(table, '已恢复默认');
  }

  /** 行渲染只认 READOUT 里 item 可解析的条目（越界 ordinal 的坏条目由 normalize 丢弃，防御渲染） */
  private rowLabel(entry: HudEntry): string {
    const item: HudItem | undefined = entry.item;
    return item === undefined ? entry.id : HudItems.label(item);
  }

  // ================================================================== 整页 GCD 细网格（布局编辑）

  private fineTable(): HudLayoutTable {
    return HudLayoutTable.decode(this.hudLayoutRaw);
  }

  private fineLensEntry(): HudEntry {
    return HudEntry.ofPill(CamPill.LENS);
  }

  private fineLensId(): string {
    return HudEntry.ofPill(CamPill.LENS).id;
  }

  private fineTallScreen(): boolean {
    return Math.min(this.stageW, this.stageH) >= 600;
  }

  private fineCellVp(): number {
    return finePageCellPx(this.fineTallScreen(), 1);
  }

  private fineOrigin(): HudPointPx {
    return finePageGridOriginPx(this.stageW, this.stageH, 8, this.fineCellVp());
  }

  private fineBox(): GridBox {
    const origin: HudPointPx = this.fineOrigin();
    return finePageGridBoxOf(this.stageW, this.stageH, this.fineCellVp(), origin.x, origin.y);
  }

  private fineVisibleIds(): Set<string> {
    return editorVisibleEntries(this.settings.levelEnabled);
  }

  private fineShowLens(table: HudLayoutTable): boolean {
    return table.pageCellOf(this.fineLensEntry()) === undefined;
  }

  private fineDefaultCells(): Map<string, HudPageCell> {
    return defaultFinePageCellsOf(this.fineVisibleIds(), this.fineBox(), this.fineTallScreen(),
      true, false, 5);
  }

  private fineEffectiveCells(): Map<string, HudPageCell> {
    return effectiveFinePageCells(this.fineTable(), this.fineDefaultCells(),
      this.fineVisibleIds(), this.fineBox(), this.fineTallScreen());
  }

  private fineTopCells(): Map<string, HudPageCell> {
    return effectiveTopActionCells(this.fineTable(), this.fineBox(), true, this.fineTallScreen());
  }

  private fineDockCell(): HudPageCell {
    const table: HudLayoutTable = this.fineTable();
    return effectiveDockFineCell(table, this.fineBox(), this.fineShowLens(table), this.fineTallScreen());
  }

  private fineDockSpan(): GridSpan {
    const table: HudLayoutTable = this.fineTable();
    return fineDockSpanOf(this.fineShowLens(table), table.dockRotationDeg, this.fineTallScreen());
  }

  private fineDockRot(): number {
    return this.fineTable().dockRotationDeg;
  }

  private fineDockVertical(): boolean {
    const rot: number = this.fineDockRot();
    return rot === 90 || rot === 270;
  }

  private fineActionLabel(action: HudTopAction): string {
    if (action === HudTopAction.SKILL) {
      return '选择技';
    }
    if (action === HudTopAction.STANCE) {
      return 'AI站位';
    }
    if (action === HudTopAction.MARKER) {
      return '站位线';
    }
    return '分屏';
  }

  private fineEntryTiles(): Array<FineTile> {
    const out: Array<FineTile> = [];
    const tall: boolean = this.fineTallScreen();
    const eff: Map<string, HudPageCell> = this.fineEffectiveCells();
    eff.forEach((cell: HudPageCell, id: string): void => {
      const entry: HudEntry | undefined = HudEntry.fromId(id);
      if (entry === undefined) {
        return;
      }
      out.push(new FineTile(entry, cell, finePageSpanOf(entry, tall), this.layoutLabel(entry)));
    });
    return out;
  }

  private fineActionTiles(): Array<FineActionTile> {
    const out: Array<FineActionTile> = [];
    const tall: boolean = this.fineTallScreen();
    const cells: Map<string, HudPageCell> = this.fineTopCells();
    const span: GridSpan = fineTopActionSpan(tall);
    for (const action of HUD_TOP_ACTIONS) {
      const key: string = hudTopActionKey(action);
      const cell: HudPageCell | undefined = cells.get(key);
      if (cell !== undefined) {
        out.push(new FineActionTile(action, key, cell, span, this.fineActionLabel(action)));
      }
    }
    return out;
  }

  private fineDockRect(): HudRectPx {
    const table: HudLayoutTable = this.fineTable();
    const tall: boolean = this.fineTallScreen();
    const cellVp: number = this.fineCellVp();
    const origin: HudPointPx = this.fineOrigin();
    const box: GridBox = this.fineBox();
    const showLens: boolean = this.fineShowLens(table);
    const cell: HudPageCell = effectiveDockFineCell(table, box, showLens, tall);
    const span: GridSpan = fineDockSpanOf(showLens, table.dockRotationDeg, tall);
    const off: HudPointPx = finePageCellOffsetPx(cell, cellVp, origin);
    return new HudRectPx(off.x, off.y, off.x + span.cols * cellVp, off.y + span.rows * cellVp);
  }

  private fineDockPosX(): number {
    const rect: HudRectPx = this.fineDockRect();
    return rect.left + (this.dragKind === 'dock' ? this.dragDx : 0);
  }

  private fineDockPosY(): number {
    const rect: HudRectPx = this.fineDockRect();
    return rect.top + (this.dragKind === 'dock' ? this.dragDy : 0);
  }

  private fineDockW(): number {
    return Math.max(24, this.fineDockRect().width - 2);
  }

  private fineDockH(): number {
    return Math.max(24, this.fineDockRect().height - 2);
  }

  private fineFixedX(): number {
    const o: HudPointPx = this.fineOrigin();
    const cell: HudPageCell = fixedSettingsCellOf(this.fineBox(), this.fineTallScreen());
    return o.x + cell.col * this.fineCellVp();
  }

  private fineFixedY(): number {
    const o: HudPointPx = this.fineOrigin();
    const cell: HudPageCell = fixedSettingsCellOf(this.fineBox(), this.fineTallScreen());
    return o.y + cell.row * this.fineCellVp();
  }

  private fineFixedSize(): number {
    return fineTopActionSpan(this.fineTallScreen()).cols * this.fineCellVp() - 2;
  }

  private fineTileX(tile: FineTile): number {
    const o: HudPointPx = this.fineOrigin();
    let x: number = o.x + tile.cell.col * this.fineCellVp();
    if (this.dragKind === 'entry' && this.dragKey === tile.entry.id) {
      x += this.dragDx;
    }
    return x;
  }

  private fineTileY(tile: FineTile): number {
    const o: HudPointPx = this.fineOrigin();
    let y: number = o.y + tile.cell.row * this.fineCellVp();
    if (this.dragKind === 'entry' && this.dragKey === tile.entry.id) {
      y += this.dragDy;
    }
    return y;
  }

  private fineTileW(tile: FineTile): number {
    return Math.max(16, tile.span.cols * this.fineCellVp() - 2);
  }

  private fineTileH(tile: FineTile): number {
    return Math.max(16, tile.span.rows * this.fineCellVp() - 2);
  }

  private fineTileDragging(tile: FineTile): boolean {
    return this.dragKind === 'entry' && this.dragKey === tile.entry.id;
  }

  private fineActionX(tile: FineActionTile): number {
    const o: HudPointPx = this.fineOrigin();
    let x: number = o.x + tile.cell.col * this.fineCellVp();
    if (this.dragKind === 'top' && this.dragKey === tile.key) {
      x += this.dragDx;
    }
    return x;
  }

  private fineActionY(tile: FineActionTile): number {
    const o: HudPointPx = this.fineOrigin();
    let y: number = o.y + tile.cell.row * this.fineCellVp();
    if (this.dragKind === 'top' && this.dragKey === tile.key) {
      y += this.dragDy;
    }
    return y;
  }

  private fineActionSize(tile: FineActionTile): number {
    return Math.max(16, tile.span.cols * this.fineCellVp() - 2);
  }

  private fineActionDragging(tile: FineActionTile): boolean {
    return this.dragKind === 'top' && this.dragKey === tile.key;
  }

  private fineVLines(): Array<FineLine> {
    const out: Array<FineLine> = [];
    const box: GridBox = this.fineBox();
    const o: HudPointPx = this.fineOrigin();
    const cellVp: number = this.fineCellVp();
    const len: number = box.rows * cellVp;
    for (let c = 0; c <= box.cols; c++) {
      const major: boolean = c % FINE_GRID_MAJOR_STEP_CELLS === 0;
      out.push(new FineLine(`v_${c}_${this.stageW}_${this.stageH}_${major ? 1 : 0}`,
        o.x + c * cellVp, o.y, 1, len, major));
    }
    return out;
  }

  private fineHLines(): Array<FineLine> {
    const out: Array<FineLine> = [];
    const box: GridBox = this.fineBox();
    const o: HudPointPx = this.fineOrigin();
    const cellVp: number = this.fineCellVp();
    const len: number = box.cols * cellVp;
    for (let r = 0; r <= box.rows; r++) {
      const major: boolean = r % FINE_GRID_MAJOR_STEP_CELLS === 0;
      out.push(new FineLine(`h_${r}_${this.stageW}_${this.stageH}_${major ? 1 : 0}`,
        o.x, o.y + r * cellVp, len, 1, major));
    }
    return out;
  }

  private fineRotateSize(): number {
    return Math.max(24, this.fineCellVp() * 3);
  }

  private fineRotateButtonPos(): HudPointPx {
    const cellVp: number = this.fineCellVp();
    const tall: boolean = this.fineTallScreen();
    const origin: HudPointPx = this.fineOrigin();
    const box: GridBox = this.fineBox();
    const table: HudLayoutTable = this.fineTable();
    const showLens: boolean = this.fineShowLens(table);
    const dockCell: HudPageCell = effectiveDockFineCell(table, box, showLens, tall);
    const dockSpan: GridSpan = fineDockSpanOf(showLens, table.dockRotationDeg, tall);
    const dockOff: HudPointPx = finePageCellOffsetPx(dockCell, cellVp, origin);
    const dockRect: HudRectPx = new HudRectPx(dockOff.x, dockOff.y,
      dockOff.x + dockSpan.cols * cellVp, dockOff.y + dockSpan.rows * cellVp);
    const obstacles: Array<HudRectPx> = [];
    const lensId: string = this.fineLensId();
    this.fineEffectiveCells().forEach((cell: HudPageCell, id: string): void => {
      if (id === lensId && showLens) {
        return;
      }
      const entry: HudEntry | undefined = HudEntry.fromId(id);
      if (entry === undefined) {
        return;
      }
      const span: GridSpan = finePageSpanOf(entry, tall);
      const off: HudPointPx = finePageCellOffsetPx(cell, cellVp, origin);
      obstacles.push(new HudRectPx(off.x, off.y, off.x + span.cols * cellVp, off.y + span.rows * cellVp));
    });
    const topSpan: GridSpan = fineTopActionSpan(tall);
    this.fineTopCells().forEach((cell: HudPageCell, _key: string): void => {
      const off: HudPointPx = finePageCellOffsetPx(cell, cellVp, origin);
      obstacles.push(new HudRectPx(off.x, off.y, off.x + topSpan.cols * cellVp, off.y + topSpan.rows * cellVp));
    });
    const setCell: HudPageCell = fixedSettingsCellOf(box, tall);
    const setOff: HudPointPx = finePageCellOffsetPx(setCell, cellVp, origin);
    obstacles.push(new HudRectPx(setOff.x, setOff.y, setOff.x + topSpan.cols * cellVp,
      setOff.y + topSpan.rows * cellVp));
    const edgePad: number = Math.max(8, origin.x, tall ? 16 : 12);
    return resolveDockRotateButtonOffsetPx(dockRect, obstacles, this.stageW, this.stageH,
      this.fineRotateSize(), 8, edgePad, 4, cellVp);
  }

  private showDockRotate(): void {
    this.dockRotateVisible = true;
    if (this.dockRotateTimer >= 0) {
      clearTimeout(this.dockRotateTimer);
    }
    this.dockRotateTimer = setTimeout((): void => {
      this.dockRotateVisible = false;
      this.dockRotateTimer = -1;
    }, 3000);
  }

  // ------------------------------------------------------------------ 细网格拖拽状态机

  private beginEntryDrag(tile: FineTile): void {
    this.dragKind = 'entry';
    this.dragKey = tile.entry.id;
    this.dragStartX = this.fineTileX(tile);
    this.dragStartY = this.fineTileY(tile);
    this.dragW = tile.span.cols * this.fineCellVp();
    this.dragH = tile.span.rows * this.fineCellVp();
    this.dragDx = 0;
    this.dragDy = 0;
    this.lensMagnetActive = false;
    this.previewActive = false;
    this.dropCell = tile.cell;
    if (tile.entry.id === this.fineLensId()) {
      this.dragStartLensLeft = this.dragStartX;
      this.dragStartLensTop = this.dragStartY;
    }
  }

  private beginTopDrag(tile: FineActionTile): void {
    this.dragKind = 'top';
    this.dragKey = tile.key;
    this.dragStartX = this.fineActionX(tile);
    this.dragStartY = this.fineActionY(tile);
    this.dragW = tile.span.cols * this.fineCellVp();
    this.dragH = tile.span.rows * this.fineCellVp();
    this.dragDx = 0;
    this.dragDy = 0;
    this.lensMagnetActive = false;
    this.previewActive = false;
    this.dropCell = tile.cell;
  }

  private beginDockDrag(): void {
    const rect: HudRectPx = this.fineDockRect();
    const span: GridSpan = this.fineDockSpan();
    const cellVp: number = this.fineCellVp();
    this.dragKind = 'dock';
    this.dragKey = 'dock';
    this.dragStartX = rect.left;
    this.dragStartY = rect.top;
    this.dragW = span.cols * cellVp;
    this.dragH = span.rows * cellVp;
    this.dragDx = 0;
    this.dragDy = 0;
    this.lensMagnetActive = false;
    this.previewActive = false;
    this.dropCell = this.fineDockCell();
  }

  private beginDockLensDrag(): void {
    if (!this.fineShowLens(this.fineTable())) {
      return;
    }
    this.beginDockDrag();
    this.dragKind = 'dock_lens';
    this.dragKey = this.fineLensId();
    const rect: HudRectPx = this.fineDockRect();
    const rot: number = this.fineDockRot();
    const span: GridSpan = finePageSpanOf(this.fineLensEntry(), this.fineTallScreen());
    const lw: number = span.cols * this.fineCellVp();
    const lh: number = span.rows * this.fineCellVp();
    this.dragW = lw;
    this.dragH = lh;
    this.lensMagnetActive = true;
    // 镜头槽在 Dock 内的近似起点（按旋转方向：0° 右侧、180° 左侧、90° 顶部、270° 底部）
    if (rot === 180) {
      this.dragStartLensLeft = rect.left;
      this.dragStartLensTop = rect.top + (rect.height - lh) / 2;
    } else if (rot === 90) {
      this.dragStartLensLeft = rect.left + (rect.width - lw) / 2;
      this.dragStartLensTop = rect.top;
    } else if (rot === 270) {
      this.dragStartLensLeft = rect.left + (rect.width - lw) / 2;
      this.dragStartLensTop = rect.bottom - lh;
    } else {
      this.dragStartLensLeft = rect.right - lw;
      this.dragStartLensTop = rect.top + (rect.height - lh) / 2;
    }
  }

  private updateFineDrag(offsetX: number, offsetY: number): void {
    if (this.dragKind === '') {
      return;
    }
    this.dragDx = offsetX;
    this.dragDy = offsetY;
    const origin: HudPointPx = this.fineOrigin();
    const cellVp: number = this.fineCellVp();
    const tall: boolean = this.fineTallScreen();
    const box: GridBox = this.fineBox();
    const table: HudLayoutTable = this.fineTable();
    const showLens: boolean = this.fineShowLens(table);
    const effCells: Map<string, HudPageCell> = this.fineEffectiveCells();
    const topCells: Map<string, HudPageCell> = this.fineTopCells();
    const reserved: Set<string> = fineSettingsReservedCells(box, tall);
    const dockRect: HudRectPx = this.fineDockRect();
    const dockCell: HudPageCell = this.fineDockCell();
    const dockSpan: GridSpan = this.fineDockSpan();

    if (this.dragKind === 'top') {
      const action: HudTopAction | undefined = hudTopActionFromKey(this.dragKey);
      if (action === undefined) {
        this.previewActive = false;
        return;
      }
      const span: GridSpan = fineTopActionSpan(tall);
      const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, dockCell, dockSpan,
        reserved, '', this.dragKey, false, tall);
      const wanted: HudPageCell = fineNearestCellForTopLeftPx(
        this.dragStartX + offsetX, this.dragStartY + offsetY, origin.x, origin.y, cellVp);
      const landed: HudPageCell = fineBlockDropOf(wanted, span, occupied, box);
      this.dropCell = landed;
      const off: HudPointPx = finePageCellOffsetPx(landed, cellVp, origin);
      this.previewActive = true;
      this.previewX = off.x;
      this.previewY = off.y;
      this.previewW = span.cols * cellVp;
      this.previewH = span.rows * cellVp;
      return;
    }
    if (this.dragKind === 'dock') {
      const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, undefined, undefined,
        reserved, '', '', true, tall);
      const wanted: HudPageCell = fineNearestCellForTopLeftPx(
        this.dragStartX + offsetX, this.dragStartY + offsetY, origin.x, origin.y, cellVp);
      const landed: HudPageCell = fineBlockDropOf(wanted, dockSpan, occupied, box);
      this.dropCell = landed;
      const off: HudPointPx = finePageCellOffsetPx(landed, cellVp, origin);
      this.previewActive = true;
      this.previewX = off.x;
      this.previewY = off.y;
      this.previewW = dockSpan.cols * cellVp;
      this.previewH = dockSpan.rows * cellVp;
      return;
    }
    if (this.dragKind === 'dock_lens') {
      const lensEntry: HudEntry = this.fineLensEntry();
      const lensSpan: GridSpan = finePageSpanOf(lensEntry, tall);
      const ptrX: number = this.dragStartLensLeft + offsetX + this.dragW / 2;
      const ptrY: number = this.dragStartLensTop + offsetY + this.dragH / 2;
      const magnet: boolean = isLensInDockMagnet(ptrX, ptrY,
        dockRect.left, dockRect.top, dockRect.right, dockRect.bottom, true, 24, 14);
      this.lensMagnetActive = magnet;
      if (magnet) {
        this.previewActive = false;
        return;
      }
      const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, dockCell, dockSpan,
        reserved, lensEntry.id, '', false, tall);
      const wanted: HudPageCell = fineNearestCellForTopLeftPx(
        this.dragStartLensLeft + offsetX, this.dragStartLensTop + offsetY, origin.x, origin.y, cellVp);
      const landed: HudPageCell = fineBlockDropOf(wanted, lensSpan, occupied, box);
      this.dropCell = landed;
      const off: HudPointPx = finePageCellOffsetPx(landed, cellVp, origin);
      this.previewActive = true;
      this.previewX = off.x;
      this.previewY = off.y;
      this.previewW = lensSpan.cols * cellVp;
      this.previewH = lensSpan.rows * cellVp;
      return;
    }
    // entry
    const entry: HudEntry | undefined = HudEntry.fromId(this.dragKey);
    if (entry === undefined) {
      this.previewActive = false;
      return;
    }
    const span: GridSpan = finePageSpanOf(entry, tall);
    const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, dockCell, dockSpan,
      reserved, entry.id, '', false, tall);
    if (entry.id === this.fineLensId()) {
      const cx: number = this.dragStartX + offsetX + this.dragW / 2;
      const cy: number = this.dragStartY + offsetY + this.dragH / 2;
      const magnet: boolean = isLensInDockMagnet(cx, cy,
        dockRect.left, dockRect.top, dockRect.right, dockRect.bottom, false, 24, 14);
      this.lensMagnetActive = magnet;
      if (magnet) {
        this.dropCell = HudPageCell.DEFAULT;
        const dockOff: HudPointPx = finePageCellOffsetPx(dockCell, cellVp, origin);
        this.previewActive = true;
        this.previewX = dockOff.x;
        this.previewY = dockOff.y;
        this.previewW = dockSpan.cols * cellVp;
        this.previewH = dockSpan.rows * cellVp;
        return;
      }
    }
    const wanted: HudPageCell = fineNearestCellForTopLeftPx(
      this.dragStartX + offsetX, this.dragStartY + offsetY, origin.x, origin.y, cellVp);
    const landed: HudPageCell = fineBlockDropOf(wanted, span, occupied, box);
    this.dropCell = landed;
    const off: HudPointPx = finePageCellOffsetPx(landed, cellVp, origin);
    this.previewActive = true;
    this.previewX = off.x;
    this.previewY = off.y;
    this.previewW = span.cols * cellVp;
    this.previewH = span.rows * cellVp;
  }

  private endFineDrag(): void {
    const kind: string = this.dragKind;
    const key: string = this.dragKey;
    const wasMagnet: boolean = this.lensMagnetActive;
    const drop: HudPageCell = this.dropCell;
    this.dragKind = '';
    this.dragKey = '';
    this.dragDx = 0;
    this.dragDy = 0;
    this.lensMagnetActive = false;
    this.previewActive = false;
    if (kind === '') {
      return;
    }
    const tall: boolean = this.fineTallScreen();
    const box: GridBox = this.fineBox();
    const table: HudLayoutTable = this.fineTable();
    const lensEntry: HudEntry = this.fineLensEntry();
    const showLens: boolean = this.fineShowLens(table);
    const effCells: Map<string, HudPageCell> = this.fineEffectiveCells();
    const topCells: Map<string, HudPageCell> = this.fineTopCells();
    const reserved: Set<string> = fineSettingsReservedCells(box, tall);
    if (kind === 'top') {
      const action: HudTopAction | undefined = hudTopActionFromKey(key);
      if (action === undefined) {
        return;
      }
      const defaults: Map<string, HudPageCell> = defaultTopActionCellsOf(box, true, tall);
      const defCell: HudPageCell | undefined = defaults.get(key);
      const target: HudPageCell = defCell !== undefined && defCell.equals(drop) ? HudPageCell.DEFAULT : drop;
      const rewritten: HudLayoutTable = table.withTopActionCell(action, target);
      this.commitLayout(rewritten, `顶部按钮已落 (${drop.col},${drop.row})`);
      return;
    }
    if (kind === 'dock') {
      const defDock: HudPageCell = defaultDockFineCellOf(box, showLens, table.dockRotationDeg, tall);
      const target: HudPageCell = defDock.equals(drop) ? HudPageCell.DEFAULT : drop;
      const rewritten: HudLayoutTable = table.withDockPageCell(target);
      this.commitLayout(rewritten, `底栏已落 (${drop.col},${drop.row})`);
      this.showDockRotate();
      return;
    }
    if (kind === 'dock_lens') {
      if (wasMagnet) {
        return; // 仍在磁吸区，留在底栏
      }
      const rewritten: HudLayoutTable = table.withPageCell(lensEntry, drop);
      this.commitLayout(rewritten, `镜头已移出底栏 (${drop.col},${drop.row})`);
      return;
    }
    // entry
    const entry: HudEntry | undefined = HudEntry.fromId(key);
    if (entry === undefined) {
      return;
    }
    if (entry.id === lensEntry.id && wasMagnet) {
      const attached: HudLayoutTable = table.withPageCell(lensEntry, HudPageCell.DEFAULT);
      const newSpan: GridSpan = fineDockSpanOf(true, attached.dockRotationDeg, tall);
      const wantDock: HudPageCell = effectiveDockFineCell(attached, box, true, tall);
      const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, undefined, undefined,
        reserved, lensEntry.id, '', true, tall);
      const safeDock: HudPageCell = fineBlockDropOf(wantDock, newSpan, occupied, box);
      const defDock: HudPageCell = defaultDockFineCellOf(box, true, attached.dockRotationDeg, tall);
      const targetDock: HudPageCell = safeDock.equals(defDock) ? HudPageCell.DEFAULT : safeDock;
      const rewritten: HudLayoutTable = attached.withDockPageCell(targetDock);
      this.commitLayout(rewritten, '镜头已吸附回底栏');
      return;
    }
    const defaults: Map<string, HudPageCell> = this.fineDefaultCells();
    const defCell: HudPageCell | undefined = defaults.get(entry.id);
    const target: HudPageCell = defCell !== undefined && defCell.equals(drop) ? HudPageCell.DEFAULT : drop;
    const rewritten: HudLayoutTable = table.withPageCell(entry, target);
    this.commitLayout(rewritten, `已放置 (${drop.col},${drop.row})`);
  }

  private onRotateDock(): void {
    const table: HudLayoutTable = this.fineTable();
    const tall: boolean = this.fineTallScreen();
    const cellVp: number = this.fineCellVp();
    const origin: HudPointPx = this.fineOrigin();
    const box: GridBox = this.fineBox();
    const showLens: boolean = this.fineShowLens(table);
    const oldCell: HudPageCell = effectiveDockFineCell(table, box, showLens, tall);
    const oldSpan: GridSpan = fineDockSpanOf(showLens, table.dockRotationDeg, tall);
    const oldOff: HudPointPx = finePageCellOffsetPx(oldCell, cellVp, origin);
    const centerX: number = oldOff.x + oldSpan.cols * cellVp / 2;
    const centerY: number = oldOff.y + oldSpan.rows * cellVp / 2;
    const rotated: HudLayoutTable = table.rotateDockCcw90();
    const newSpan: GridSpan = fineDockSpanOf(showLens, rotated.dockRotationDeg, tall);
    const newLeft: number = centerX - newSpan.cols * cellVp / 2;
    const newTop: number = centerY - newSpan.rows * cellVp / 2;
    const wanted: HudPageCell = fineNearestCellForTopLeftPx(newLeft, newTop, origin.x, origin.y, cellVp);
    const effCells: Map<string, HudPageCell> = this.fineEffectiveCells();
    const topCells: Map<string, HudPageCell> = this.fineTopCells();
    const reserved: Set<string> = fineSettingsReservedCells(box, tall);
    const occupied: Set<string> = fineOccupiedPageCells(effCells, topCells, undefined, undefined,
      reserved, '', '', true, tall);
    const landed: HudPageCell = fineBlockDropOf(wanted, newSpan, occupied, box);
    const defDock: HudPageCell = defaultDockFineCellOf(box, showLens, rotated.dockRotationDeg, tall);
    const target: HudPageCell = landed.equals(defDock) ? HudPageCell.DEFAULT : landed;
    const rewritten: HudLayoutTable = rotated.withDockPageCell(target);
    this.commitLayout(rewritten, `底栏已旋转到 ${rewritten.dockRotationDeg}°`);
    this.showDockRotate();
  }

  // ------------------------------------------------------------------ 细网格画布 Builder

  @Builder
  dockSlotThumbH() {
    Stack({ alignContent: Alignment.Center }) {
      Text('图')
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.TEXT_SECONDARY)
    }
    .layoutWeight(1)
    .height('100%')
    .backgroundColor('#14FFFFFF')
    .borderRadius(6)
  }

  @Builder
  dockSlotShutterH() {
    Stack({ alignContent: Alignment.Center }) {
      Column()
        .width(18)
        .height(18)
        .borderRadius(9)
        .backgroundColor('#E5484D')
    }
    .layoutWeight(1)
    .height('100%')
    .backgroundColor('#14FFFFFF')
    .borderRadius(6)
  }

  @Builder
  dockSlotLensH() {
    Stack({ alignContent: Alignment.Center }) {
      Text('镜头')
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.ACCENT)
        .maxLines(1)
    }
    .layoutWeight(1)
    .height('100%')
    .backgroundColor('#220A59F7')
    .borderRadius(6)
    .onClick((): void => {
      this.showDockRotate();
    })
    .priorityGesture(
      PanGesture({ fingers: 1, distance: 3 })
        .onActionStart((): void => {
          this.beginDockLensDrag();
        })
        .onActionUpdate((e: GestureEvent): void => {
          this.updateFineDrag(e.offsetX, e.offsetY);
        })
        .onActionEnd((): void => {
          this.endFineDrag();
        })
    )
  }

  @Builder
  dockSlotThumbV() {
    Stack({ alignContent: Alignment.Center }) {
      Text('图')
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.TEXT_SECONDARY)
    }
    .width('100%')
    .layoutWeight(1)
    .backgroundColor('#14FFFFFF')
    .borderRadius(6)
  }

  @Builder
  dockSlotShutterV() {
    Stack({ alignContent: Alignment.Center }) {
      Column()
        .width(18)
        .height(18)
        .borderRadius(9)
        .backgroundColor('#E5484D')
    }
    .width('100%')
    .layoutWeight(1)
    .backgroundColor('#14FFFFFF')
    .borderRadius(6)
  }

  @Builder
  dockSlotLensV() {
    Stack({ alignContent: Alignment.Center }) {
      Text('镜头')
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.ACCENT)
        .maxLines(1)
    }
    .width('100%')
    .layoutWeight(1)
    .backgroundColor('#220A59F7')
    .borderRadius(6)
    .onClick((): void => {
      this.showDockRotate();
    })
    .priorityGesture(
      PanGesture({ fingers: 1, distance: 3 })
        .onActionStart((): void => {
          this.beginDockLensDrag();
        })
        .onActionUpdate((e: GestureEvent): void => {
          this.updateFineDrag(e.offsetX, e.offsetY);
        })
        .onActionEnd((): void => {
          this.endFineDrag();
        })
    )
  }

  @Builder
  dockContent(rot: number, showLens: boolean) {
    if (rot === 90) {
      Column({ space: 4 }) {
        if (showLens) {
          this.dockSlotLensV()
        }
        this.dockSlotShutterV()
        this.dockSlotThumbV()
      }
      .width('100%')
      .height('100%')
      .padding(4)
    } else if (rot === 270) {
      Column({ space: 4 }) {
        this.dockSlotThumbV()
        this.dockSlotShutterV()
        if (showLens) {
          this.dockSlotLensV()
        }
      }
      .width('100%')
      .height('100%')
      .padding(4)
    } else if (rot === 180) {
      Row({ space: 4 }) {
        if (showLens) {
          this.dockSlotLensH()
        }
        this.dockSlotShutterH()
        this.dockSlotThumbH()
      }
      .width('100%')
      .height('100%')
      .padding(4)
    } else {
      Row({ space: 4 }) {
        this.dockSlotThumbH()
        this.dockSlotShutterH()
        if (showLens) {
          this.dockSlotLensH()
        }
      }
      .width('100%')
      .height('100%')
      .padding(4)
    }
  }

  @Builder
  dockTile() {
    Stack({ alignContent: Alignment.Center }) {
      this.dockContent(this.fineDockRot(), this.fineShowLens(this.fineTable()))
    }
    .width(this.fineDockW())
    .height(this.fineDockH())
    .backgroundColor(this.dragKind === 'dock' ? '#330A59F7' : '#18FFFFFF')
    .border({
      width: 1,
      color: this.dragKind === 'dock' || this.dragKind === 'dock_lens' ? HudColor.ACCENT : '#55FFFFFF'
    })
    .borderRadius(18)
    .position({ x: this.fineDockPosX(), y: this.fineDockPosY() })
    .zIndex(this.dragKind === 'dock' || this.dragKind === 'dock_lens' ? 15 : 6)
    .onClick((): void => {
      this.showDockRotate();
    })
    .gesture(
      PanGesture({ fingers: 1, distance: 3 })
        .onActionStart((): void => {
          this.beginDockDrag();
        })
        .onActionUpdate((e: GestureEvent): void => {
          this.updateFineDrag(e.offsetX, e.offsetY);
        })
        .onActionEnd((): void => {
          this.endFineDrag();
        })
    )
  }

  @Builder
  fineGridCanvas() {
    Stack({ alignContent: Alignment.TopStart }) {
      // 细网格线（主网格每 3 格加强）
      ForEach(this.fineVLines(), (ln: FineLine): void => {
        Column()
          .width(ln.w)
          .height(ln.h)
          .backgroundColor(ln.major ? '#38FFFFFF' : '#1AFFFFFF')
          .position({ x: ln.x, y: ln.y })
          .hitTestBehavior(HitTestMode.None)
      }, (ln: FineLine): string => ln.key)
      ForEach(this.fineHLines(), (ln: FineLine): void => {
        Column()
          .width(ln.w)
          .height(ln.h)
          .backgroundColor(ln.major ? '#38FFFFFF' : '#1AFFFFFF')
          .position({ x: ln.x, y: ln.y })
          .hitTestBehavior(HitTestMode.None)
      }, (ln: FineLine): string => ln.key)

      // 拖拽目标预览虚框
      if (this.previewActive) {
        Column()
          .width(this.previewW)
          .height(this.previewH)
          .backgroundColor('#330A59F7')
          .border({ width: 2, color: HudColor.ACCENT })
          .borderRadius(8)
          .position({ x: this.previewX, y: this.previewY })
          .hitTestBehavior(HitTestMode.None)
      }

      // 镜头磁吸提示
      if (this.lensMagnetActive) {
        Text('松手吸附回底栏')
          .fontSize(HudType.LABEL)
          .fontColor(HudColor.TEXT_PRIMARY)
          .padding({ left: 10, right: 10, top: 4, bottom: 4 })
          .backgroundColor(HudColor.ACCENT)
          .borderRadius(12)
          .position({ x: 12, y: 12 })
          .hitTestBehavior(HitTestMode.None)
      }

      // 右上固定设置禁区（不可拖动）
      Column() {
        Text('设置')
          .fontSize(HudType.LABEL)
          .fontColor('#FFFF8A8A')
          .maxLines(1)
        Text('禁区')
          .fontSize(9)
          .fontColor('#B3FF8A8A')
          .maxLines(1)
      }
      .width(this.fineFixedSize())
      .height(this.fineFixedSize())
      .justifyContent(FlexAlign.Center)
      .alignItems(HorizontalAlign.Center)
      .backgroundColor('#33E5484D')
      .border({ width: 1, color: '#99E5484D' })
      .borderRadius(10)
      .position({ x: this.fineFixedX(), y: this.fineFixedY() })
      .hitTestBehavior(HitTestMode.None)

      // 右上 4 颗可编辑顶部动作瓦片
      ForEach(this.fineActionTiles(), (tile: FineActionTile): void => {
        Column() {
          Text(tile.label)
            .fontSize(HudType.LABEL)
            .fontColor(this.fineActionDragging(tile) ? HudColor.ACCENT : HudColor.TEXT_PRIMARY)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .textAlign(TextAlign.Center)
        }
        .width(this.fineActionSize(tile))
        .height(this.fineActionSize(tile))
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .backgroundColor(this.fineActionDragging(tile) ? '#330A59F7' : '#22FFFFFF')
        .border({
          width: 1,
          color: this.fineActionDragging(tile) ? HudColor.ACCENT : '#44FFFFFF'
        })
        .borderRadius(10)
        .position({ x: this.fineActionX(tile), y: this.fineActionY(tile) })
        .zIndex(this.fineActionDragging(tile) ? 20 : 5)
        .gesture(
          PanGesture({ fingers: 1, distance: 3 })
            .onActionStart((): void => {
              this.beginTopDrag(tile);
            })
            .onActionUpdate((e: GestureEvent): void => {
              this.updateFineDrag(e.offsetX, e.offsetY);
            })
            .onActionEnd((): void => {
              this.endFineDrag();
            })
        )
      }, (tile: FineActionTile): string => tile.forKey())

      // 独立细网格控件瓦片
      ForEach(this.fineEntryTiles(), (tile: FineTile): void => {
        Column() {
          Text(tile.label)
            .fontSize(HudType.LABEL)
            .fontColor(this.fineTileDragging(tile) ? HudColor.ACCENT : HudColor.TEXT_PRIMARY)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .textAlign(TextAlign.Center)
            .padding({ left: 2, right: 2 })
        }
        .width(this.fineTileW(tile))
        .height(this.fineTileH(tile))
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .backgroundColor(this.fineTileDragging(tile) ? '#330A59F7' : HudColor.PILL_BG)
        .border({
          width: this.fineTileDragging(tile) ? 1 : 0,
          color: HudColor.ACCENT
        })
        .borderRadius(8)
        .position({ x: this.fineTileX(tile), y: this.fineTileY(tile) })
        .zIndex(this.fineTileDragging(tile) ? 20 : 4)
        .gesture(
          PanGesture({ fingers: 1, distance: 3 })
            .onActionStart((): void => {
              this.beginEntryDrag(tile);
            })
            .onActionUpdate((e: GestureEvent): void => {
              this.updateFineDrag(e.offsetX, e.offsetY);
            })
            .onActionEnd((): void => {
              this.endFineDrag();
            })
        )
      }, (tile: FineTile): string => tile.key())

      // 底栏 Dock 瓦片（可拖动 / 可旋转 / 镜头可拖出）
      this.dockTile()

      // 悬浮旋转按钮（显示 3 秒；自适应避让全页控件与禁区）
      if (this.dockRotateVisible) {
        Stack({ alignContent: Alignment.Center }) {
          Text('↺')
            .fontSize(HudType.VALUE)
            .fontColor(HudColor.TEXT_PRIMARY)
        }
        .width(this.fineRotateSize())
        .height(this.fineRotateSize())
        .borderRadius(this.fineRotateSize() / 2)
        .backgroundColor('#D914171D')
        .border({ width: 1, color: '#57FFFFFF' })
        .position({ x: this.fineRotateButtonPos().x, y: this.fineRotateButtonPos().y })
        .zIndex(30)
        .onClick((): void => {
          this.onRotateDock();
        })
      }
    }
    .width('100%')
    .layoutWeight(1)
    .margin({ top: 4 })
    .backgroundColor('#FF08090C')
    .clip(true)
    .onAreaChange((_old: Area, area: Area): void => {
      const w: number = Number(area.width);
      const h: number = Number(area.height);
      if (Number.isFinite(w) && w > 0 && Math.abs(w - this.stageW) > 0.5) {
        this.stageW = w;
      }
      if (Number.isFinite(h) && h > 0 && Math.abs(h - this.stageH) > 0.5) {
        this.stageH = h;
      }
    })
  }

  build() {
    Column({ space: HudSpace.XS }) {
      Row({ space: HudSpace.M }) {
        Button('返回')
          .fontSize(HudType.VALUE)
          .fontColor(HudColor.TEXT_PRIMARY)
          .height(HudTouch.BUTTON_HEIGHT)
          .borderRadius(HudShape.PILL_RADIUS)
          .backgroundColor(HudColor.PILL_BG)
          .padding({ left: 14, right: 14 })
          .onClick((): void => {
            this.getUIContext().getRouter().back();
          })
        Text('自定义取景读数')
          .fontSize(HudType.TITLE)
          .fontWeight(FontWeight.Medium)
          .fontColor(HudColor.TEXT_PRIMARY)
          .layoutWeight(1)
      }
      .width('100%')
      .padding({ left: HudSpace.L, right: HudSpace.L, top: HudSpace.M })

      Text(this.message)
        .fontSize(HudType.LABEL)
        .fontColor(this.message.indexOf('失败') >= 0 ? HudColor.DANGER : HudColor.WARN)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .width('100%')
        .height(20)
        .padding({ left: HudSpace.L, right: HudSpace.L })

      if (this.loading) {
        Column() {
          LoadingProgress()
            .width(32)
            .height(32)
        }
        .layoutWeight(1)
        .width('100%')
        .justifyContent(FlexAlign.Center)
      } else {
        Column({ space: HudSpace.S }) {
          Row({ space: HudSpace.S }) {
            Button(this.layoutMode ? '顺序编辑' : '布局编辑')
              .fontSize(HudType.VALUE)
              .fontColor(HudColor.TEXT_PRIMARY)
              .height(HudTouch.BUTTON_HEIGHT)
              .borderRadius(HudShape.PILL_RADIUS)
              .backgroundColor(HudColor.PILL_BG)
              .padding({ left: 14, right: 14 })
              .onClick((): void => {
                this.layoutMode = !this.layoutMode;
              })
            Text(this.layoutMode
              ? '拖拽瓦片自由摆放：细网格吸附、自动避让禁区；点底栏展开旋转钮；镜头可拖入/拖出底栏。'
              : '顺序自上而下对应取景页读数条从左到右、从上到下；长按 ≡ 拖动或点 ↑/↓ 调整。')
              .fontSize(HudType.LABEL)
              .fontColor(HudColor.TEXT_TERTIARY)
              .layoutWeight(1)
          }
          .width('100%')
          if (this.layoutMode) {
            this.fineGridCanvas()
          } else {
            Text('顺序自上而下对应取景页读数条从左到右、从上到下；长按 ≡ 拖动或点 ↑/↓ 调整。关掉显示的读数保留位置，重新打开回到原位。')
              .fontSize(HudType.LABEL)
              .fontColor(HudColor.TEXT_TERTIARY)
              .width('100%')
            List({ space: HudSpace.S }) {
              ForEach(this.order, (entry: HudEntry, index: number): void => {
                ListItem() {
                  Row({ space: HudSpace.S }) {
                    // HDG 批：长按拾起拖拽把手（≡）——与 ↑/↓ 按钮并存，两种操作都可
                    Text('≡')
                      .fontSize(HudType.VALUE)
                      .fontColor(this.dragFrom === index ? HudColor.ACCENT : HudColor.TEXT_TERTIARY)
                      .width(24)
                      .textAlign(TextAlign.Center)
                      .accessibilityText('长按拖动调整顺序')
                      .gesture(
                        LongPressGesture({ repeat: false, duration: 400 })
                          .onAction((): void => {
                            this.beginRowDrag(index);
                          })
                      )
                    Text(this.rowLabel(entry))
                      .fontSize(HudType.VALUE)
                      .fontColor(HudColor.TEXT_PRIMARY)
                      .layoutWeight(1)
                    Button('↑')
                      .fontSize(HudType.VALUE)
                      .fontColor(HudColor.TEXT_SECONDARY)
                      .height(HudTouch.BUTTON_HEIGHT)
                      .width(HudTouch.BUTTON_HEIGHT)
                      .borderRadius(HudShape.PILL_RADIUS)
                      .backgroundColor(HudColor.PILL_BG)
                      .enabled(index > 0)
                      .onClick((): void => {
                        this.onMoveUp(index);
                      })
                    Button('↓')
                      .fontSize(HudType.VALUE)
                      .fontColor(HudColor.TEXT_SECONDARY)
                      .height(HudTouch.BUTTON_HEIGHT)
                      .width(HudTouch.BUTTON_HEIGHT)
                      .borderRadius(HudShape.PILL_RADIUS)
                      .backgroundColor(HudColor.PILL_BG)
                      .enabled(index < this.order.length - 1)
                      .onClick((): void => {
                        this.onMoveDown(index);
                      })
                    Button('⇄')
                      .fontSize(HudType.VALUE)
                      .fontColor(HudColor.TEXT_SECONDARY)
                      .height(HudTouch.BUTTON_HEIGHT)
                      .width(HudTouch.BUTTON_HEIGHT)
                      .borderRadius(HudShape.PILL_RADIUS)
                      .backgroundColor(HudColor.PILL_BG)
                      .accessibilityText('移到下一区')
                      .onClick((): void => {
                        this.onMoveZone(entry);
                      })
                    Toggle({ type: ToggleType.Switch, isOn: this.rowVisible(entry) })
                      .selectedColor(HudColor.ACCENT)
                      .onChange((on: boolean): void => {
                        const item: HudItem | undefined = entry.item;
                        if (item !== undefined && on !== this.rowVisible(entry)) {
                          this.onToggleVisible(item);
                        }
                      })
                  }
                  .width('100%')
                  .padding({ left: HudSpace.L, right: HudSpace.L })
                  .onAreaChange((_o: Area, area: Area): void => {
                    this.onRowArea(area);
                  })
                  // 拖拽跟手：仅当本行是拾起行时吃纵向拖动（其余行不拦触摸）
                  .gesture(
                    PanGesture({ fingers: 1, direction: PanDirection.Vertical, distance: 1 })
                      .onActionUpdate((e: GestureEvent): void => {
                        if (this.dragFrom === index) {
                          this.updateRowDrag(e.offsetY);
                        }
                      })
                      .onActionEnd((): void => {
                        if (this.dragFrom === index) {
                          this.finishRowDrag();
                        }
                      })
                  )
                  .opacity(this.dragFrom >= 0 && this.dragFrom !== index ? 0.6 : 1)
                }
              }, (entry: HudEntry): string => `${entry.id}_${this.order.indexOf(entry)}`)
            }
            .layoutWeight(1)
            .width('100%')
            .scrollBar(BarState.Off)
          }

          Button('恢复默认顺序')
            .fontSize(HudType.VALUE)
            .fontColor(HudColor.TEXT_SECONDARY)
            .height(HudTouch.BUTTON_HEIGHT)
            .borderRadius(HudShape.PILL_RADIUS)
            .backgroundColor(HudColor.PILL_BG)
            .width('100%')
            .margin({ bottom: HudSpace.L })
            .onClick((): void => {
              this.onResetOrder();
            })
        }
        .width('100%')
        .layoutWeight(1)
        .padding({ left: HudSpace.L, right: HudSpace.L })
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(HudColor.BLACK)
  }

  /** 该行是否开着显示（hud_items 掩码；item 解析不出的坏条目按关显示，不可切） */
  private rowVisible(entry: HudEntry): boolean {
    const item: HudItem | undefined = entry.item;
    return item === undefined ? false : HudItems.isOn(this.settings.hudItems, item);
  }
}
