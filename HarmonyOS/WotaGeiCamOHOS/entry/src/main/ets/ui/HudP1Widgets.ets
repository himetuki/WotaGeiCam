/**
 * 录制页 P1 公共 HUD 组件（对应上游 Android ui/design/HudP1Widgets.kt 的 OHOS 移植）：
 * - WotaTopIconButton：48vp 命中盒 + 32vp 可视 + r12 + 明暗自适应 + 按压缩放；
 * - WotaRoundToolButton：轨道圆钮（圆钮 40/图标 18/圆下 3/9sp 标签）+ 选中态 + 明暗自适应；
 * - HudReadoutText：无底裸文字读数（标签 9sp #A6A6A6，值 15sp 白等宽）；
 * - WotaStarRingButton：Canvas 2D 星环录制键（行星 56 / 蓝环 88 / 外轨 112×30 / 内轨 88×20 /
 *   卫星 6.8 / 光晕 90 / 高光 14 / 呼吸 ±2% / 起录 420ms 扩散 / PLAIN·reduced·不可见静态）；
 * - WotaToolCapsule：96×40 r20 工具胶囊（NONE/BASE/QUALITY 三主题）；
 * - StanceLiteGuideDialog：鸿蒙端 AI 站位 lite 占位说明弹窗。
 *
 * API 20 兼容：不使用 CanvasRenderingContext2D.roundRect，圆角路径手写 arcTo。
 */
import { common } from '@kit.AbilityKit';
import {
  HudP1Colors, HudRailSpec, HudReadoutSpec, HudTopButtonSpec,
  StarRingMotion, WotaToolCapsuleSpec, WotaToolCapsuleTheme
} from '../core/HudP1';
import { MotionMode, MotionSpec } from '../core/MotionSpec';
import { WotaColor, WotaHit, WotaType } from './WotaTokens';
import { WotaGlass, WotaGlassDialog, WotaGlassSurface, readAppMotion } from './WotaGlass';

function clampNum(v: number, lo: number, hi: number): number {
  if (!Number.isFinite(v)) {
    return lo;
  }
  return Math.min(hi, Math.max(lo, v));
}

function clamp01Num(v: number): number {
  return clampNum(v, 0, 1);
}

/** 手写圆角矩形路径（API 20 兼容：不使用 ctx.roundRect） */
function roundRectPath(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number): void {
  if (!(w > 0) || !(h > 0)) {
    return;
  }
  const rr: number = Math.min(Math.max(0, r), w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + rr, y);
  ctx.lineTo(x + w - rr, y);
  ctx.arcTo(x + w, y, x + w, y + rr, rr);
  ctx.lineTo(x + w, y + h - rr);
  ctx.arcTo(x + w, y + h, x + w - rr, y + h, rr);
  ctx.lineTo(x + rr, y + h);
  ctx.arcTo(x, y + h, x, y + h - rr, rr);
  ctx.lineTo(x, y + rr);
  ctx.arcTo(x, y, x + rr, y, rr);
  ctx.closePath();
}

/** 参数化椭圆路径（避免 API 20 未知的 ctx.ellipse） */
function traceOrbitPath(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  rx: number,
  ry: number,
  tiltRad: number
): void {
  const cosT: number = Math.cos(tiltRad);
  const sinT: number = Math.sin(tiltRad);
  const segments: number = 72;
  ctx.beginPath();
  for (let i: number = 0; i <= segments; i++) {
    const a: number = (i / segments) * Math.PI * 2;
    const x0: number = Math.cos(a) * rx;
    const y0: number = Math.sin(a) * ry;
    const px: number = cx + x0 * cosT - y0 * sinT;
    const py: number = cy + x0 * sinT + y0 * cosT;
    if (i === 0) {
      ctx.moveTo(px, py);
    } else {
      ctx.lineTo(px, py);
    }
  }
  ctx.closePath();
}

/** 顶栏图标按钮：48vp 命中盒 + 32vp 可视 + r12 + 明暗自适应 + 按压反馈 */
@Component
export struct WotaTopIconButton {
  @Prop glyph: string = '';
  @Prop selected: boolean = false;
  @Prop brightScene: boolean = false;
  onTap: () => void = (): void => {};
  @State private pressed: boolean = false;
  private motion: MotionSpec = new MotionSpec();

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
  }

  private boxFill(): string {
    if (this.selected) {
      return '#2E1F71FF';
    }
    return this.brightScene ? '#26000000' : '#14FFFFFF';
  }

  private boxBorder(): string {
    if (this.selected) {
      return '#8C1F71FF';
    }
    return this.brightScene ? '#33000000' : '#2EFFFFFF';
  }

  private inkColor(): string {
    if (this.selected) {
      return '#FFFFFFFF';
    }
    return this.brightScene ? '#E61A1A1A' : HudP1Colors.textMid;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      Stack({ alignContent: Alignment.Center }) {
        Text(this.glyph)
          .fontSize(HudTopButtonSpec.DEFAULT.icon)
          .fontColor(this.inkColor())
          .fontWeight('600')
          .maxLines(1)
          .textAlign(TextAlign.Center)
      }
      .width(HudTopButtonSpec.DEFAULT.size)
      .height(HudTopButtonSpec.DEFAULT.size)
      .borderRadius(HudTopButtonSpec.DEFAULT.corner)
      .backgroundColor(this.boxFill())
      .border({ width: 1, color: this.boxBorder() })
      .scale({ x: this.pressed ? this.motion.pressScale : 1, y: this.pressed ? this.motion.pressScale : 1 })
      .animation({ duration: this.motion.interactMs, curve: Curve.EaseOut })
    }
    .width(WotaHit.MIN)
    .height(WotaHit.MIN)
    .onTouch((event: TouchEvent): void => {
      if (event.type === TouchType.Down) {
        this.pressed = true;
      } else if (event.type === TouchType.Up || event.type === TouchType.Cancel) {
        this.pressed = false;
      }
    })
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 左右轨道圆钮（圆钮 + 图标 + 标签；保留 40/18/9/3/63 画布几何，用 responseRegion 扩到 48 命中） */
@Component
export struct WotaRoundToolButton {
  spec: HudRailSpec = HudRailSpec.STANDARD;
  @Prop glyph: string = '';
  @Prop label: string = '';
  @Prop selected: boolean = false;
  @Prop brightScene: boolean = false;
  onTap: () => void = (): void => {};
  @State private pressed: boolean = false;
  private motion: MotionSpec = new MotionSpec();

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
  }

  private circleFill(): string {
    if (this.selected) {
      return this.spec.selectedFillAlpha >= 0.5 ? '#8C1F71FF' : '#2E1F71FF';
    }
    return this.brightScene ? '#CCFFFFFF' : this.spec.circleFill;
  }

  private circleBorder(): string {
    if (this.selected) {
      return '#8C1F71FF';
    }
    return this.brightScene ? '#4D000000' : '#2EFFFFFF';
  }

  private glyphColor(): string {
    if (this.selected) {
      return '#FFFFFFFF';
    }
    return this.brightScene ? '#FF1A1A1A' : this.spec.iconTint;
  }

  private labelTint(): string {
    if (this.selected) {
      return '#FF1F71FF';
    }
    return this.brightScene ? '#CC1A1A1A' : this.spec.labelColor;
  }

  build() {
    Column() {
      Stack({ alignContent: Alignment.Center }) {
        Text(this.glyph)
          .fontSize(this.spec.icon)
          .fontColor(this.glyphColor())
          .fontWeight('500')
          .maxLines(1)
          .textAlign(TextAlign.Center)
      }
      .width(this.spec.button)
      .height(this.spec.button)
      .borderRadius(this.spec.button / 2)
      .backgroundColor(this.circleFill())
      .border({ width: 1, color: this.circleBorder() })
      .scale({ x: this.pressed ? this.motion.pressScale : 1, y: this.pressed ? this.motion.pressScale : 1 })
      .animation({ duration: this.motion.interactMs, curve: Curve.EaseOut })
      Text(this.label)
        .fontSize(this.spec.label)
        .lineHeight(this.spec.labelLineHeight)
        .fontColor(this.labelTint())
        .maxLines(1)
        .textAlign(TextAlign.Center)
        .margin({ top: this.spec.dotGap })
    }
    .alignItems(HorizontalAlign.Center)
    .responseRegion({
      x: (this.spec.button - WotaHit.MIN) / 2,
      y: (this.spec.button - WotaHit.MIN) / 2,
      width: WotaHit.MIN,
      height: WotaHit.MIN
    })
    .onTouch((event: TouchEvent): void => {
      if (event.type === TouchType.Down) {
        this.pressed = true;
      } else if (event.type === TouchType.Up || event.type === TouchType.Cancel) {
        this.pressed = false;
      }
    })
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 无底裸文字读数（标签 + 值；亮背景自动切深色文字） */
@Component
export struct HudReadoutText {
  @Prop label: string = '';
  @Prop value: string = '';
  @Prop brightScene: boolean = false;
  spec: HudReadoutSpec = HudReadoutSpec.DEFAULT;

  build() {
    Column({ space: this.spec.labelToValueGap }) {
      Text(this.label)
        .fontSize(this.spec.label)
        .lineHeight(this.spec.labelLineHeight)
        .fontColor(this.brightScene ? '#CC1A1A1A' : this.spec.labelColor)
        .maxLines(1)
      Text(this.value)
        .fontSize(this.spec.value)
        .lineHeight(this.spec.valueLineHeight)
        .fontWeight('600')
        .fontFamily(WotaType.MONO_FAMILY)
        .fontColor(this.brightScene ? '#FF1A1A1A' : this.spec.valueColor)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .alignItems(HorizontalAlign.Start)
  }
}

/** 星环录制键（Canvas 2D 自绘；PLAIN/reduced 或不可见时全静态且不跑帧循环） */
@Component
export struct WotaStarRingButton {
  @Prop @Watch('onRecordingChanged') recording: boolean = false;
  @Prop @Watch('onVisibleChanged') visible: boolean = true;
  onTap: () => void = (): void => {};
  @State private pressed: boolean = false;

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private canvasCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private ready: boolean = false;
  private motion: MotionSpec = new MotionSpec();
  private staticMode: boolean = true;
  private angleDeg: number = -30;
  private breathPhase: number = 0;
  private burstStartMs: number = -1;
  private frameTimer: number = -1;
  private lastFrameMs: number = 0;

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
    this.staticMode = this.motion.mode === MotionMode.PLAIN || this.motion.reduced || !this.visible;
  }

  aboutToDisappear(): void {
    this.stopLoop();
  }

  private onRecordingChanged(): void {
    if (this.recording) {
      this.burstStartMs = Date.now();
    } else {
      this.burstStartMs = -1;
    }
    this.draw();
  }

  private onVisibleChanged(): void {
    this.staticMode = this.motion.mode === MotionMode.PLAIN || this.motion.reduced || !this.visible;
    this.syncLoop();
    this.draw();
  }

  private syncLoop(): void {
    if (!this.ready || this.staticMode) {
      this.stopLoop();
      return;
    }
    if (this.frameTimer >= 0) {
      return;
    }
    this.lastFrameMs = Date.now();
    this.frameTimer = setInterval((): void => {
      const now: number = Date.now();
      const dt: number = Math.min(48, Math.max(1, now - this.lastFrameMs));
      this.lastFrameMs = now;
      const period: number = this.recording ? StarRingMotion.RECORDING_PERIOD_MS : StarRingMotion.IDLE_PERIOD_MS;
      this.angleDeg = (this.angleDeg + (dt / period) * 360) % 360;
      this.breathPhase = (this.breathPhase + dt / StarRingMotion.BREATH_PERIOD_MS) % 1;
      if (this.burstStartMs > 0 && now - this.burstStartMs > StarRingMotion.BURST_MS) {
        this.burstStartMs = -1;
      }
      this.draw();
    }, 16);
  }

  private stopLoop(): void {
    if (this.frameTimer >= 0) {
      clearInterval(this.frameTimer);
      this.frameTimer = -1;
    }
  }

  private draw(): void {
    if (!this.ready) {
      return;
    }
    const ctx: CanvasRenderingContext2D = this.canvasCtx;
    const canvasW: number = ctx.width > 0 ? ctx.width : StarRingMotion.CANVAS_SIZE;
    const canvasH: number = ctx.height > 0 ? ctx.height : StarRingMotion.CANVAS_SIZE;
    if (!(canvasW > 0) || !(canvasH > 0)) {
      return;
    }
    ctx.clearRect(0, 0, canvasW, canvasH);
    const logical: number = StarRingMotion.CANVAS_SIZE;
    const scale: number = Math.min(canvasW, canvasH) / logical;
    ctx.save();
    ctx.scale(scale, scale);
    const cx: number = logical / 2;
    const cy: number = logical / 2;
    const tiltRad: number = StarRingMotion.TILT_DEG * Math.PI / 180;

    // 1. 光晕（90）
    ctx.fillStyle = 'rgba(31,113,255,0.14)';
    ctx.beginPath();
    ctx.arc(cx, cy, StarRingMotion.HALO_DIAMETER / 2, 0, Math.PI * 2);
    ctx.fill();

    // 2. 外轨 112×30 橙 50% + 内轨 88×20 橙 22%（倾角 24°）
    traceOrbitPath(ctx, cx, cy, StarRingMotion.ORBIT_WIDTH / 2, StarRingMotion.ORBIT_HEIGHT / 2, tiltRad);
    ctx.strokeStyle = 'rgba(237,111,33,0.50)';
    ctx.lineWidth = StarRingMotion.ORBIT_STROKE;
    ctx.stroke();
    traceOrbitPath(ctx, cx, cy, StarRingMotion.INNER_ORBIT_WIDTH / 2, StarRingMotion.INNER_ORBIT_HEIGHT / 2, tiltRad);
    ctx.strokeStyle = 'rgba(237,111,33,0.22)';
    ctx.lineWidth = StarRingMotion.INNER_ORBIT_STROKE;
    ctx.stroke();

    // 3. 卫星（外轨上，待机 12s/圈，录制 4s/圈）
    const satRad: number = this.angleDeg * Math.PI / 180;
    const ox: number = Math.cos(satRad) * (StarRingMotion.ORBIT_WIDTH / 2);
    const oy: number = Math.sin(satRad) * (StarRingMotion.ORBIT_HEIGHT / 2);
    const cosT: number = Math.cos(tiltRad);
    const sinT: number = Math.sin(tiltRad);
    const sx: number = cx + ox * cosT - oy * sinT;
    const sy: number = cy + ox * sinT + oy * cosT;
    ctx.fillStyle = 'rgba(237,111,33,1)';
    ctx.beginPath();
    ctx.arc(sx, sy, StarRingMotion.SATELLITE_DIAMETER / 2, 0, Math.PI * 2);
    ctx.fill();

    // 4. 蓝环 88 宽 3 缺口 24°（底轨 22% + 主环 90%）
    const ringR: number = StarRingMotion.RING_DIAMETER / 2;
    const gap: number = StarRingMotion.GAP_DEGREES * Math.PI / 180;
    const arcStart: number = -Math.PI / 2 + gap / 2;
    const arcEnd: number = arcStart + Math.PI * 2 - gap;
    ctx.lineWidth = StarRingMotion.RING_STROKE;
    ctx.lineCap = 'round';
    ctx.strokeStyle = 'rgba(31,113,255,0.198)';
    ctx.beginPath();
    ctx.arc(cx, cy, ringR, arcStart, arcEnd);
    ctx.stroke();
    ctx.strokeStyle = 'rgba(31,113,255,0.90)';
    ctx.beginPath();
    ctx.arc(cx, cy, ringR, arcStart, arcEnd);
    ctx.stroke();

    // 5. 起录 420ms 扩散环
    if (!this.staticMode && this.burstStartMs > 0) {
      const bp: number = clamp01Num((Date.now() - this.burstStartMs) / StarRingMotion.BURST_MS);
      const br: number = ringR + bp * (logical / 2 - ringR);
      ctx.strokeStyle = `rgba(31,113,255,${((1 - bp) * 0.6).toFixed(3)})`;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.arc(cx, cy, br, 0, Math.PI * 2);
      ctx.stroke();
    }

    // 6. 行星 56（呼吸 ±2%，周期 4s）+ 高光 14 白 25%
    const breath: number = this.staticMode
      ? 1 : (1 + StarRingMotion.BREATH_SCALE * Math.sin(this.breathPhase * Math.PI * 2));
    const planetR: number = (StarRingMotion.PLANET_DIAMETER / 2) * breath;
    ctx.fillStyle = 'rgba(232,64,38,1)';
    ctx.beginPath();
    ctx.arc(cx, cy, planetR, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = 'rgba(255,255,255,0.25)';
    ctx.beginPath();
    ctx.arc(cx - planetR * 0.28, cy - planetR * 0.28, StarRingMotion.HIGHLIGHT_DIAMETER / 2, 0, Math.PI * 2);
    ctx.fill();

    // 7. 录制中显示 18×18 停止块；非录制显示中心白点
    if (this.recording) {
      const side: number = WotaHit.RECORD_STOP;
      ctx.fillStyle = 'rgba(255,255,255,1)';
      roundRectPath(ctx, cx - side / 2, cy - side / 2, side, side, 4);
      ctx.fill();
    } else {
      ctx.fillStyle = 'rgba(255,255,255,0.92)';
      ctx.beginPath();
      ctx.arc(cx, cy, 7, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      Canvas(this.canvasCtx)
        .width(StarRingMotion.CANVAS_SIZE)
        .height(StarRingMotion.CANVAS_SIZE)
        .position({ x: -(StarRingMotion.CANVAS_SIZE - WotaHit.RECORD_TOUCH) / 2,
          y: -(StarRingMotion.CANVAS_SIZE - WotaHit.RECORD_TOUCH) / 2 })
        .hitTestBehavior(HitTestMode.None)
        .onReady((): void => {
          this.ready = true;
          this.syncLoop();
          this.draw();
        })
        .onAreaChange((_old: Area, _new: Area): void => {
          this.draw();
        })
      Stack()
        .width(WotaHit.RECORD_TOUCH)
        .height(WotaHit.RECORD_TOUCH)
        .borderRadius(WotaHit.RECORD_TOUCH / 2)
        .backgroundColor(Color.Transparent)
    }
    .width(WotaHit.RECORD_TOUCH)
    .height(WotaHit.RECORD_TOUCH)
    .scale({ x: this.pressed ? this.motion.pressScale : 1, y: this.pressed ? this.motion.pressScale : 1 })
    .animation({ duration: this.motion.interactMs, curve: Curve.EaseOut })
    .onTouch((event: TouchEvent): void => {
      if (event.type === TouchType.Down) {
        this.pressed = true;
      } else if (event.type === TouchType.Up || event.type === TouchType.Cancel) {
        this.pressed = false;
      }
    })
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 工具胶囊 87（96×40 r20；NONE=无效果，BASE=原生模糊 4vp，QUALITY=液态玻璃） */
@Component
export struct WotaToolCapsule {
  @Prop label: string = '';
  @Prop selected: boolean = false;
  @Prop brightScene: boolean = false;
  theme: WotaToolCapsuleTheme = WotaToolCapsuleSpec.DEFAULT_THEME;
  onTap: () => void = (): void => {};

  private textColor(): string {
    if (this.selected) {
      return '#FFFFFFFF';
    }
    if (this.brightScene && this.theme !== WotaToolCapsuleTheme.QUALITY) {
      return '#FF1A1A1A';
    }
    return WotaColor.TEXT_HI;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.theme === WotaToolCapsuleTheme.QUALITY) {
        WotaGlassSurface({
          tier: WotaGlass.THIN,
          corner: WotaToolCapsuleSpec.CORNER,
          tint: this.selected ? '#FF1F71FF' : '#FF1A1A1A',
          alphaOverride: this.selected ? 0.55 : 0.30,
          borderAlphaOverride: this.selected ? 0.55 : 0.22,
          rimColor: this.selected ? '#FF1F71FF' : '#FFFFFFFF',
          widthVp: WotaToolCapsuleSpec.WIDTH,
          minHeightVp: WotaToolCapsuleSpec.HEIGHT
        }) {
          Row() {
            Text(this.label)
              .fontSize(WotaToolCapsuleSpec.TEXT_SIZE)
              .lineHeight(WotaToolCapsuleSpec.TEXT_LINE_HEIGHT)
              .fontColor(this.textColor())
              .maxLines(1)
              .textAlign(TextAlign.Center)
          }
          .width('100%')
          .height(WotaToolCapsuleSpec.HEIGHT - 1.5)
          .justifyContent(FlexAlign.Center)
          .alignItems(VerticalAlign.Center)
        }
      } else {
        Row() {
          Text(this.label)
            .fontSize(WotaToolCapsuleSpec.TEXT_SIZE)
            .lineHeight(WotaToolCapsuleSpec.TEXT_LINE_HEIGHT)
            .fontColor(this.textColor())
            .maxLines(1)
            .textAlign(TextAlign.Center)
        }
        .width(WotaToolCapsuleSpec.WIDTH)
        .height(WotaToolCapsuleSpec.HEIGHT)
        .justifyContent(FlexAlign.Center)
        .alignItems(VerticalAlign.Center)
        .borderRadius(WotaToolCapsuleSpec.CORNER)
        .backgroundColor(this.selected ? WotaToolCapsuleSpec.SELECTED_FILL : WotaToolCapsuleSpec.REST_FILL)
        .border({
          width: 1,
          color: this.selected ? WotaToolCapsuleSpec.SELECTED_BORDER : WotaToolCapsuleSpec.REST_BORDER
        })
        .backdropBlur(this.theme === WotaToolCapsuleTheme.BASE ? WotaToolCapsuleSpec.BASE_BLUR_DP : 0)
      }
    }
    .width(WotaToolCapsuleSpec.WIDTH)
    .height(WotaToolCapsuleSpec.HEIGHT)
    .onClick((): void => {
      this.onTap();
    })
  }
}

/** 鸿蒙端 AI 站位 lite 占位说明弹窗（不绕过平台限制，不提供假推理） */
@Component
export struct StanceLiteGuideDialog {
  onDismiss: () => void = (): void => {};

  build() {
    WotaGlassDialog({
      onDismiss: this.onDismiss,
      maxWidth: 320
    }) {
      Column({ space: 12 }) {
        Text('AI 站位（鸿蒙端 lite 占位）')
          .fontSize(WotaType.TITLE_FP)
          .fontWeight('600')
          .fontColor(WotaColor.TEXT_HI)
          .maxLines(1)
        Text('鸿蒙端当前与 Android lite 口径一致：保留 AI 站位入口与基础提示，暂不内置完整端侧模型推理。')
          .fontSize(WotaType.LABEL_FP)
          .lineHeight(WotaType.LABEL_LINE)
          .fontColor(WotaColor.TEXT_MID)
          .maxLines(4)
        Text('后续将在 Windows 11 环境下针对麒麟 NPU 适配并新训模型后，再接入完整 AI 站位能力。')
          .fontSize(WotaType.LABEL_FP)
          .lineHeight(WotaType.LABEL_LINE)
          .fontColor(WotaColor.TEXT_MID)
          .maxLines(4)
        Row() {
          Text('知道了')
            .fontSize(WotaType.CHIP_FP)
            .fontWeight('500')
            .fontColor(WotaColor.TEXT_HI)
            .constraintSize({ minHeight: 36 })
            .padding({ left: 18, right: 18, top: 8, bottom: 8 })
            .borderRadius(10)
            .backgroundColor('#2E1F71FF')
            .border({ width: 1, color: '#8C1F71FF' })
            .onClick((): void => {
              this.onDismiss();
            })
        }
        .width('100%')
        .justifyContent(FlexAlign.End)
      }
      .width('100%')
      .alignItems(HorizontalAlign.Start)
    }
  }
}
