package com.wotagei.cam.ui.design.xplat

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 三端共用令牌。
 *
 * 本文件不依赖任何平台实现：Android 用 Compose 读取，HarmonyOS / iOS 由
 * 各自代码按同名字段取值（见 xplat/arkts、xplat/swift）。
 *
 * 所有数值都是**可配置默认值**，不写死在组件里。
 */
enum class Platform { ANDROID, HARMONYOS, IOS }

@Immutable
data class GlassTier(
    val alpha: Float,
    val blurDp: Dp,
    /** 平台无法做实时模糊时的回退不透明度 */
    val fallbackAlpha: Float,
)

object XGlass {
    val thin = GlassTier(alpha = 0.28f, blurDp = 20.dp, fallbackAlpha = 0.72f)
    val regular = GlassTier(alpha = 0.42f, blurDp = 32.dp, fallbackAlpha = 0.82f)
    val thick = GlassTier(alpha = 0.58f, blurDp = 40.dp, fallbackAlpha = 0.90f)
    val ultra = GlassTier(alpha = 0.72f, blurDp = 48.dp, fallbackAlpha = 0.96f)

    const val HIGHLIGHT_ALPHA = 0.30f
    const val BORDER_ALPHA = 0.20f
    const val MAX_LAYERS = 2
}

/** 圆角：三端共用一套档位，弹窗取 sheet。 */
object XRadius {
    val level1 = 2.dp
    val level2 = 4.dp
    val level3 = 6.dp
    val level4 = 8.dp
    val level5 = 12.dp
    val level6 = 16.dp
    val level7 = 24.dp
    val sheet = 32.dp
}

/** Dock 与星环几何。 */
@Immutable
data class DockMetrics(
    /**
     * Dock 总宽（可配置）。默认 420dp：由 520dp 收窄 19%，
     * 高度、控件数量与顺序、图标文字、交互均不变。
     */
    val width: Dp = 420.dp,
    val height: Dp = 88.dp,
    val corner: Dp = 32.dp,
    /** 横向内边距（可配置）。默认 14dp，原 20dp。 */
    val padding: Dp = 14.dp,
    /** 侧槽宽度（可配置）。默认 64dp，原 72dp；高度保持 48dp。 */
    val sideSlotWidth: Dp = 64.dp,
    val sideSlotHeight: Dp = 48.dp,
    /**
     * 侧槽与录制键之间的横向间距（派生值，可配置）。
     * 由 `(width - 2*padding - 2*sideSlotWidth - ringDiameter) / 2` 得到，默认 88dp。
     */
    val slotGap: Dp = 88.dp,
    val planetDiameter: Dp = 56.dp,
    val ringDiameter: Dp = 88.dp,
    val ringStroke: Dp = 3.dp,
    val ringGapDegrees: Float = 24f,
    val maxRingLayers: Int = 2,
)

/** 弹窗尺寸：按场景取，允许各端在区间内微调。 */
@Immutable
data class PopupMetrics(
    val width: Dp,
    val minHeight: Dp = 320.dp,
    val maxHeightFraction: Float = 0.90f,
    val padding: Dp = 20.dp,
    val sectionGap: Dp = 24.dp,
    val rowHeight: Dp = 48.dp,
    val compactRowHeight: Dp = 40.dp,
    val corner: Dp = XRadius.sheet,
    val anchorGap: Dp = 8.dp,
)

object XPopups {
    val recording = PopupMetrics(width = 340.dp)
    val player = PopupMetrics(width = 380.dp)
    val paper = PopupMetrics(width = 440.dp)
    val compact = PopupMetrics(width = 320.dp, rowHeight = 40.dp)
}

/** 动效：以 response / dampingFraction 表达，三端 API 各自映射。 */
@Immutable
data class SpringSpec(val response: Float, val dampingFraction: Float)

object XMotion {
    val press = SpringSpec(0.18f, 0.90f)
    val popup = SpringSpec(0.32f, 0.82f)
    val sheet = SpringSpec(0.38f, 0.86f)
    val dock = SpringSpec(0.42f, 0.88f)

    const val STAGGER_STEP_MS = 20
    const val STAGGER_ITEM_MS = 180
    const val STAGGER_CAP_MS = 240
}

/** 平台差异：只影响材质与容器，不影响几何与动效参数。 */
@Immutable
data class PlatformDelta(
    val platform: Platform,
    val materialApi: String,
    val fallback: String,
    val popupContainer: String,
    val motionApi: String,
)

object XPlatform {
    val deltas = listOf(
        PlatformDelta(
            Platform.ANDROID,
            materialApi = "Modifier.blur(radius) — API 31+",
            fallback = "低于 API 31 使用 fallbackAlpha 实底",
            popupContainer = "Dialog / ModalBottomSheet",
            motionApi = "spring(stiffness = K / response², dampingRatio)",
        ),
        PlatformDelta(
            Platform.HARMONYOS,
            materialApi = "backgroundBlurStyle(BlurStyle.COMPONENT_THICK)",
            fallback = "BlurStyle.NONE + fallbackAlpha 实底",
            popupContainer = "bindSheet（最小 320vp，默认宽 400vp）",
            motionApi = "springMotion(response, dampingFraction)",
        ),
        PlatformDelta(
            Platform.IOS,
            materialApi = ".glassEffect(.regular) / .ultraThinMaterial",
            fallback = "Reduce Transparency → .regularMaterial",
            popupContainer = ".sheet + .presentationDetents",
            motionApi = ".spring(response:dampingFraction:)",
        ),
    )

    /** Compose 侧换算常量，可配置。 */
    const val SPRING_K = 34f
}
