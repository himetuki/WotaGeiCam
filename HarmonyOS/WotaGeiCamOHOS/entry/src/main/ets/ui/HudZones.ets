/**
 * 五容器取景 HUD（2026-11-25 对齐上游上游 `ui/HudLayer.kt` + `ui/design/Widgets.kt`）。
 *
 * 取代录制页早期的 T31/T32 固定布局（顶栏两行读数 + 右上单字圆钮 + 底部两行均分胶囊）。
 * 安卓端是「顶栏 TOP / 左竖 Dock LEFT / 右竖 Dock RIGHT / 读数块 READOUT / 底栏 BOTTOM」
 * 五枚可编排容器，条目归属与顺序由 `core/HudLayout.ets` 的 `HudLayoutTable` 给出（持久化串
 * `hud_layout` 两端逐字节同契约）。本文件只负责**形态与容器**，位置由录制页按令牌现算。
 *
 * 数值全部来自安卓源码（出处见每个常量的注释）；不要在这里写机型相关值。
 *
 * ArkUI 约束：自定义组件的 `id` 解析不可依赖 ⇒ 锚点 id 挂在外层 Row 上；条目用 `ForEach`
 * 且**键含内容**（同键不重渲染是 ForEach 的既定语义，值变了必须换键才会重建）。
 */
import { HudColor } from './HudTokens';
import { HudChipModel } from './HudChipModel';
import { WotaStarRingButton } from './HudP1Widgets';

/** 安卓设计令牌的静态子集（`ui/design/Tokens.kt` + `Widgets.kt` WotaChip + `HudLayer.kt` 常量） */
export class Hzt {
  /** `HudEdgePad`：容器距安全区边缘的设计留白（HudLayer.kt:213-218） */
  static readonly EDGE_PAD: number = 8;
  /** 顶栏上边距 `TopTopPad`（HudLayer.kt:220-221） */
  static readonly TOP_TOP_PAD: number = 4;
  /** 顶栏条目间隔 `TopRowGap`（HudLayer.kt:223-224） */
  static readonly TOP_ROW_GAP: number = 6;
  /** 顶栏 SIZE/STORAGE 单段内边距（HudLayer.kt:920-931） */
  static readonly TOP_SEG_PAD_H: number = 8;
  static readonly TOP_SEG_PAD_V: number = 4;
  /** 顶栏元信息壳水平 padding（HudLayer.kt:1275） */
  static readonly TOP_SHELL_PAD_H: number = 2;
  /** 顶栏分隔线 `1×12dp`（HudLayer.kt:1278-1281） */
  static readonly TOP_DIVIDER_H: number = 12;
  /** 顶栏首帧高度兜底 `TopBarSpace`（HudLayer.kt:205-211） */
  static readonly TOP_BAR_FALLBACK: number = 44;
  /** 顶栏右端固定件：图标钮 38dp、间距 6dp、左右 8 / 上 4 / 下 2（HudLayer.kt:1778-1790） */
  static readonly CHROME_ICON: number = 38;
  static readonly CHROME_GAP: number = 6;
  /** 竖 Dock 底板：圆角 14 / 描边 1dp / 内边距 4dp（HudLayer.kt:1501-1553） */
  static readonly BOARD_RADIUS: number = 14;
  static readonly BOARD_PAD: number = 4;
  static readonly BOARD_BORDER: string = '#26FFFFFF';
  /** `WotaColor.hudSolid`：`#BF14120F`（74.9% 暗底） */
  static readonly BOARD_BG: string = '#BF14120F';
  /** 左 Dock 条目间距 4dp；读数块行/列间距 6dp（HudLayer.kt:1308-1309） */
  static readonly DOCK_GAP: number = 4;
  static readonly READOUT_GAP: number = 6;
  /** 读数块容器内边距 `HudBlockPadDp`（HudMetrics.kt:112） */
  static readonly READOUT_PAD: number = 6;
  /** WotaChip：圆角 18、最小高 28、上下内边距 5（Widgets.kt:344-365,439-520） */
  static readonly CHIP_RADIUS: number = 18;
  static readonly CHIP_MIN_H: number = 28;
  static readonly CHIP_PAD_V: number = 5;
  /** WotaChip Dock 档左右 8dp / Standard 档左右 12dp */
  static readonly CHIP_PAD_H_DOCK: number = 8;
  static readonly CHIP_PAD_H_STD: number = 12;
  /** 主文字宽度下限 = 2 个汉字（13sp × 2） */
  static readonly CHIP_MIN_TEXT_W: number = 26;
  static readonly CHIP_SEC_GAP: number = 5;
  /** `WotaType.chip` 13sp/18 Medium；`WotaType.label` 11sp/14 Medium */
  static readonly TYPE_CHIP: number = 13;
  static readonly TYPE_CHIP_LINE: number = 18;
  static readonly TYPE_LABEL: number = 11;
  static readonly TYPE_LABEL_LINE: number = 14;
  static readonly CHIP_TEXT: string = '#DBFFFFFF';
  static readonly CHIP_TEXT_LO: string = '#66FFFFFF';
  /** Chip 常态底 / 选中底 / 选中文字 */
  static readonly CHIP_BG: string = '#0C182431';
  static readonly CHIP_BG_SELECTED: string = '#0A59F7';
  static readonly CHIP_TEXT_SELECTED: string = '#FFFFFFFF';
  static readonly ACCENT: string = '#007DFF';
  /** 能力不足：整体 alpha 0.38（不是改灰） */
  static readonly DISABLED_ALPHA: number = 0.38;
  /** 默认图标钮 38dp / 图标 19dp；REFLINE 图标钮 30dp / 图标 18dp */
  static readonly ICON_BTN: number = 38;
  static readonly ICON_GLYPH: number = 19;
  static readonly REFLINE_BTN: number = 30;
  static readonly REFLINE_GLYPH: number = 18;
  /** 底栏：`2S + R + 2(G + P)`，S=63（`DockSlotSpace`）、R=50、G=12、P=8 */
  static readonly DOCK_SLOT_MIN: number = 63;
  static readonly DOCK_SLOT_GAP: number = 12;
  static readonly DOCK_PAD_H: number = 8;
  static readonly DOCK_PAD_V: number = 5;
  static readonly DOCK_OUTER_PAD_V: number = 6;
  /** 底栏带高首帧兜底 `BottomBarSpace` 72dp；底板宽兜底 `BottomDockWidthFallback` 216dp */
  static readonly DOCK_STRIP_FALLBACK: number = 72;
  static readonly DOCK_WIDTH_FALLBACK: number = 216;
  static readonly DOCK_HEIGHT_FALLBACK: number = 60;
  /** 缩略图 `ThumbBoxSpace` 34dp、圆角 `WotaShape.small` 8dp */
  static readonly THUMB: number = 34;
  static readonly THUMB_RADIUS: number = 8;
  /** 快门（Tokens.kt:306-315）：命中 50 / 外环 46 / 描边 3 / 红点 34 / 停止块 18 圆角 5 */
  static readonly RECORD_HIT: number = 50;
  static readonly RECORD_RING: number = 46;
  static readonly RECORD_STROKE: number = 3;
  static readonly RECORD_DOT: number = 34;
  static readonly RECORD_STOP: number = 18;
  static readonly RECORD_STOP_RADIUS: number = 5;
  static readonly RECORD_RING_STROKE_REC: number = 2;
  /** 底栏伴随条目间距 8dp；上栏/下栏间距 8dp */
  static readonly BAND_GAP: number = 8;
  static readonly DOCK_ROW_GAP: number = 8;
  /** 录制红 / 警告橙 */
  static readonly REC: string = '#E5484D';
  static readonly WARN: string = '#F5A524';
}

// ------------------------------------------------------------------ 图标（Canvas 绘制，不依赖系统符号资源）

/**
 * HUD 图标（19dp 设计盒）。Canvas 坐标以实测宽高为准（px），不依赖 vp/px 换算。
 * kind：refline / flashOff / flashOn / flashAuto / flashTorch / gear / split / gallery
 */
@Component
export struct HudIcon {
  @Prop @Watch('redraw') kind: string = '';
  @Prop @Watch('redraw') color: string = '#FFFFFFFF';
  @Prop glyphSize: number = Hzt.ICON_GLYPH;
  private ctxSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private canvas: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.ctxSettings);

  private redraw(): void {
    this.draw();
  }

  private draw(): void {
    const ctx: CanvasRenderingContext2D = this.canvas;
    const w: number = ctx.width;
    const h: number = ctx.height;
    if (!(w > 0) || !(h > 0)) {
      return;
    }
    ctx.clearRect(0, 0, w, h);
    ctx.strokeStyle = this.color;
    ctx.fillStyle = this.color;
    const cx: number = w / 2;
    const cy: number = h / 2;
    const s: number = Math.min(w, h) / Hzt.ICON_GLYPH;
    if (this.kind === 'refline') {
      // GridOn：圆角方框 + 两竖两横（18dp 盒）
      const half: number = 9 * s;
      const r: number = 2 * s;
      ctx.lineWidth = Math.max(1, 1.5 * s);
      this.roundRectPath(ctx, cx - half, cy - half, half * 2, half * 2, r);
      ctx.stroke();
      ctx.lineWidth = Math.max(1, 1.2 * s);
      for (let i: number = 1; i <= 2; i++) {
        const t: number = -half + (half * 2 * i) / 3;
        ctx.beginPath();
        ctx.moveTo(cx + t, cy - half + 1);
        ctx.lineTo(cx + t, cy + half - 1);
        ctx.stroke();
        ctx.beginPath();
        ctx.moveTo(cx - half + 1, cy + t);
        ctx.lineTo(cx + half - 1, cy + t);
        ctx.stroke();
      }
      return;
    }
    if (this.kind === 'flashOff' || this.kind === 'flashOn' || this.kind === 'flashAuto' ||
      this.kind === 'flashTorch') {
      // 闪电（Material bolt 轮廓的简化多边形，19dp 盒）
      const pts: Array<number> = [10.5, 1.5, 3.5, 11, 8.6, 11, 7.4, 17.5, 15, 7.6, 9.6, 7.6];
      ctx.beginPath();
      ctx.moveTo(cx + (pts[0] - 9.5) * s, cy + (pts[1] - 9.5) * s);
      for (let i: number = 2; i < pts.length; i += 2) {
        ctx.lineTo(cx + (pts[i] - 9.5) * s, cy + (pts[i + 1] - 9.5) * s);
      }
      ctx.closePath();
      if (this.kind === 'flashOff') {
        ctx.lineWidth = Math.max(1, 1.4 * s);
        ctx.stroke();
        ctx.beginPath();
        ctx.moveTo(cx - 6 * s, cy + 6 * s);
        ctx.lineTo(cx + 6 * s, cy - 6 * s);
        ctx.stroke();
        return;
      }
      ctx.fill();
      if (this.kind === 'flashAuto') {
        ctx.font = `${Math.max(8, Math.round(7 * s))}px sans-serif`;
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillText('A', cx + 6 * s, cy + 6 * s);
      }
      return;
    }
    if (this.kind === 'gear') {
      // 8 齿齿轮：短粗齿 + 外环 + 芯（与原 LandGearIcon 同图）
      const r: number = Math.min(w, h) * 0.26;
      ctx.save();
      ctx.translate(cx, cy);
      for (let i: number = 0; i < 8; i++) {
        ctx.save();
        ctx.rotate(i * Math.PI / 4);
        ctx.fillRect(-1.4 * s, -(r + 3.4 * s), 2.8 * s, 4.2 * s);
        ctx.restore();
      }
      ctx.restore();
      ctx.lineWidth = Math.max(1, 2 * s);
      ctx.beginPath();
      ctx.arc(cx, cy, r, 0, Math.PI * 2);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(cx, cy, r * 0.42, 0, Math.PI * 2);
      ctx.fill();
      return;
    }
    if (this.kind === 'marker') {
      // ViewWeek：三条竖条（站位指示线入口）
      const barW: number = 4 * s;
      const barH: number = 16 * s;
      const gap: number = 3 * s;
      const total: number = barW * 3 + gap * 2;
      for (let i: number = 0; i < 3; i++) {
        const x: number = cx - total / 2 + i * (barW + gap);
        this.roundRectPath(ctx, x, cy - barH / 2, barW, barH, 1.5 * s);
        ctx.fill();
      }
      return;
    }
    if (this.kind === 'skill') {
      // 选择技：圆角框 + 两横线 + 右上点
      const bw: number = 18 * s;
      const bh: number = 16 * s;
      const r: number = 3 * s;
      ctx.lineWidth = Math.max(1, 1.5 * s);
      this.roundRectPath(ctx, cx - bw / 2, cy - bh / 2 + 1 * s, bw - 3 * s, bh, r);
      ctx.stroke();
      ctx.lineWidth = Math.max(1, 1.3 * s);
      ctx.beginPath();
      ctx.moveTo(cx - bw / 2 + 3 * s, cy - 2 * s);
      ctx.lineTo(cx + bw / 2 - 5 * s, cy - 2 * s);
      ctx.moveTo(cx - bw / 2 + 3 * s, cy + 2 * s);
      ctx.lineTo(cx + bw / 2 - 3 * s, cy + 2 * s);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(cx + bw / 2 - 1.5 * s, cy - bh / 2 - 1 * s, 1.8 * s, 0, Math.PI * 2);
      ctx.fill();
      return;
    }
    if (this.kind === 'stance') {
      // AI 站位：圆头 + 肩弧 + 两侧短线
      const headR: number = 3 * s;
      ctx.lineWidth = Math.max(1, 1.5 * s);
      ctx.beginPath();
      ctx.arc(cx, cy - 4.5 * s, headR, 0, Math.PI * 2);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(cx, cy + 5.5 * s, 6.2 * s, Math.PI * 1.08, Math.PI * 1.92);
      ctx.stroke();
      ctx.beginPath();
      ctx.moveTo(cx - 8.5 * s, cy + 3.5 * s);
      ctx.lineTo(cx - 8.5 * s, cy + 7.5 * s);
      ctx.moveTo(cx + 8.5 * s, cy + 3.5 * s);
      ctx.lineTo(cx + 8.5 * s, cy + 7.5 * s);
      ctx.stroke();
      return;
    }
    if (this.kind === 'split' || this.kind === 'gallery') {
      // 20×15 圆角框 + 左上圆点 + 斜线（原横屏「分屏 / 图库」图标同图）
      const bw: number = 20 * s;
      const bh: number = 15 * s;
      ctx.lineWidth = Math.max(1, 1.5 * s);
      this.roundRectPath(ctx, cx - bw / 2, cy - bh / 2, bw, bh, 3 * s);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(cx - bw / 2 + 6 * s, cy - bh / 2 + 5.5 * s, 2.5 * s, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillRect(cx - bw / 2 + 7.5 * s, cy + 1.5 * s, 9 * s, 1.5 * s);
    }
  }

  private roundRectPath(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number,
    r: number): void {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.lineTo(x + w - r, y);
    ctx.arcTo(x + w, y, x + w, y + r, r);
    ctx.lineTo(x + w, y + h - r);
    ctx.arcTo(x + w, y + h, x + w - r, y + h, r);
    ctx.lineTo(x + r, y + h);
    ctx.arcTo(x, y + h, x, y + h - r, r);
    ctx.lineTo(x, y + r);
    ctx.arcTo(x, y, x + r, y, r);
    ctx.closePath();
  }

  build() {
    Canvas(this.canvas)
      .width(this.glyphSize)
      .height(this.glyphSize)
      .hitTestBehavior(HitTestMode.None)
      .onReady((): void => {
        this.draw();
      })
  }
}

// ------------------------------------------------------------------ 胶囊

/** WotaChip：`值 [副名]` 单行；选中 = 强调蓝实底 + 白字；能力不足 = 整体 alpha 0.38 */
@Component
export struct HudChip {
  @Prop main: string = '';
  @Prop secondary: string = '';
  @Prop selected: boolean = false;
  @Prop chipEnabled: boolean = true;
  /** Dock 档 8dp / Standard 档 12dp */
  @Prop padH: number = Hzt.CHIP_PAD_H_DOCK;
  @Prop brightScene: boolean = false;
  onTap: () => void = (): void => {};

  build() {
    Row({ space: Hzt.CHIP_SEC_GAP }) {
      Text(this.main)
        .fontSize(Hzt.TYPE_CHIP)
        .lineHeight(Hzt.TYPE_CHIP_LINE)
        .fontWeight(FontWeight.Medium)
        .fontColor(this.selected ? Hzt.CHIP_TEXT_SELECTED
          : (this.brightScene ? '#FF141414' : Hzt.CHIP_TEXT))
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .constraintSize({ minWidth: Hzt.CHIP_MIN_TEXT_W })
      if (this.secondary !== '') {
        Text(this.secondary)
          .fontSize(Hzt.TYPE_LABEL)
          .lineHeight(Hzt.TYPE_LABEL_LINE)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.selected ? '#CCFFFFFF'
            : (this.brightScene ? '#A6141414' : Hzt.CHIP_TEXT_LO))
          .maxLines(1)
      }
    }
    .alignItems(VerticalAlign.Center)
    .padding({ left: this.padH, right: this.padH, top: Hzt.CHIP_PAD_V, bottom: Hzt.CHIP_PAD_V })
    .constraintSize({ minHeight: Hzt.CHIP_MIN_H })
    .borderRadius(Hzt.CHIP_RADIUS)
    .backgroundColor(this.selected ? Hzt.CHIP_BG_SELECTED
      : (this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG))
    .border({ width: this.brightScene && !this.selected ? 1 : 0,
      color: this.brightScene ? '#33000000' : '#00000000' })
    .opacity(this.chipEnabled ? 1 : Hzt.DISABLED_ALPHA)
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 图标钮（REFLINE 30dp / FLASH 38dp）：选中 = 强调蓝实底 + 白图标 */
@Component
export struct HudIconButton {
  @Prop kind: string = '';
  @Prop selected: boolean = false;
  @Prop chipEnabled: boolean = true;
  @Prop buttonSize: number = Hzt.ICON_BTN;
  @Prop glyph: number = Hzt.ICON_GLYPH;
  @Prop brightScene: boolean = false;
  onTap: () => void = (): void => {};

  build() {
    Stack({ alignContent: Alignment.Center }) {
      HudIcon({ kind: this.kind,
        color: this.selected ? '#FFFFFFFF' : (this.brightScene ? '#FF141414' : '#FFFFFFFF'),
        glyphSize: this.glyph })
    }
    .width(this.buttonSize)
    .height(this.buttonSize)
    .borderRadius(this.buttonSize / 2)
    .backgroundColor(this.selected ? Hzt.CHIP_BG_SELECTED
      : (this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG))
    .border({ width: this.brightScene && !this.selected ? 1 : 0,
      color: this.brightScene ? '#33000000' : '#00000000' })
    .opacity(this.chipEnabled ? 1 : Hzt.DISABLED_ALPHA)
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 录制快门：命中 50 / 外环 46 描边 3 / 红点 34；录制中描边 2（红 50%）+ 停止块 18 圆角 5 */
@Component
export struct HudShutter {
  @Prop recording: boolean = false;
  @Prop stopPending: boolean = false;
  @Prop shutterEnabled: boolean = true;
  @Prop starRing: boolean = true;
  @Prop visible: boolean = true;
  onTap: () => void = (): void => {};

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.starRing && !this.stopPending) {
        WotaStarRingButton({
          recording: this.recording,
          visible: this.visible,
          onTap: (): void => {
            if (this.shutterEnabled) {
              this.onTap();
            }
          }
        })
      } else {
        Column()
          .width(Hzt.RECORD_RING)
          .height(Hzt.RECORD_RING)
          .borderRadius(Hzt.RECORD_RING / 2)
          .border({
            width: this.recording ? Hzt.RECORD_RING_STROKE_REC : Hzt.RECORD_STROKE,
            color: this.recording ? '#80E5484D' : '#FFFFFFFF'
          })
        Column()
          .width(this.recording ? Hzt.RECORD_STOP : Hzt.RECORD_DOT)
          .height(this.recording ? Hzt.RECORD_STOP : Hzt.RECORD_DOT)
          .borderRadius(this.recording ? Hzt.RECORD_STOP_RADIUS : Hzt.RECORD_DOT / 2)
          .backgroundColor(this.stopPending ? '#66FFFFFF' : Hzt.REC)
      }
    }
    .width(Hzt.RECORD_HIT)
    .height(Hzt.RECORD_HIT)
    .opacity(this.stopPending ? 0.6 : 1)
    .accessibilityText(this.recording ? '停止录制' : '开始录制')
    .onClick((): void => {
      if ((!this.starRing || this.stopPending) && this.shutterEnabled) {
        this.onTap();
      }
    })
  }
}

// ------------------------------------------------------------------ 五枚容器

/** 水平仪 / 音量表 / 音频三颗特殊件默认不渲染（页面经 BuilderParam 注入真实件） */
@Builder
function hudDockSpecialEmpty(_kind: string, _id: string) {
}

/**
 * 左 / 右竖 Dock：14dp 圆角底板 + 1dp 高光描边 + 四边 4dp 内边距，条目单列、间距 4dp。
 * 特殊件（水平仪 / 音量表 / 音频）经 `special` BuilderParam 由页面渲染；其余走 HudChip / HudIconButton。
 */
@Component
export struct HudDockZone {
  @Prop items: Array<HudChipModel> = [];
  @Prop boardId: string = '';
  /** 格步进（vp）：胶囊高 + 一道格距，与安卓 `hudGridRowPitchPx` 同一档（100% 档 34vp） */
  @Prop pitchVp: number = 34;
  @Prop brightScene: boolean = false;
  onTap: (id: string) => void = (_id: string): void => {};
  onSize: (w: number, h: number) => void = (_w: number, _h: number): void => {};
  @BuilderParam special: (kind: string, id: string) => void = hudDockSpecialEmpty;

  @Builder
  item(m: HudChipModel) {
    Row() {
      if (m.icon === 'level' || m.icon === 'volume' || m.icon === 'bt') {
        this.special(m.icon, m.id)
      } else if (m.icon === 'refline' || m.icon === 'flashOff' || m.icon === 'flashOn'
        || m.icon === 'flashAuto' || m.icon === 'flashTorch') {
        HudIconButton({
          kind: m.icon,
          selected: m.selected,
          chipEnabled: m.enabled,
          brightScene: this.brightScene,
          buttonSize: m.icon === 'refline' ? Hzt.REFLINE_BTN : Hzt.ICON_BTN,
          glyph: m.icon === 'refline' ? Hzt.REFLINE_GLYPH : Hzt.ICON_GLYPH,
          onTap: (): void => {
            this.onTap(m.id);
          }
        })
      } else {
        HudChip({
          main: m.main,
          secondary: m.secondary,
          selected: m.selected,
          chipEnabled: m.enabled,
          brightScene: this.brightScene,
          padH: m.standard ? Hzt.CHIP_PAD_H_STD : Hzt.CHIP_PAD_H_DOCK,
          onTap: (): void => {
            this.onTap(m.id);
          }
        })
      }
    }
    .id(m.id)
  }

  /** 这一列共占几格（由占格坐标推出，空容器按 1 格兜底） */
  private contentCols(): number {
    let cols: number = 1;
    for (const m of this.items) {
      const end: number = m.cellCol + m.spanCols;
      if (end > cols) {
        cols = end;
      }
    }
    return cols;
  }

  private contentRows(): number {
    let rows: number = 1;
    for (const m of this.items) {
      const end: number = m.cellRow + m.spanRows;
      if (end > rows) {
        rows = end;
      }
    }
    return rows;
  }

  build() {
    // 2026-11-25 可变占格：条目按 (cellCol, cellRow) 落位，每块宽高 = span×格步进 − 一道格距。
    // 不再用 Column 顺序挤排——那样"数值胶囊 3×1 / 姿态仪 2×3"这类占格根本表达不出来。
    Stack({ alignContent: Alignment.TopStart }) {
      ForEach(this.items, (m: HudChipModel): void => {
        Row() {
          this.item(m)
        }
        .width(m.spanCols * this.pitchVp - Hzt.DOCK_GAP)
        .height(m.spanRows * this.pitchVp - Hzt.DOCK_GAP)
        .justifyContent(FlexAlign.Center)
        .alignItems(VerticalAlign.Center)
        .position({ x: m.cellCol * this.pitchVp, y: m.cellRow * this.pitchVp })
      }, (m: HudChipModel): string => m.key())
    }
    .width(this.contentCols() * this.pitchVp - Hzt.DOCK_GAP + 2 * Hzt.BOARD_PAD)
    .height(this.contentRows() * this.pitchVp - Hzt.DOCK_GAP + 2 * Hzt.BOARD_PAD)
    .padding(Hzt.BOARD_PAD)
    .borderRadius(Hzt.BOARD_RADIUS)
    .border({ width: 1, color: this.brightScene ? '#33000000' : Hzt.BOARD_BORDER })
    .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.BOARD_BG)
    .id(this.boardId)
    .onAreaChange((_old: Area, area: Area): void => {
      this.onSize(area.width as number, area.height as number);
    })
  }
}

/**
 * 顶栏：`[ SIZE ][1×12 分隔线][ STORAGE ]` 装在一枚全圆角壳里（壳水平 padding 2、条目间隔 6）。
 * 录制 / 停止中：元信息组整体隐藏，换成一枚计时 chip（START：红字 + 7dp 红点；STOPPING：警告色文案）。
 */
@Component
export struct HudTopZone {
  @Prop sizeText: string = '-';
  @Prop sizeVisible: boolean = true;
  @Prop storageText: string = '—';
  @Prop storageVisible: boolean = true;
  @Prop storageWarn: boolean = false;
  @Prop recording: boolean = false;
  @Prop stopPending: boolean = false;
  @Prop elapsedText: string = '00:00';
  @Prop brightScene: boolean = false;
  onSizeTap: () => void = (): void => {};
  onStorageTap: () => void = (): void => {};

  @Builder
  segment(text: string, warn: boolean, tap: () => void) {
    Text(text)
      .fontSize(Hzt.TYPE_CHIP)
      .lineHeight(Hzt.TYPE_CHIP_LINE)
      .fontWeight(FontWeight.Medium)
      .fontColor(warn ? Hzt.REC : (this.brightScene ? '#FF141414' : Hzt.CHIP_TEXT))
      .maxLines(1)
      .textOverflow({ overflow: TextOverflow.Ellipsis })
      .padding({ left: Hzt.TOP_SEG_PAD_H, right: Hzt.TOP_SEG_PAD_H,
        top: Hzt.TOP_SEG_PAD_V, bottom: Hzt.TOP_SEG_PAD_V })
      .borderRadius(Hzt.CHIP_RADIUS)
      .onClick((): void => {
        tap();
      })
  }

  build() {
    if (this.recording || this.stopPending) {
      Row({ space: 5 }) {
        if (this.recording) {
          Column()
            .width(7)
            .height(7)
            .borderRadius(3.5)
            .backgroundColor(Hzt.REC)
          Text(this.elapsedText)
            .fontSize(Hzt.TYPE_CHIP)
            .lineHeight(Hzt.TYPE_CHIP_LINE)
            .fontWeight(FontWeight.Medium)
            .fontColor(Hzt.REC)
            .maxLines(1)
        } else {
          Text('正在停止…')
            .fontSize(Hzt.TYPE_CHIP)
            .lineHeight(Hzt.TYPE_CHIP_LINE)
            .fontWeight(FontWeight.Medium)
            .fontColor(Hzt.WARN)
            .maxLines(1)
        }
      }
      .alignItems(VerticalAlign.Center)
      .padding({ left: Hzt.CHIP_PAD_H_STD, right: Hzt.CHIP_PAD_H_STD,
        top: Hzt.CHIP_PAD_V, bottom: Hzt.CHIP_PAD_V })
      .constraintSize({ minHeight: Hzt.CHIP_MIN_H })
      .borderRadius(Hzt.CHIP_RADIUS)
      .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG)
    } else {
      Row({ space: Hzt.TOP_ROW_GAP }) {
        if (this.sizeVisible) {
          this.segment(this.sizeText, false, this.onSizeTap)
        }
        if (this.sizeVisible && this.storageVisible) {
          Column()
            .width(1)
            .height(Hzt.TOP_DIVIDER_H)
            .backgroundColor(this.brightScene ? '#33000000' : Hzt.BOARD_BORDER)
        }
        if (this.storageVisible) {
          this.segment(this.storageText, this.storageWarn, this.onStorageTap)
        }
      }
      .alignItems(VerticalAlign.Center)
      .padding({ left: Hzt.TOP_SHELL_PAD_H, right: Hzt.TOP_SHELL_PAD_H })
      .borderRadius(Hzt.CHIP_MIN_H / 2)
      .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG)
    }
  }
}

/** 读数块：若干行 `值 副名` 独立悬浮 chip，行/列间距 6dp、容器内边距 6dp（无整块底板） */
@Component
export struct HudReadoutZone {
  /** 已带占格坐标的条目（数值胶囊 3×1；2026-11-25 可变占格） */
  @Prop items: Array<HudChipModel> = [];
  @Prop boardId: string = '';
  /** 格步进（vp）：胶囊高 + 读数块那道 6dp 格距（100% 档 36vp） */
  @Prop pitchVp: number = 36;
  @Prop brightScene: boolean = false;
  onTap: (id: string) => void = (_id: string): void => {};
  onSize: (w: number, h: number) => void = (_w: number, _h: number): void => {};

  private contentCols(): number {
    let cols: number = 1;
    for (const m of this.items) {
      const end: number = m.cellCol + m.spanCols;
      if (end > cols) {
        cols = end;
      }
    }
    return cols;
  }

  private contentRows(): number {
    let rows: number = 1;
    for (const m of this.items) {
      const end: number = m.cellRow + m.spanRows;
      if (end > rows) {
        rows = end;
      }
    }
    return rows;
  }

  build() {
    Stack({ alignContent: Alignment.TopStart }) {
      ForEach(this.items, (m: HudChipModel): void => {
        Row() {
          HudChip({
            main: m.main,
            secondary: m.secondary,
            selected: m.selected,
            chipEnabled: m.enabled,
            brightScene: this.brightScene,
            padH: Hzt.CHIP_PAD_H_STD,
            onTap: (): void => {
              this.onTap(m.id);
            }
          })
        }
        .width(m.spanCols * this.pitchVp - Hzt.READOUT_GAP)
        .height(m.spanRows * this.pitchVp - Hzt.READOUT_GAP)
        .justifyContent(FlexAlign.End)
        .alignItems(VerticalAlign.Center)
        .position({ x: m.cellCol * this.pitchVp, y: m.cellRow * this.pitchVp })
        .id(m.id)
      }, (m: HudChipModel): string => m.key())
    }
    .width(this.contentCols() * this.pitchVp - Hzt.READOUT_GAP + 2 * Hzt.READOUT_PAD)
    .height(this.contentRows() * this.pitchVp - Hzt.READOUT_GAP + 2 * Hzt.READOUT_PAD)
    .padding(Hzt.READOUT_PAD)
    .id(this.boardId)
    .onAreaChange((_old: Area, area: Area): void => {
      this.onSize(area.width as number, area.height as number);
    })
  }
}

/**
 * 底栏：体育场底板（水平 padding 8 / 垂直 5 / 1dp 高光描边）= `[缩略图槽 S] 12 [快门 50] 12 [镜头槽 S]`，
 * 两槽 `minWidth = 63dp`（= Standard chip 三汉字下限），内容更宽时自然撑开。
 */
@Component
export struct HudBottomZone {
  @Prop lensMain: string = '';
  @Prop lensEnabled: boolean = true;
  @Prop recording: boolean = false;
  @Prop stopPending: boolean = false;
  @Prop shutterEnabled: boolean = true;
  @Prop thumbEnabled: boolean = true;
  @Prop brightScene: boolean = false;
  @Prop starRing: boolean = true;
  @Prop visible: boolean = true;
  /** 镜头槽是否包含在底栏内（镜头拖出底栏独立摆放时为 false） */
  @Prop showLens: boolean = true;
  /** 底栏旋转角：0/90/180/270（竖向时按列排布） */
  @Prop rotationDeg: number = 0;
  onThumbTap: () => void = (): void => {};
  onShutterTap: () => void = (): void => {};
  onLensTap: () => void = (): void => {};
  onLensLongPress: () => void = (): void => {};

  @Builder
  thumbSlot() {
    Stack({ alignContent: Alignment.Center }) {
      HudIcon({ kind: 'gallery',
        color: this.brightScene ? '#B3141414' : Hzt.CHIP_TEXT_LO, glyphSize: 20 })
    }
    .width(Hzt.THUMB)
    .height(Hzt.THUMB)
    .borderRadius(Hzt.THUMB_RADIUS)
    .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG)
    .border({ width: this.brightScene ? 1 : 0, color: this.brightScene ? '#33000000' : '#00000000' })
    .opacity(this.thumbEnabled ? 1 : Hzt.DISABLED_ALPHA)
    .accessibilityText('媒体库')
    .onClick((): void => {
      if (this.thumbEnabled) {
        this.onThumbTap();
      }
    })
  }

  @Builder
  shutterSlot() {
    HudShutter({
      recording: this.recording,
      stopPending: this.stopPending,
      shutterEnabled: this.shutterEnabled,
      starRing: this.starRing,
      visible: this.visible,
      onTap: (): void => {
        this.onShutterTap();
      }
    })
  }

  @Builder
  lensSlot() {
    Row() {
      HudChip({
        main: this.lensMain,
        padH: Hzt.CHIP_PAD_H_STD,
        chipEnabled: this.lensEnabled,
        brightScene: this.brightScene,
        onTap: (): void => {
          this.onLensTap();
        }
      })
    }
    .constraintSize({ minWidth: Hzt.DOCK_SLOT_MIN })
    .justifyContent(FlexAlign.End)
    .alignItems(VerticalAlign.Center)
    .gesture(
      LongPressGesture({ repeat: false, duration: 500 })
        .onAction((): void => {
          this.onLensLongPress();
        })
    )
  }

  build() {
    Stack() {
      if (this.rotationDeg === 90 || this.rotationDeg === 270) {
        Column({ space: Hzt.DOCK_SLOT_GAP }) {
          if (this.rotationDeg === 90) {
            if (this.showLens) {
              this.lensSlot()
            }
            this.shutterSlot()
            this.thumbSlot()
          } else {
            this.thumbSlot()
            this.shutterSlot()
            if (this.showLens) {
              this.lensSlot()
            }
          }
        }
        .alignItems(HorizontalAlign.Center)
        .padding({ left: Hzt.DOCK_PAD_V, right: Hzt.DOCK_PAD_V,
          top: Hzt.DOCK_PAD_H, bottom: Hzt.DOCK_PAD_H })
        .borderRadius(Hzt.DOCK_HEIGHT_FALLBACK / 2)
        .border({ width: 1, color: this.brightScene ? '#33000000' : Hzt.BOARD_BORDER })
        .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.BOARD_BG)
      } else {
        Row({ space: Hzt.DOCK_SLOT_GAP }) {
          if (this.rotationDeg === 180) {
            if (this.showLens) {
              this.lensSlot()
            }
            this.shutterSlot()
            this.thumbSlot()
          } else {
            this.thumbSlot()
            this.shutterSlot()
            if (this.showLens) {
              this.lensSlot()
            }
          }
        }
        .alignItems(VerticalAlign.Center)
        .padding({ left: Hzt.DOCK_PAD_H, right: Hzt.DOCK_PAD_H,
          top: Hzt.DOCK_PAD_V, bottom: Hzt.DOCK_PAD_V })
        .borderRadius(Hzt.DOCK_HEIGHT_FALLBACK / 2)
        .border({ width: 1, color: this.brightScene ? '#33000000' : Hzt.BOARD_BORDER })
        .backgroundColor(this.brightScene ? '#CCFFFFFF' : Hzt.BOARD_BG)
      }
    }
    .id('hud_board_bottom')
  }
}

/** 底栏伴随条目（Dock 左侧外部，从左到右 ECHO → DENOISE → BITRATE，间距 8dp） */
@Component
export struct HudBottomBand {
  @Prop items: Array<HudChipModel> = [];
  @Prop brightScene: boolean = false;
  onTap: (id: string) => void = (_id: string): void => {};
  onSize: (w: number, h: number) => void = (_w: number, _h: number): void => {};

  build() {
    Row({ space: Hzt.BAND_GAP }) {
      ForEach(this.items, (m: HudChipModel): void => {
        Row() {
          HudChip({
            main: m.main,
            secondary: m.secondary,
            selected: m.selected,
            chipEnabled: m.enabled,
            brightScene: this.brightScene,
            padH: Hzt.CHIP_PAD_H_STD,
            onTap: (): void => {
              this.onTap(m.id);
            }
          })
        }
        .id(m.id)
      }, (m: HudChipModel): string => m.key())
    }
    .alignItems(VerticalAlign.Center)
    .id('hud_board_band')
    .onAreaChange((_old: Area, area: Area): void => {
      this.onSize(area.width as number, area.height as number);
    })
  }
}

/**
 * 顶栏右端固定件（左→右：站位线 / 分屏 / 设置；与安卓同排同序，无 AI 站位钮）。
 * 各 38dp、间距 6dp；左右 8 / 上 4 / 下 2。站位线录制中照常可用（View 叠加层不进成片）；
 * 分屏与设置在录制中只给锁提示（由页面回调决定，本组件只转发）。
 */
@Component
export struct HudTopChrome {
  @Prop splitOn: boolean = false;
  @Prop markerSelected: boolean = false;
  @Prop skillSelected: boolean = false;
  @Prop skillCount: number = 0;
  @Prop brightScene: boolean = false;
  @Prop chromeEnabled: boolean = true;
  /** 站位线圆钮的锚点 id（页面浮层按它量框；挪进本组件也要保留同一串） */
  markerId: string = 'marker_btn';
  onSkill: () => void = (): void => {};
  onStance: () => void = (): void => {};
  onMarker: () => void = (): void => {};
  onSplit: () => void = (): void => {};
  onSettings: () => void = (): void => {};

  private iconColor(selected: boolean): string {
    if (selected) {
      return '#FFFFFFFF';
    }
    return this.brightScene ? '#FF141414' : '#FFFFFFFF';
  }

  private buttonBg(selected: boolean): string {
    if (selected) {
      return Hzt.CHIP_BG_SELECTED;
    }
    return this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG;
  }

  build() {
    Row({ space: Hzt.CHROME_GAP }) {
      Stack({ alignContent: Alignment.Center }) {
        HudIcon({ kind: 'skill', color: this.iconColor(this.skillSelected), glyphSize: 20 })
      }
      .width(Hzt.CHROME_ICON)
      .height(Hzt.CHROME_ICON)
      .borderRadius(Hzt.CHROME_ICON / 2)
      .backgroundColor(this.buttonBg(this.skillSelected))
      .border({ width: this.brightScene && !this.skillSelected ? 1 : 0, color: '#33000000' })
      .accessibilityText('选择技')
      .accessibilityDescription(this.skillCount > 0 ? `已选 ${this.skillCount} 项` : '未选择技')
      .onClick((): void => {
        this.onSkill();
      })
      Stack({ alignContent: Alignment.Center }) {
        HudIcon({ kind: 'stance', color: this.iconColor(false), glyphSize: 20 })
      }
      .width(Hzt.CHROME_ICON)
      .height(Hzt.CHROME_ICON)
      .borderRadius(Hzt.CHROME_ICON / 2)
      .backgroundColor(this.buttonBg(false))
      .border({ width: this.brightScene ? 1 : 0, color: '#33000000' })
      .accessibilityText('AI 站位')
      .onClick((): void => {
        this.onStance();
      })
      Stack({ alignContent: Alignment.Center }) {
        HudIcon({ kind: 'marker', color: this.iconColor(this.markerSelected), glyphSize: 20 })
      }
      .width(Hzt.CHROME_ICON)
      .height(Hzt.CHROME_ICON)
      .borderRadius(Hzt.CHROME_ICON / 2)
      .backgroundColor(this.buttonBg(this.markerSelected))
      .border({ width: this.brightScene && !this.markerSelected ? 1 : 0, color: '#33000000' })
      .accessibilityText('站位指示线')
      .id(this.markerId)
      .onClick((): void => {
        this.onMarker();
      })
      Stack({ alignContent: Alignment.Center }) {
        HudIcon({ kind: 'split', color: this.iconColor(this.splitOn), glyphSize: 20 })
      }
      .width(Hzt.CHROME_ICON)
      .height(Hzt.CHROME_ICON)
      .borderRadius(Hzt.CHROME_ICON / 2)
      .backgroundColor(this.buttonBg(this.splitOn))
      .border({ width: this.brightScene && !this.splitOn ? 1 : 0, color: '#33000000' })
      .accessibilityText('分屏')
      .onClick((): void => {
        this.onSplit();
      })
      Stack({ alignContent: Alignment.Center }) {
        HudIcon({ kind: 'gear', color: this.iconColor(false), glyphSize: 20 })
      }
      .width(Hzt.CHROME_ICON)
      .height(Hzt.CHROME_ICON)
      .borderRadius(Hzt.CHROME_ICON / 2)
      .backgroundColor(this.buttonBg(false))
      .border({ width: this.brightScene ? 1 : 0, color: '#33000000' })
      .opacity(this.chromeEnabled ? 1 : Hzt.DISABLED_ALPHA)
      .accessibilityText('设置')
      .onClick((): void => {
        if (this.chromeEnabled) {
          this.onSettings();
        }
      })
    }
    .alignItems(VerticalAlign.Center)
    .padding({ left: Hzt.DOCK_PAD_H, right: Hzt.DOCK_PAD_H, top: Hzt.TOP_TOP_PAD, bottom: 2 })
  }
}

/** 单颗顶部功能圆钮（细网格自由布局下右上可编辑按钮/固定设置钮复用） */
@Component
export struct HudTopActionButton {
  @Prop kind: string = 'gear';
  @Prop selected: boolean = false;
  @Prop btnEnabled: boolean = true;
  @Prop brightScene: boolean = false;
  @Prop a11yText: string = '';
  @Prop a11yDesc: string = '';
  btnId: string = '';
  onTap: () => void = (): void => {};

  private iconColor(): string {
    if (this.selected) {
      return '#FFFFFFFF';
    }
    return this.brightScene ? '#FF141414' : '#FFFFFFFF';
  }

  private buttonBg(): string {
    if (this.selected) {
      return Hzt.CHIP_BG_SELECTED;
    }
    return this.brightScene ? '#CCFFFFFF' : Hzt.CHIP_BG;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      HudIcon({ kind: this.kind, color: this.iconColor(), glyphSize: 20 })
    }
    .width(Hzt.CHROME_ICON)
    .height(Hzt.CHROME_ICON)
    .borderRadius(Hzt.CHROME_ICON / 2)
    .backgroundColor(this.buttonBg())
    .border({ width: this.brightScene && !this.selected ? 1 : 0, color: '#33000000' })
    .opacity(this.btnEnabled ? 1 : Hzt.DISABLED_ALPHA)
    .accessibilityText(this.a11yText)
    .accessibilityDescription(this.a11yDesc)
    .id(this.btnId)
    .onClick((): void => {
      if (this.btnEnabled) {
        this.onTap();
      }
    })
  }
}
