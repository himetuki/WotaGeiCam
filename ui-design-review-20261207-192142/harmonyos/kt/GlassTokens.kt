package com.wotagei.cam.ui.design.hos

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * HarmonyOS Next 材质与尺寸令牌。
 *
 * 只描述画面，不参与录制 / 播放 / 相册的业务逻辑。
 * 所有数值都是**可配置默认值**：调用方或后续批次可以整体替换，不写死在组件里。
 */
@Immutable
data class GlassMaterial(
    val name: String,
    val alpha: Float,
    val blurRadius: Dp,
    val highlightAlpha: Float = 0.30f,
    val borderAlpha: Float = 0.20f,
)

object Glass {
    /** 边缘读数底衬、工具胶囊 */
    val thin = GlassMaterial("thin", alpha = 0.28f, blurRadius = 20.dp)

    /** 控件弹窗、半模态 */
    val regular = GlassMaterial("regular", alpha = 0.42f, blurRadius = 32.dp)

    /** 录制 Dock、长文弹窗 */
    val thick = GlassMaterial("thick", alpha = 0.58f, blurRadius = 40.dp)

    /** 设置页卡片、强对比文本 */
    val ultra = GlassMaterial("ultra", alpha = 0.72f, blurRadius = 48.dp)

    /** 画布审阅稿用的等效实底，落地时不使用 */
    const val REVIEW_SOLID_ALPHA = 0.94f
}

/** 官方 corner_radius Token 子集。 */
object HosRadius {
    val level1 = 2.dp
    val level2 = 4.dp
    val level3 = 6.dp
    val level4 = 8.dp
    val level5 = 12.dp
    val level6 = 16.dp
    val level7 = 24.dp

    /** 弹窗 / 半模态：超大圆角 */
    val sheet = 32.dp
}

/** 弹窗尺寸与内距。 */
@Immutable
data class PopupMetrics(
    val width: Dp,
    val minHeight: Dp = 320.dp,
    val maxHeightFraction: Float = 0.90f,
    val padding: Dp = 20.dp,
    val sectionGap: Dp = 24.dp,
    val rowHeight: Dp = 48.dp,
    val compactRowHeight: Dp = 40.dp,
    val corner: Dp = HosRadius.sheet,
    val anchorGap: Dp = 8.dp,
)

object Popups {
    /** 录制页：尽量窄，少遮挡取景器 */
    val recording = PopupMetrics(width = 340.dp)

    /** 播放页：避开画面中心 */
    val player = PopupMetrics(width = 380.dp)

    /** 相册 / 设置 */
    val paper = PopupMetrics(width = 440.dp)

    /** 极窄场景（单项读数、开关） */
    val compact = PopupMetrics(width = 320.dp, rowHeight = 40.dp)
}

/** 星环视觉参数。 */
@Immutable
data class RingSpec(
    val planetDiameter: Dp = 56.dp,
    val ringDiameter: Dp = 88.dp,
    val ringStroke: Dp = 3.dp,
    val gapDegrees: Float = 24f,
    val maxRingLayers: Int = 2,
)

object StarRing {
    val dock = RingSpec()
}

/** 文字层级（行高倍数按官方口径）。 */
@Immutable
data class HosText(
    val size: Int,
    val lineHeightMultiple: Float,
)

object HosType {
    val title = HosText(15, 1.35f)
    val label = HosText(10, 1.35f)
    val body = HosText(11, 1.55f)
    val value = HosText(10, 1.15f)
    val note = HosText(9, 1.55f)
}

/** 玻璃描边与高光颜色。 */
object HosInk {
    val highlight = Color(0x4DFFFFFF)
    val border = Color(0x33F6F2EC)
    val divider = Color(0x14F6F2EC)
    val pressWash = Color(0x0FF6F2EC)
}
