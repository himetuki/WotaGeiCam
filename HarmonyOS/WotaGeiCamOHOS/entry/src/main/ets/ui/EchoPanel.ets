/**
 * 残影（Echo）参数面板——上游 EchoPill（R2 高光拖影 + docs/plan/35 拖尾颜色补丁）的 OHOS 直译。
 *
 * 纯 UI：不持总线、不落盘——所有改动经 [onCommit] 上抛（宿主页负责 setEchoParams 下发 +
 * EchoStore 持久化），关闭只经 [onClose]；所有回传值先过 `EchoParams.sanitize()`。
 *
 * 结构：[说明] → [关|开] → [模式：保持亮度|提亮拖尾] → [光弧倍数 2..10] →
 * [TRAIL] 亮度阈值 / 拖尾强度 / 拖尾颜色模式 / 色盘 / 择除容差 → [状态注记]。
 * 保持亮度档隐藏 TRAIL 专属项（与上游 EchoPill 条件渲染同口径）。
 */
import {
  ECHO_GAIN_MAX, ECHO_DEFAULT, ECHO_MULTIPLIER_MAX, ECHO_MULTIPLIER_MIN,
  ECHO_THRESHOLD_MAX, ECHO_THRESHOLD_MIN, ECHO_TRAIL_COLOR_DEFAULT, ECHO_TRAIL_TOL_MAX,
  ECHO_TRAIL_TOL_MIN, EchoMode, EchoParams, EchoTrailColorMode
} from '../core/Echo';
import { glowArgbFromWheel, glowWheelMarkerOf } from '../core/Glow';
import { HudColor, HudType, PageColor } from './HudTokens';
import { PillChoices, PillNote, PillOption, PillRect, WotaPillPopup } from './PillPopup';

const WHEEL_SIDE: number = 132;

@Component
struct EchoSliderRow {
  label: string = '';
  @Prop current: number = 0;
  lo: number = 0;
  hi: number = 1;
  step: number = 1;
  format: (v: number) => string = (v: number): string => `${Math.round(v)}`;
  onValueChange: (v: number) => void = (_v: number): void => {};

  private shownValue(): number {
    if (!(this.hi > this.lo)) {
      return this.current;
    }
    return Math.min(this.hi, Math.max(this.lo, this.current));
  }

  build() {
    Column({ space: 2 }) {
      Text(this.label)
        .fontSize(HudType.LABEL)
        .fontColor(HudColor.TEXT_TERTIARY)
        .maxLines(1)
      Row({ space: 6 }) {
        Slider({
          value: this.shownValue(),
          min: this.lo,
          max: this.hi,
          step: this.step,
          style: SliderStyle.InSet
        })
          .layoutWeight(1)
          .constraintSize({ maxWidth: 220 })
          .selectedColor(PageColor.ACCENT_BLUE)
          .trackColor(HudColor.DIVIDER)
          .onChange((raw: number, _mode: SliderChangeMode): void => {
            this.onValueChange(raw);
          })
        Text(this.format(this.shownValue()))
          .fontSize(HudType.LABEL)
          .fontColor(HudColor.TEXT_PRIMARY)
          .maxLines(1)
          .constraintSize({ minWidth: 54 })
      }
      .height(40)
    }
  }
}

@Component
export struct EchoPanel {
  anchor: PillRect = { left: 0, top: 0, right: 0, bottom: 0 };
  echo: EchoParams = ECHO_DEFAULT;
  /** native 运行期状态行（页面 500ms 读 getEchoStatus → core.echoStatusNote 映射的中文） */
  @Prop statusText: string = '';
  onClose: () => void = (): void => {};
  onCommit: (p: EchoParams) => void = (_p: EchoParams): void => {};

  @State echoOn: boolean = false;
  @State mode: number = EchoMode.KEEP_BRIGHTNESS;
  @State multiplier: number = 2;
  @State threshold: number = 0.9;
  @State gain: number = 1;
  @State tcm: number = EchoTrailColorMode.OFF;
  @State color: number = ECHO_TRAIL_COLOR_DEFAULT;
  @State tol: number = 0.3;
  private cur: EchoParams = ECHO_DEFAULT;
  private wheelSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private wheelCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.wheelSettings);
  private lastWheelTapMs: number = 0;

  aboutToAppear(): void {
    this.adopt(this.echo.sanitize());
  }

  private adopt(p: EchoParams): void {
    this.cur = p;
    this.echoOn = p.enabled;
    this.mode = p.mode;
    this.multiplier = p.multiplier;
    this.threshold = p.threshold;
    this.gain = p.gain;
    this.tcm = p.trailColorMode;
    this.color = p.trailColor;
    this.tol = p.trailTol;
  }

  /** 以面板现值做底只换显式改的字段（ArkTS 无对象展开，Kotlin copy 的等价物） */
  private withEdits(enabled: boolean, mode: number, multiplier: number, threshold: number,
    gain: number, tcm: number): EchoParams {
    return new EchoParams({
      enabled: enabled,
      mode: mode === EchoMode.TRAIL ? EchoMode.TRAIL : EchoMode.KEEP_BRIGHTNESS,
      multiplier: multiplier,
      threshold: threshold,
      gain: gain,
      trailColorMode: tcm,
      trailColor: this.color,
      trailTol: this.tol
    });
  }

  private commit(next: EchoParams): void {
    this.adopt(next.sanitize());
    this.onCommit(this.cur);
  }

  private current(): EchoParams {
    return this.withEdits(this.echoOn, this.mode, this.multiplier, this.threshold, this.gain,
      this.tcm);
  }

  private hexOf(argb: number): string {
    const r: number = Math.floor(argb / 65536) % 256;
    const g: number = Math.floor(argb / 256) % 256;
    const b: number = argb % 256;
    const h: (v: number) => string = (v: number): string => v.toString(16).padStart(2, '0');
    return `#FF${h(r)}${h(g)}${h(b)}`;
  }

  private drawWheel(): void {
    const ctx: CanvasRenderingContext2D = this.wheelCtx;
    const r: number = WHEEL_SIDE / 2;
    for (let a = 0; a < 36; a++) {
      for (let s = 0; s < 8; s++) {
        const sat: number = (s + 0.5) / 8;
        const argb: number = glowArgbFromWheel(
          Math.cos(a * Math.PI / 18) * sat * r, Math.sin(a * Math.PI / 18) * sat * r, r);
        ctx.fillStyle = this.hexOf(argb);
        ctx.beginPath();
        ctx.arc(r, r, r - (7 - s) * (r / 8), 0, Math.PI * 2);
        ctx.fill();
      }
    }
    const marker: Array<number> = glowWheelMarkerOf(this.color);
    ctx.strokeStyle = '#FFFFFFFF';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.arc(r + marker[0] * (r - 6), r + marker[1] * (r - 6), 7, 0, Math.PI * 2);
    ctx.stroke();
  }

  /** 色盘触控：拖拽取色；400ms 内二次点按 = 回白（与 Glow 色盘同一手势口径） */
  private onWheelTouch(e: TouchEvent): void {
    if (e.touches.length === 0) {
      return;
    }
    const t = e.touches[0];
    const r: number = WHEEL_SIDE / 2;
    const dx: number = t.x - r;
    const dy: number = t.y - r;
    const now: number = Date.now();
    if (now - this.lastWheelTapMs < 400 && e.type === TouchType.Down) {
      this.lastWheelTapMs = 0;
      this.color = ECHO_TRAIL_COLOR_DEFAULT;
      this.drawWheel();
      this.commit(this.current());
      return;
    }
    if (e.type === TouchType.Down) {
      this.lastWheelTapMs = now;
    }
    if (e.type === TouchType.Down || e.type === TouchType.Move) {
      this.color = glowArgbFromWheel(dx, dy, r);
      this.commit(this.current());
      this.drawWheel();
    }
  }

  build() {
    WotaPillPopup({
      anchor: this.anchor,
      panelTitle: '残影（Echo）',
      onDismiss: (): void => {
        this.onClose();
      }
    }) {
      PillNote({ noteText: '残影进成片（烘焙进像素）；保持亮度 = 静态背景不动、只有光源画弧' })
      PillChoices({
        options: [new PillOption(0, '关', true), new PillOption(1, '开', true)],
        selected: this.echoOn ? 1 : 0,
        perRow: 2,
        onPick: (opt: PillOption): void => {
          this.commit(this.withEdits(opt.value === 1, this.mode, this.multiplier, this.threshold,
            this.gain, this.tcm));
        }
      })
      PillChoices({
        options: [
          new PillOption(0, '保持亮度', true),
          new PillOption(1, '提亮拖尾', true)
        ],
        selected: this.mode === EchoMode.TRAIL ? 1 : 0,
        perRow: 2,
        onPick: (opt: PillOption): void => {
          this.commit(this.withEdits(this.echoOn,
            opt.value === 1 ? EchoMode.TRAIL : EchoMode.KEEP_BRIGHTNESS, this.multiplier,
            this.threshold, this.gain, this.tcm));
        }
      })
      EchoSliderRow({
        label: `光弧倍数（${ECHO_MULTIPLIER_MIN}~${ECHO_MULTIPLIER_MAX}×，拍屏 N−1 次）`,
        current: this.multiplier,
        lo: ECHO_MULTIPLIER_MIN,
        hi: ECHO_MULTIPLIER_MAX,
        step: 1,
        format: (v: number): string => `${Math.round(v)}×`,
        onValueChange: (v: number): void => {
          this.commit(this.withEdits(this.echoOn, this.mode, Math.round(v), this.threshold,
            this.gain, this.tcm));
        }
      })
      if (this.mode === EchoMode.TRAIL) {
        EchoSliderRow({
          label: '亮度阈值（60~100%）',
          current: this.threshold,
          lo: ECHO_THRESHOLD_MIN,
          hi: ECHO_THRESHOLD_MAX,
          step: 0.01,
          format: (v: number): string => `${Math.round(v * 100)}%`,
          onValueChange: (v: number): void => {
            this.commit(this.withEdits(this.echoOn, this.mode, this.multiplier, v, this.gain,
              this.tcm));
          }
        })
        EchoSliderRow({
          label: '拖尾强度（0~2×）',
          current: this.gain,
          lo: 0,
          hi: ECHO_GAIN_MAX,
          step: 0.05,
          format: (v: number): string => v.toFixed(2),
          onValueChange: (v: number): void => {
            this.commit(this.withEdits(this.echoOn, this.mode, this.multiplier, this.threshold, v,
              this.tcm));
          }
        })
        PillChoices({
          options: [
            new PillOption(EchoTrailColorMode.OFF, '不染色', true),
            new PillOption(EchoTrailColorMode.ADD, '加色', true),
            new PillOption(EchoTrailColorMode.SUBTRACT, '减色', true),
            new PillOption(EchoTrailColorMode.ONLY, '只拖该色', true),
            new PillOption(EchoTrailColorMode.EXCEPT, '除该色', true)
          ],
          selected: this.tcm,
          perRow: 3,
          onPick: (opt: PillOption): void => {
            this.commit(this.withEdits(this.echoOn, this.mode, this.multiplier, this.threshold,
              this.gain, opt.value));
          }
        })
        if (this.tcm !== EchoTrailColorMode.OFF) {
          Column() {
            Canvas(this.wheelCtx)
              .width(WHEEL_SIDE)
              .height(WHEEL_SIDE)
              .onReady((): void => {
                this.drawWheel();
              })
              .onTouch((e: TouchEvent): void => {
                this.onWheelTouch(e);
              })
            Text(`补丁色 · ${this.hexOf(this.color).substring(2)}（双击色盘回白）`)
              .fontSize(HudType.LABEL)
              .fontColor(HudColor.TEXT_TERTIARY)
              .maxLines(1)
              .margin({ top: 4 })
          }
          .width('100%')
          .alignItems(HorizontalAlign.Center)
        }
        if (this.tcm === EchoTrailColorMode.ONLY || this.tcm === EchoTrailColorMode.EXCEPT) {
          EchoSliderRow({
            label: '色度容差（0.05 严 ~ 0.8 宽）',
            current: this.tol,
            lo: ECHO_TRAIL_TOL_MIN,
            hi: ECHO_TRAIL_TOL_MAX,
            step: 0.01,
            format: (v: number): string => v.toFixed(2),
            onValueChange: (v: number): void => {
              this.tol = v;
              this.commit(this.current());
            }
          })
        }
      }
      PillNote({ noteText: this.statusText !== '' ? this.statusText : '渲染链未生效（参数已保存）' })
    }
  }
}
