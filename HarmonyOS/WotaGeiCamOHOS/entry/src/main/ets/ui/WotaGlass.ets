/**
 * 光学液态玻璃 UI 容器（上游 Android ui/design/Glass.kt + Widgets.kt 的 WotaGlassDialog）。
 *
 * - WotaGlassSurface：四档玻璃（thin/regular/thick/ultra）玻璃本体（顶部 +0.055 霜白光泽渐变 +
 *   独立 backdropBlur 不模糊前景）+ 45° 双向渐变折射描边（0.75vp）+ 叠层 >=2 自动回退 0.72 实底；
 *   纯基础组件，API 20 兼容（无 SDK 26 API）。
 * - WotaGlassDialog：全应用统一二级玻璃小弹窗（深蓝黑 tint #10151F + 0.56 alpha + 顶弧镜面光 +
 *   24vp 圆角），由设置页「动效档」（MotionModeStore + MotionSpec + menuMotionParamsFor）驱动进场。
 */
import { display, curves } from '@kit.ArkUI';
import { common } from '@kit.AbilityKit';
import {
  GlassTier, WotaGlass, wotaGlassShouldDegrade, glassAlphaFor, glassEdgeAlphas,
  colorWithAlphaHex, glassTopSheenHex, glassTopSheenAlpha, glassBodyAlpha, parseHexRgb, rgbToHex, clamp01
} from '../core/GlassModel';
import {
  MotionCurveKind, MotionMode, MotionSpec, MotionTiming, WotaMenuMotionParams,
  menuMotionParamsFor, parseMotionMode
} from '../core/MotionSpec';
import { MotionModeStore } from './SettingsStore';
import { WotaColor, WotaEasing, WotaShape, WotaStroke } from './WotaTokens';

export { GlassTier, WotaGlass };

/** 动效规格 → ArkUI 曲线（LINEAR=Curve.Linear；EASING=WotaEasing S 曲线；SPRING=springMotion） */
export function motionTimingCurve(timing: MotionTiming): Curve | ICurve {
  if (timing.kind === MotionCurveKind.SPRING) {
    return curves.springMotion(timing.response, timing.damping);
  }
  if (timing.kind === MotionCurveKind.EASING) {
    return curves.cubicBezierCurve(WotaEasing.X1, WotaEasing.Y1, WotaEasing.X2, WotaEasing.Y2);
  }
  return Curve.Linear;
}

/** 动效规格 → animateTo 用 duration（弹簧档无固定时长，给一个足够让弹簧自然收尾的窗口） */
export function motionTimingDurationMs(timing: MotionTiming): number {
  if (timing.kind === MotionCurveKind.SPRING) {
    return 560;
  }
  return Math.max(0, timing.durationMs);
}

/** 读取当前设置页动效档（坏值已由 MotionModeStore 回 FLUENT） */
export function readAppMotion(ctx: common.Context | undefined): MotionSpec {
  const raw: string = ctx !== undefined ? MotionModeStore.read(ctx) : 'FLUENT';
  return new MotionSpec(parseMotionMode(raw), 1, false);
}

@Builder
function wotaGlassEmptyContent() {
}

@Builder
function wotaGlassDialogEmptyContent() {
}

/**
 * 液态玻璃容器：背景渐变 + 背景模糊（仅未降级时）+ 45° 渐变描边，内容保持清晰。
 */
@Component
export struct WotaGlassSurface {
  tier: GlassTier = WotaGlass.REGULAR;
  corner: number = WotaShape.SHEET;
  /** 底色（#RRGGBB 或 #AARRGGBB，alpha 由 GlassModel 统一管理） */
  tint: string = WotaColor.SURFACE;
  /** 当前嵌套玻璃层数（根 0；达到 WotaGlass.MAX_LAYERS 降级 0.72 实底） */
  layer: number = 0;
  /** 覆盖 alpha（<0 表示不覆盖，用档位 alpha/fallbackAlpha） */
  alphaOverride: number = -1;
  borderAlphaOverride: number = -1;
  rimColor: string = '#FFFFFFFF';
  /** >0 固定宽度；=0 由内容自适应（或 fullWidth 时 100%） */
  widthVp: number = 0;
  fullWidth: boolean = false;
  /** 自适应模式下最大宽度（0 = 不限） */
  maxWidthVp: number = 0;
  minHeightVp: number = 0;
  /** 平台是否支持背景模糊（API 20 恒 true；降级时透明回退 0.72 实底） */
  supportsBlur: boolean = true;
  @BuilderParam content: () => void = wotaGlassEmptyContent;

  private tintRgbHex(): string {
    const rgb: Array<number> = parseHexRgb(this.tint);
    return rgbToHex(rgb[0], rgb[1], rgb[2]);
  }

  private borderRgbHex(): string {
    const rgb: Array<number> = parseHexRgb(this.rimColor);
    return rgbToHex(rgb[0], rgb[1], rgb[2]);
  }

  private effectiveAlpha(): number {
    if (this.alphaOverride >= 0) {
      return clamp01(this.alphaOverride);
    }
    return glassAlphaFor(this.tier, this.layer, this.supportsBlur);
  }

  private effectiveBorderAlpha(): number {
    if (this.borderAlphaOverride >= 0) {
      return clamp01(this.borderAlphaOverride);
    }
    return this.tier.borderAlpha;
  }

  private shouldBlur(): boolean {
    return this.supportsBlur && !wotaGlassShouldDegrade(this.layer);
  }

  private rimPrimary(): string {
    const edge = glassEdgeAlphas(this.effectiveBorderAlpha());
    return colorWithAlphaHex(this.borderRgbHex(), edge.primaryRim);
  }

  private rimMid(): string {
    const edge = glassEdgeAlphas(this.effectiveBorderAlpha());
    return colorWithAlphaHex(this.borderRgbHex(), edge.midFaint);
  }

  private rimMidFade(): string {
    const edge = glassEdgeAlphas(this.effectiveBorderAlpha());
    return colorWithAlphaHex(this.borderRgbHex(), clamp01(edge.midFaint * 0.90));
  }

  private rimBounce(): string {
    const edge = glassEdgeAlphas(this.effectiveBorderAlpha());
    return colorWithAlphaHex(this.borderRgbHex(), edge.bounceRim);
  }

  private outerWidth(): Length {
    if (this.widthVp > 0) {
      return this.widthVp;
    }
    if (this.fullWidth) {
      return '100%';
    }
    return 'auto';
  }

  private innerWidth(): Length {
    return (this.widthVp > 0 || this.fullWidth) ? '100%' : 'auto';
  }

  private innerCorner(): number {
    return Math.max(0, this.corner - WotaStroke.GLASS);
  }

  private topSheenColor(): string {
    const a: number = this.effectiveAlpha();
    return colorWithAlphaHex(glassTopSheenHex(this.tintRgbHex()), glassTopSheenAlpha(a));
  }

  private bodyColor(): string {
    return colorWithAlphaHex(this.tintRgbHex(), glassBodyAlpha(this.effectiveAlpha()));
  }

  build() {
    Column() {
      Stack({ alignContent: Alignment.TopStart }) {
        Column() {
          this.content()
        }
        .width(this.innerWidth())
        .alignItems(HorizontalAlign.Start)
      }
      .width(this.innerWidth())
      .borderRadius(this.innerCorner())
      .clip(true)
      .backdropBlur(this.shouldBlur() ? this.tier.blur : 0)
      .linearGradient({
        angle: 135,
        colors: [
          [this.topSheenColor(), 0],
          [this.bodyColor(), 0.48],
          [this.bodyColor(), 1]
        ]
      })
    }
    .width(this.outerWidth())
    .padding(WotaStroke.GLASS)
    .borderRadius(this.corner)
    .clip(true)
    .linearGradient({
      angle: 135,
      colors: [
        [this.rimPrimary(), 0],
        [this.rimMid(), 0.38],
        [this.rimMidFade(), 0.72],
        [this.rimBounce(), 1]
      ]
    })
    .constraintSize({
      minHeight: this.minHeightVp > 0 ? this.minHeightVp : 0,
      maxWidth: this.maxWidthVp > 0 ? this.maxWidthVp : 100000
    })
  }
}

/**
 * 全应用统一二级玻璃小弹窗壳（对应上游 WotaGlassDialog）：
 * - 材质：WotaGlass.regular + 24vp 圆角 + 深蓝黑 tint #10151F（0.56 alpha）+ 顶弧镜面光；
 * - 尺寸按窗口宽度自适应收敛在 minWidth..maxWidth 之间；
 * - 三档动效与减少动效由 MotionModeStore / MotionSpec / menuMotionParamsFor 驱动。
 */
@Component
export struct WotaGlassDialog {
  onDismiss: () => void = (): void => {};
  minWidth: number = 240;
  maxWidth: number = 304;
  dismissOnClickOutside: boolean = true;
  @BuilderParam content: () => void = wotaGlassDialogEmptyContent;
  @State private appearProgress: number = 1;
  private motion: MotionSpec = new MotionSpec(MotionMode.FLUENT, 1, false);
  private params: WotaMenuMotionParams = menuMotionParamsFor(this.motion);
  private panelW: number = 240;
  private played: boolean = false;

  aboutToAppear(): void {
    this.panelW = this.computePanelWidth();
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
    this.params = menuMotionParamsFor(this.motion);
    this.appearProgress = this.params.animateEntrance ? 0 : 1;
  }

  private computePanelWidth(): number {
    let usable: number = this.maxWidth;
    try {
      const d: display.Display = display.getDefaultDisplaySync();
      const density: number = d.densityPixels > 0 ? d.densityPixels : 1;
      const widthDp: number = d.width / density;
      usable = Math.max(120, widthDp - 40);
    } catch (e) {
      usable = this.maxWidth;
    }
    return Math.min(this.maxWidth, Math.max(this.minWidth, usable));
  }

  private playEntrance(): void {
    if (this.played || !this.params.animateEntrance) {
      this.appearProgress = 1;
      return;
    }
    this.played = true;
    const timing: MotionTiming = this.motion.floatTiming;
    this.getUIContext().animateTo({
      duration: motionTimingDurationMs(timing),
      curve: motionTimingCurve(timing)
    }, (): void => {
      this.appearProgress = 1;
    });
  }

  private currentScale(): number {
    return this.params.initialScale + (1 - this.params.initialScale) * this.appearProgress;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor(WotaColor.SCRIM)
        .onClick((): void => {
          if (this.dismissOnClickOutside) {
            this.onDismiss();
          }
        })
      Column() {
        WotaGlassSurface({
          tier: WotaGlass.REGULAR,
          corner: WotaShape.MENU,
          tint: '#FF10151F',
          alphaOverride: 0.56,
          borderAlphaOverride: 0.38,
          rimColor: '#FFFFFFFF',
          widthVp: this.panelW
        }) {
          Column() {
            // 顶弧镜面光
            Row() {
              Column()
                .width(Math.max(16, this.panelW - 48))
                .height(1.5)
                .borderRadius(1)
                .linearGradient({
                  angle: 90,
                  colors: [['#00FFFFFF', 0], ['#59FFFFFF', 0.5], ['#00FFFFFF', 1]]
                })
            }
            .width('100%')
            .justifyContent(FlexAlign.Center)
            .padding({ top: 8, bottom: 2 })
            Column() {
              this.content()
            }
            .width('100%')
            .padding(20)
            .alignItems(HorizontalAlign.Start)
          }
          .width('100%')
        }
      }
      .opacity(this.appearProgress)
      .scale({ x: this.currentScale(), y: this.currentScale() })
      .translate({ y: (1 - this.appearProgress) * this.params.riseDp })
      .onAppear((): void => {
        this.playEntrance();
      })
    }
    .width('100%')
    .height('100%')
  }
}
