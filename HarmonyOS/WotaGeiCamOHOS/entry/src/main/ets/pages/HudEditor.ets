/**
 * 取景读数编辑页（J3b + 2026-11-25 布局拖拽）：读数条的**顺序/显隐** + 左/右 Dock 与读数块的**占格拖拽**。
 *
 * 2026-11-25 起与上游对齐：三枚网格容器（左 Dock / 右 Dock / 读数块）按 `HudLayoutTable.gridItems`
 * 的格子摆放，控件按类型固定占格（数值胶囊 3×1、文字 2×1、图标 2×2、姿态仪 2×3、音量表 1×3）；
 * 拖动只吸附容器格网，**取消控件间吸附**（目标被占就落最近空格，不交换/不推挤）。
 * 顺序改写与落格仍只经 core/HudLayout 的纯函数（`placeEntryAt` / `withZoneOrder`），本页不手写
 * 位运算或串拼接；每次动作即存（SettingsStore.save 串行化）。
 */
import { common } from '@kit.AbilityKit';
import { CameraSettings, SettingsStore } from '../ui/SettingsStore';
import { CamPill, CamPills, HudItem, HudItems } from '../core/Constants';
import {
  GridCell, HudEntry, HudGridItem, HudGridPlan, HudLayoutTable, HudZone,
  editorVisibleEntries, gridSpanOf, hudZoneAll, hudZoneKey
} from '../core/HudLayout';
import { HudDragOrder } from '../core/HudDragOrder';
import { HudColor, HudShape, HudSpace, HudTouch, HudType } from '../ui/HudTokens';
import { WindowChrome } from '../ui/WindowChrome';

@Entry
@Component
struct HudEditor {
  @State settings: CameraSettings = new CameraSettings();
  /** READOUT 容器的完整顺序（含被隐藏的条目；隐藏只影响渲染，不改变顺序） */
  @State order: Array<HudEntry> = [];
  /** HDG 批：拖拽状态（-1 = 未拖）。按下记起下标，移动时按位移算目标下标，释放落位 */
  @State dragFrom: number = -1;
  @State dragTo: number = -1;
  /** 2026-11-25 布局拖拽：被拖条目 id、来源容器、跟手位移（vp） */
  @State dragEntryId: string = '';
  @State dragZoneKey: string = '';
  @State dragDx: number = 0;
  @State dragDy: number = 0;
  /** true = 布局编辑（按格拖拽）；false = 顺序编辑（原 READOUT 列表） */
  @State layoutMode: boolean = true;
  private rowHeightVp: number = 0;
  @State loading: boolean = true;
  @State message: string = '';
  private saving: boolean = false;
  private pendingSave: boolean = false;
  private ctx: common.Context | undefined = undefined;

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

  /** 从 hud_layout 原文解出 READOUT 顺序（坏串/空串 = 默认表 = HudItem 枚举声明序） */
  private reloadOrder(): void {
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    this.order = table.orderOf(HudZone.READOUT);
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

  /** 顺序写回：withZoneOrder（normalize 收口）→ encode → hud_layout 原文 */
  private writeOrder(next: Array<HudEntry>): void {
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    const rewritten: HudLayoutTable = table.withZoneOrder(HudZone.READOUT, next);
    this.settings.hudLayout = rewritten.encode();
    this.order = rewritten.orderOf(HudZone.READOUT);
    this.persist();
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

  /** 格步进（vp）：100% 档 34vp（Dock）/ 36vp（读数块），与录制页 hudGridRowPitchPx 同一档 */
  private pitchVpOf(zone: HudZone): number {
    return zone === HudZone.READOUT ? 36 : 34;
  }

  private layoutCols(zone: HudZone): number {
    let cols: number = 1;
    for (const item of this.gridItemsOf(zone)) {
      const end: number = item.cell.col + gridSpanOf(item.entry).cols;
      if (end > cols) {
        cols = end;
      }
    }
    return cols;
  }

  private layoutRows(zone: HudZone): number {
    let rows: number = 1;
    for (const item of this.gridItemsOf(zone)) {
      const end: number = item.cell.row + gridSpanOf(item.entry).rows;
      if (end > rows) {
        rows = end;
      }
    }
    return rows;
  }

  private layoutLabel(entry: HudEntry): string {
    const item: HudItem | undefined = entry.item;
    if (item !== undefined) {
      return HudItems.label(item);
    }
    const pill: CamPill | undefined = entry.pill;
    return pill === undefined ? entry.id : CamPills.label(pill);
  }

  /** 松手：按跟手位移换算目标格，写表（取消控件间吸附：被占就就近落空格） */
  private endLayoutDrag(zone: HudZone, entry: HudEntry): void {
    const pitch: number = this.pitchVpOf(zone);
    const items: Array<HudGridItem> = this.gridItemsOf(zone);
    let current: GridCell | undefined = undefined;
    for (const item of items) {
      if (item.entry.id === entry.id) {
        current = item.cell;
        break;
      }
    }
    const dx: number = this.dragDx;
    const dy: number = this.dragDy;
    this.dragEntryId = '';
    this.dragZoneKey = '';
    this.dragDx = 0;
    this.dragDy = 0;
    if (current === undefined) {
      return;
    }
    const col: number = Math.max(0, Math.round((current.col * pitch + dx) / pitch));
    const row: number = Math.max(0, Math.round((current.row * pitch + dy) / pitch));
    const table: HudLayoutTable = HudLayoutTable.decode(this.settings.hudLayout);
    const index: number = table.orderOf(zone).findIndex((e: HudEntry): boolean => e.id === entry.id);
    const rewritten: HudLayoutTable = table.placeEntryAt(
      entry, zone, index < 0 ? 0 : index, new GridCell(col, row), this.zonePlan()
    );
    this.settings.hudLayout = rewritten.encode();
    this.order = rewritten.orderOf(HudZone.READOUT);
    this.persist();
    this.message = `已落 (${col},${row})`;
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
    this.settings.hudLayout = rewritten.encode();
    this.order = rewritten.orderOf(HudZone.READOUT);
    this.persist();
    this.message = `已移到 ${hudZoneKey(next)} 区`;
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

  /** 恢复默认：整表回默认（本侧容器位置/格子本来就是默认值，等价于只重置顺序） */
  private onResetOrder(): void {
    const table: HudLayoutTable = HudLayoutTable.default();
    this.settings.hudLayout = table.encode();
    this.order = table.orderOf(HudZone.READOUT);
    this.persist();
  }

  /** 行渲染只认 READOUT 里 item 可解析的条目（越界 ordinal 的坏条目由 normalize 丢弃，防御渲染） */
  private rowLabel(entry: HudEntry): string {
    const item: HudItem | undefined = entry.item;
    return item === undefined ? entry.id : HudItems.label(item);
  }

  /** 布局编辑卡片：按格子摆放的容器预览；拖动条目改格（只吸附容器格网） */
  @Builder
  layoutCard(zone: HudZone, title: string) {
    Column({ space: 4 }) {
      Text(title)
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.TEXT_SECONDARY)
        .width('100%')
      Scroll() {
        Stack({ alignContent: Alignment.TopStart }) {
          ForEach(this.gridItemsOf(zone), (item: HudGridItem): void => {
            Text(this.layoutLabel(item.entry))
              .fontSize(HudType.LABEL)
              .fontColor(this.dragEntryId === item.entry.id ? HudColor.ACCENT : HudColor.TEXT_PRIMARY)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .textAlign(TextAlign.Center)
              .width(gridSpanOf(item.entry).cols * this.pitchVpOf(zone) - 4)
              .height(gridSpanOf(item.entry).rows * this.pitchVpOf(zone) - 4)
              .backgroundColor(HudColor.PILL_BG)
              .borderRadius(8)
              .border({
                width: this.dragEntryId === item.entry.id ? 1 : 0,
                color: HudColor.ACCENT
              })
              .position({
                x: item.cell.col * this.pitchVpOf(zone) +
                  (this.dragEntryId === item.entry.id ? this.dragDx : 0),
                y: item.cell.row * this.pitchVpOf(zone) +
                  (this.dragEntryId === item.entry.id ? this.dragDy : 0)
              })
              .gesture(
                PanGesture({ fingers: 1, distance: 4 })
                  .onActionStart((): void => {
                    this.dragEntryId = item.entry.id;
                    this.dragZoneKey = hudZoneKey(zone);
                    this.dragDx = 0;
                    this.dragDy = 0;
                  })
                  .onActionUpdate((e: GestureEvent): void => {
                    if (this.dragEntryId === item.entry.id) {
                      this.dragDx = e.offsetX;
                      this.dragDy = e.offsetY;
                    }
                  })
                  .onActionEnd((): void => {
                    if (this.dragEntryId === item.entry.id) {
                      this.endLayoutDrag(zone, item.entry);
                    }
                  })
              )
          }, (item: HudGridItem): string => `${item.entry.id}_${item.cell.token}_${gridSpanOf(item.entry).cols}x${gridSpanOf(item.entry).rows}`)
        }
        .width(this.layoutCols(zone) * this.pitchVpOf(zone) + 4)
        .height(this.layoutRows(zone) * this.pitchVpOf(zone) + 4)
      }
      .scrollable(ScrollDirection.Vertical)
      .scrollBar(BarState.Off)
      .height(150)
      .width('100%')
      .align(Alignment.TopStart)
    }
    .width('100%')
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
              ? '按住条目拖动：只吸附容器格网，控件之间不再互相吸附（目标被占就落最近空格）'
              : '顺序自上而下对应取景页读数条从左到右、从上到下；长按 ≡ 拖动或点 ↑/↓ 调整。')
              .fontSize(HudType.LABEL)
              .fontColor(HudColor.TEXT_TERTIARY)
              .layoutWeight(1)
          }
          .width('100%')
          if (this.layoutMode) {
            Scroll() {
              Column({ space: HudSpace.S }) {
                this.layoutCard(HudZone.LEFT, '左 Dock（参考线 2×2 / 闪光 2×2 / 文字胶囊 2×1）')
                this.layoutCard(HudZone.RIGHT, '右 Dock（姿态仪 2×3 + 音量表 1×3 同格 / 其余 2×1）')
                this.layoutCard(HudZone.READOUT, '读数块（数值胶囊统一 3×1）')
              }
              .width('100%')
            }
            .scrollable(ScrollDirection.Vertical)
            .scrollBar(BarState.Off)
            .layoutWeight(1)
            .width('100%')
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
