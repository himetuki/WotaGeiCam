/**
 * WotaGeiCam · HarmonyOS ArkUI 玻璃 Dock 骨架。
 *
 * 与三端共用令牌一致：520×88、圆角 32、三段等距、左镜头 / 中录制 / 右相册。
 * 只描述结构、材质与动效，不改动既有录制业务。
 */
@Entry
@Component
struct GlassDock {
  // 共用令牌（与 xplat/kt/PlatformTokens.kt 同名字段）
  private dockWidth: number = 420   // 原 520，宽 −19%
  private dockHeight: number = 88
  private corner: number = 32
  private padding: number = 14      // 原 20
  private planet: number = 56
  private ring: number = 88
  private ringStroke: number = 3

  @State recording: boolean = false
  @State segmentRemaining: number = 1.0

  build() {
    Row() {
      this.sideSlot('广角', '13mm')
      this.planetButton()
      this.sideSlot('相册', '')
    }
    .width(this.dockWidth)
    .height(this.dockHeight)
    .padding(this.padding)
    .justifyContent(FlexAlign.SpaceBetween)
    .alignItems(VerticalAlign.Center)
    .borderRadius(this.corner)
    // 三端共用：玻璃 alpha 0.58 + 40vp 模糊
    .backgroundBlurStyle(BlurStyle.COMPONENT_THICK)
    .backgroundColor(Color.Transparent)
    .border({ width: 1, color: '#33F6F2EC' })
    // 动效：Dock 0.42s / 阻尼 0.88
    .animation({ curve: springMotion(0.42, 0.88) })
  }

  @Builder
  sideSlot(title: string, sub: string) {
    Column() {
      Text(title).fontSize(11).fontColor('#F6F2EC').fontWeight(FontWeight.Medium)
      if (sub.length > 0) {
        Text(sub).fontSize(8).fontColor('#B4ADA4')
      }
    }
    .width(64)          // 原 72
    .height(48)
    .justifyContent(FlexAlign.Center)
    .borderRadius(24)
    .backgroundBlurStyle(BlurStyle.COMPONENT_ULTRA_THIN)
  }

  @Builder
  planetButton() {
    Stack() {
      // 星环：缺口 24°，最多 2 层
      Circle()
        .width(this.ring)
        .height(this.ring)
        .fill(Color.Transparent)
        .stroke('#FF6A3D')
        .strokeWidth(this.ringStroke)
      // 行星
      Circle()
        .width(this.planet)
        .height(this.planet)
        .fill('#FF4D4F')
    }
    .onClick(() => { this.recording = !this.recording })
    // 按压 0.18s / 阻尼 0.90；起录扩散只播一次 420ms
    .animation({ curve: springMotion(0.18, 0.90) })
  }
}
