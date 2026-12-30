/**
 * 液态开关 WotaSwitch——上游 ui/design/WotaSwitch.kt 的 ArkUI 版（2026-12-21 光学黑玻璃改造）。
 *
 * 形态口径：64×32 轨道、25 球、3.5 内距；状态由轨道承载（开=WotaColor.BRAND 蓝轨+白球，关=灰轨）；
 * - PLAIN：零动画直达（瞬时落位），按压缩放 motion.pressScale（0.98）；
 * - FLUENT：415ms WotaEasing S 曲线落位，按压缩放 0.97；
 * - LIQUID：沿用 Bencho 液态手势开关语义——拖动过中点即翻转（不按终点判定）、松手速度继承弹簧
 *   （curves.springCurve 换算面）+ 沿运动方向轻拉伸（scaleX/scaleY）。
 *
 * 平台映射（登记）：ArkUI Row 轨道 + Column 圆角球（API 20 兼容，不使用 Circle.fill）+ animateTo。
 */
import { common } from '@kit.AbilityKit';
import { curves } from '@kit.ArkUI';
import { LiquidSpring, LiquidSpringSpec } from '../core/LiquidSpring';
import {
  MotionCurveKind, MotionMode, MotionSpec, MotionTiming, parseMotionMode
} from '../core/MotionSpec';
import { MotionModeStore } from './SettingsStore';
import { WotaColor, WotaEasing } from './WotaTokens';
import { motionTimingCurve } from './WotaGlass';

@Component
export struct WotaSwitch {
  /** 受控态：开 = 品牌蓝轨 */
  @Prop @Watch('onCheckedChanged') isOn: boolean = false;
  /** 整行总闸（录制只读弹窗同 PillSlider 的 active 语义） */
  @Prop active: boolean = true;
  onChange: (on: boolean) => void = (_on: boolean): void => {};

  @State private pressScale: number = 1;
  /** 球的渲染位置偏移（0=关位 1=开位；animateTo 弹簧/曲线驱动） */
  @State private ballPos: number = 0;
  /** LIQUID 拖动轻拉伸（沿运动方向拉长、垂直变薄） */
  @State private stretchX: number = 1;
  @State private stretchY: number = 1;
  private dragging: boolean = false;
  private attached: boolean = false;
  private motion: MotionSpec = new MotionSpec();

  private trackWidth: number = 64;
  private trackHeight: number = 32;
  private ball: number = 25;
  private inset: number = 3.5;

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    const raw: string = ctx !== undefined ? MotionModeStore.read(ctx) : 'FLUENT';
    this.motion = new MotionSpec(parseMotionMode(raw), 1, false);
    this.ballPos = this.isOn ? 1 : 0;
    this.attached = true;
  }

  /** 球行程（关位左缘 → 开位左缘） */
  private travel(): number {
    return this.trackWidth - this.ball - 2 * this.inset;
  }

  private onCheckedChanged(): void {
    if (!this.dragging) {
      this.settle(0);
    }
  }

  /**
   * 按当前动效档落位：
   * - PLAIN / reduced：零动画直达；
   * - FLUENT：415ms WotaEasing S 曲线；
   * - LIQUID：速度继承弹簧（curves.springCurve(velocity, mass, stiffness, damping)，与 springMotion 同物理源）。
   */
  private settle(velocityVpPerS: number = 0): void {
    const target: number = this.isOn ? 1 : 0;
    if (!this.attached || this.motion.mode === MotionMode.PLAIN || this.motion.durationMs === 0) {
      this.ballPos = target;
      return;
    }
    if (this.ballPos === target) {
      return;
    }
    if (this.motion.mode === MotionMode.FLUENT) {
      this.getUIContext().animateTo({
        duration: this.motion.durationMs,
        curve: curves.cubicBezierCurve(WotaEasing.X1, WotaEasing.Y1, WotaEasing.X2, WotaEasing.Y2)
      }, (): void => {
        this.ballPos = target;
      });
      return;
    }
    const spec: LiquidSpringSpec = LiquidSpring.OFFSET;
    const curve: ICurve = curves.springCurve(velocityVpPerS, 1,
      LiquidSpring.stiffnessOf(spec.response), LiquidSpring.dampingCoeffOf(spec.response, spec.damping));
    this.getUIContext().animateTo({ duration: 350, curve: curve }, (): void => {
      this.ballPos = target;
    });
  }

  /** 按压回弹（PLAIN 瞬时到 0.98；FLUENT/LIQUID 按 pressTiming） */
  private animatePress(target: number): void {
    if (!this.attached || this.motion.mode === MotionMode.PLAIN || this.motion.durationMs === 0) {
      this.pressScale = target;
      return;
    }
    const timing: MotionTiming = this.motion.pressTiming;
    this.getUIContext().animateTo({
      duration: timing.kind === MotionCurveKind.SPRING ? 200 : Math.max(1, timing.durationMs),
      curve: motionTimingCurve(timing)
    }, (): void => {
      this.pressScale = target;
    });
  }

  /** LIQUID 轻拉伸：速度越大沿运动方向越长、垂直越薄（上限 1.144 倍） */
  private updateStretch(velocityX: number): void {
    if (this.motion.mode !== MotionMode.LIQUID) {
      return;
    }
    const speed: number = Number.isFinite(velocityX) ? Math.abs(velocityX) : 0;
    const len: number = 1 + Math.min(0.4, speed / 600) * 0.36;
    this.stretchX = len;
    this.stretchY = 1 / len;
  }

  private resetStretch(): void {
    if (this.motion.mode !== MotionMode.LIQUID) {
      return;
    }
    if (this.stretchX === 1 && this.stretchY === 1) {
      return;
    }
    if (!this.attached) {
      this.stretchX = 1;
      this.stretchY = 1;
      return;
    }
    this.getUIContext().animateTo({
      duration: 150,
      curve: curves.springMotion(LiquidSpring.OFFSET.response, LiquidSpring.OFFSET.damping)
    }, (): void => {
      this.stretchX = 1;
      this.stretchY = 1;
    });
  }

  /** 拖动过中点即翻转（不按终点判定）：球当前渲染位置 + 手指增量过轨道中线 */
  private flipAtMidpoint(offsetX: number): void {
    const rendered: number = this.inset + this.ballPos * this.travel() + this.ball / 2 + offsetX;
    const next: boolean = rendered >= this.trackWidth / 2;
    if (next !== this.isOn) {
      this.onChange(next);
    }
  }

  build() {
    Row() {
      Column()
        .width(this.ball)
        .height(this.ball)
        .borderRadius(this.ball / 2)
        .backgroundColor(Color.White)
        .shadow({ radius: 4, color: '#33000000', offsetY: 1 })
        .margin({ left: this.inset + this.ballPos * this.travel() })
        .scale({ x: this.stretchX, y: this.stretchY })
    }
    .width(this.trackWidth)
    .height(this.trackHeight)
    .borderRadius(this.trackHeight / 2)
    .backgroundColor(this.isOn ? WotaColor.BRAND : '#33FFFFFF')
    .scale({ x: this.pressScale, y: this.pressScale })
    .enabled(this.active)
    .gesture(
      PanGesture({ fingers: 1, direction: PanDirection.Horizontal, distance: 2 })
        .onActionStart((_e: GestureEvent) => {
          this.dragging = true;
          this.animatePress(this.motion.pressScale);
        })
        .onActionUpdate((e: GestureEvent) => {
          this.updateStretch(e.velocityX);
          this.flipAtMidpoint(e.offsetX);
        })
        .onActionEnd((e: GestureEvent) => {
          this.dragging = false;
          this.resetStretch();
          this.animatePress(1);
          // 速度继承：松手速度直接进弹簧（vp/s；方向即拖动方向）
          this.settle(e.velocityX);
        })
        .onActionCancel((e: GestureEvent) => {
          this.dragging = false;
          this.resetStretch();
          this.animatePress(1);
          this.settle(e !== undefined ? e.velocityX : 0);
        })
    )
    .onClick((): void => {
      if (!this.dragging) {
        this.onChange(!this.isOn);
        if (this.motion.mode === MotionMode.LIQUID) {
          // 点击切换也走显式落位（watch 会兜底，这里确保无父回灌时也落位）
          this.settle(0);
        }
      }
    })
  }
}
