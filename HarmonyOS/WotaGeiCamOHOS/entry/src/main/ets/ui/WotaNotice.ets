/**
 * 全应用统一提示与状态承载件（上游 Android ui/design/Notice.kt 直译，画布 13/14/81/82/84/85）。
 *
 * - WotaNotice：glassRegular、圆角 16、最小高 40、最大宽 420、左 14/上下 8 内距、8vp 语义色点/14vp 图标、11fp 白字；
 * - WotaNoticeStack：最多可见 2 条、间距 8vp、默认停留 2600ms、按当前动效档（MotionSpec.toastRiseDp / floatTiming）进离场；
 * - WotaBanner：最小高 44、圆角 12、14% 语义色底 + 50% 描边、左侧点/图标 + 文案 + 右侧动作；
 * - WotaInlineNote：左 3vp 圆角竖条 + 9.5fp 正文、最多 3 行；
 * - WotaFullState：居中 48 图标 + 标题 + 正文 + 可选强调按钮（最小高 48、圆角 16）。
 */
import { common } from '@kit.AbilityKit';
import { colorWithAlphaHex } from '../core/GlassModel';
import { MotionMode, MotionSpec, MotionTiming } from '../core/MotionSpec';
import {
  NoticeSpec, NoticeTone, WotaNoticeData, noticeToneColor, trimVisibleNotices
} from '../core/NoticeModel';
import { WotaColor, WotaShape, WotaStroke, WotaType } from './WotaTokens';
import { WotaGlass, WotaGlassSurface, motionTimingCurve, motionTimingDurationMs, readAppMotion } from './WotaGlass';

/** 统一提示条（纯展示、不拦截触摸） */
@Component
export struct WotaNotice {
  @Prop text: string = '';
  @Prop tone: NoticeTone = NoticeTone.NEUTRAL;
  @Prop maxLines: number = 2;
  /** 可选 14vp 图标字形（空 = 8vp 状态圆点） */
  iconGlyph: string = '';

  build() {
    Column() {
      WotaGlassSurface({
        tier: WotaGlass.REGULAR,
        corner: WotaShape.LEVEL6,
        tint: WotaColor.SURFACE,
        minHeightVp: NoticeSpec.NOTICE_MIN_HEIGHT,
        maxWidthVp: NoticeSpec.NOTICE_MAX_WIDTH
      }) {
        Row({ space: 8 }) {
          if (this.iconGlyph !== '') {
            Text(this.iconGlyph)
              .fontSize(12)
              .fontColor(noticeToneColor(this.tone))
              .width(14)
              .height(14)
              .textAlign(TextAlign.Center)
              .maxLines(1)
          } else {
            Stack({ alignContent: Alignment.Center }) {
              Column()
                .width(8)
                .height(8)
                .borderRadius(4)
                .backgroundColor(noticeToneColor(this.tone))
            }
            .width(14)
            .height(14)
          }
          Text(this.text)
            .fontSize(WotaType.LABEL_FP)
            .fontColor(WotaColor.TEXT_HI)
            .maxLines(this.maxLines)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)
        }
        .constraintSize({ minHeight: NoticeSpec.NOTICE_MIN_HEIGHT })
        .padding({ left: 14, right: 14, top: 8, bottom: 8 })
        .alignItems(VerticalAlign.Center)
      }
    }
    .hitTestBehavior(HitTestMode.None)
  }
}

/** 单条提示生命周期（独立进场 + 停留 durationMs + 退场后回 onExpire） */
@Component
struct WotaNoticeStackItem {
  item: WotaNoticeData = new WotaNoticeData(0, '');
  durationMs: number = NoticeSpec.DEFAULT_DURATION_MS;
  onExpire: (key: number) => void = (_key: number): void => {};
  @State private progress: number = 1;
  private riseDp: number = 0;
  private motion: MotionSpec = new MotionSpec();
  private animate: boolean = false;
  private started: boolean = false;
  private expired: boolean = false;
  private holdTimer: number = -1;
  private exitTimer: number = -1;

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
    this.riseDp = this.motion.toastRiseDp;
    this.animate = this.motion.magneticEnabled && this.motion.mode !== MotionMode.PLAIN && this.motion.toastRiseDp > 0;
    this.progress = this.animate ? 0 : 1;
  }

  aboutToDisappear(): void {
    this.clearTimers();
  }

  private clearTimers(): void {
    if (this.holdTimer >= 0) {
      clearTimeout(this.holdTimer);
      this.holdTimer = -1;
    }
    if (this.exitTimer >= 0) {
      clearTimeout(this.exitTimer);
      this.exitTimer = -1;
    }
  }

  private startTimeline(): void {
    if (this.started) {
      return;
    }
    this.started = true;
    const timing: MotionTiming = this.motion.floatTiming;
    if (this.animate) {
      this.getUIContext().animateTo({
        duration: motionTimingDurationMs(timing),
        curve: motionTimingCurve(timing)
      }, (): void => {
        this.progress = 1;
      });
    } else {
      this.progress = 1;
    }
    const stayMs: number = this.durationMs > 0 ? this.durationMs : NoticeSpec.DEFAULT_DURATION_MS;
    this.holdTimer = setTimeout((): void => {
      this.holdTimer = -1;
      if (!this.animate) {
        this.finish();
        return;
      }
      const exitMs: number = motionTimingDurationMs(timing);
      this.getUIContext().animateTo({
        duration: exitMs,
        curve: motionTimingCurve(timing)
      }, (): void => {
        this.progress = 0;
      });
      this.exitTimer = setTimeout((): void => {
        this.exitTimer = -1;
        this.finish();
      }, exitMs + 20);
    }, stayMs);
  }

  private finish(): void {
    if (this.expired) {
      return;
    }
    this.expired = true;
    this.clearTimers();
    this.onExpire(this.item.key);
  }

  build() {
    Column() {
      WotaNotice({ text: this.item.text, tone: this.item.tone, maxLines: this.item.maxLines })
    }
    .opacity(this.progress)
    .translate({ y: -(1 - this.progress) * this.riseDp })
    .onAppear((): void => {
      this.startTimeline();
    })
  }
}

/** Toast 堆叠宿主：最多显示 maxVisible 条、间距 8vp、水平居中 */
@Component
export struct WotaNoticeStack {
  @Prop items: Array<WotaNoticeData> = [];
  @Prop durationMs: number = NoticeSpec.DEFAULT_DURATION_MS;
  @Prop maxVisible: number = NoticeSpec.MAX_VISIBLE;
  onExpire: (key: number) => void = (_key: number): void => {};

  build() {
    Column({ space: NoticeSpec.STACK_GAP }) {
      ForEach(trimVisibleNotices(this.items, this.maxVisible), (item: WotaNoticeData): void => {
        WotaNoticeStackItem({
          item: item,
          durationMs: this.durationMs,
          onExpire: this.onExpire
        })
      }, (item: WotaNoticeData): string => `${item.key}`)
    }
    .alignItems(HorizontalAlign.Center)
  }
}

/** 页内常驻 Banner：14% 语义色底 + 50% 描边 + 右侧动作 */
@Component
export struct WotaBanner {
  @Prop text: string = '';
  @Prop tone: NoticeTone = NoticeTone.INFO;
  @Prop actionLabel: string = '';
  @Prop maxLines: number = 2;
  iconGlyph: string = '';
  onAction: () => void = (): void => {};

  private accent(): string {
    return noticeToneColor(this.tone);
  }

  build() {
    Row({ space: 10 }) {
      if (this.iconGlyph !== '') {
        Text(this.iconGlyph)
          .fontSize(14)
          .fontColor(this.accent())
          .width(16)
          .height(16)
          .textAlign(TextAlign.Center)
          .maxLines(1)
      } else {
        Stack({ alignContent: Alignment.Center }) {
          Column()
            .width(8)
            .height(8)
            .borderRadius(4)
            .backgroundColor(this.accent())
        }
        .width(14)
        .height(14)
      }
      Text(this.text)
        .fontSize(WotaType.CHIP_FP)
        .fontColor(WotaColor.TEXT_HI)
        .maxLines(this.maxLines)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .layoutWeight(1)
      if (this.actionLabel !== '') {
        Text(this.actionLabel)
          .fontSize(WotaType.CAPTION_FP)
          .fontWeight(WotaType.LABEL_WEIGHT)
          .fontColor(this.accent())
          .maxLines(1)
          .constraintSize({ minHeight: NoticeSpec.BANNER_MIN_HEIGHT })
          .padding({ left: 10, right: 10, top: 6, bottom: 6 })
          .borderRadius(WotaShape.CHIP)
          .onClick((): void => {
            this.onAction();
          })
      }
    }
    .width('100%')
    .constraintSize({ minHeight: NoticeSpec.BANNER_MIN_HEIGHT })
    .padding({ left: 14, right: 14, top: 8, bottom: 8 })
    .alignItems(VerticalAlign.Center)
    .borderRadius(WotaShape.LEVEL5)
    .backgroundColor(colorWithAlphaHex(this.accent(), 0.14))
    .border({ width: WotaStroke.GLASS, color: colorWithAlphaHex(this.accent(), 0.50) })
  }
}

/** 面板内说明条：左 3vp 圆角竖条 + 9.5fp 正文、最多 3 行 */
@Component
export struct WotaInlineNote {
  @Prop text: string = '';
  @Prop tone: NoticeTone = NoticeTone.NEUTRAL;
  @Prop maxLines: number = 3;

  build() {
    Text(this.text)
      .fontSize(WotaType.LABEL_FP * (9.5 / 11))
      .lineHeight(WotaType.LABEL_LINE * (9.5 / 11))
      .fontColor(WotaColor.TEXT_MID)
      .maxLines(this.maxLines)
      .textOverflow({ overflow: TextOverflow.Ellipsis })
      .width('100%')
      .padding({ left: 8, top: 1, bottom: 1 })
      .border({
        width: { left: 3 },
        color: colorWithAlphaHex(noticeToneColor(this.tone), 0.85)
      })
      .borderRadius({ topLeft: 2, bottomLeft: 2 })
  }
}

/** 整页不可用 FullState：居中 48 图标 + 标题 + 正文 + 可选强调按钮 */
@Component
export struct WotaFullState {
  @Prop iconGlyph: string = '!';
  @Prop title: string = '';
  @Prop body: string = '';
  @Prop actionLabel: string = '';
  tone: NoticeTone = NoticeTone.NEUTRAL;
  onAction: () => void = (): void => {};

  build() {
    Column({ space: 12 }) {
      Text(this.iconGlyph)
        .fontSize(36)
        .fontColor(noticeToneColor(this.tone))
        .width(NoticeSpec.FULL_STATE_ICON_SIZE)
        .height(NoticeSpec.FULL_STATE_ICON_SIZE)
        .textAlign(TextAlign.Center)
        .maxLines(1)
      Text(this.title)
        .fontSize(15)
        .fontWeight('700')
        .fontColor(WotaColor.TEXT_HI)
        .textAlign(TextAlign.Center)
        .maxLines(3)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      if (this.body !== '') {
        Text(this.body)
          .fontSize(WotaType.LABEL_FP)
          .fontColor(WotaColor.TEXT_MID)
          .textAlign(TextAlign.Center)
          .maxLines(4)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      if (this.actionLabel !== '') {
        Text(this.actionLabel)
          .fontSize(WotaType.CHIP_FP)
          .fontColor(WotaColor.TEXT_HI)
          .constraintSize({ minHeight: 48 })
          .padding({ left: 20, right: 20, top: 10, bottom: 10 })
          .borderRadius(WotaShape.LEVEL6)
          .backgroundColor(WotaColor.ACCENT)
          .maxLines(1)
          .onClick((): void => {
            this.onAction();
          })
      }
    }
    .alignItems(HorizontalAlign.Center)
  }
}
