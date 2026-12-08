package com.wotagei.cam.ui.screen.hos

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.design.xplat.XRadius

/**
 * 纸面三屏（设置 / 相册 / 播放器）的 HarmonyOS 规范。
 *
 * 与录制页共用玻璃材质与圆角体系；这里是三屏各自的尺寸与排版参数。
 * 所有数值为可配置默认值，不写死。
 */
@Immutable
data class PaperScreenMetrics(
    val card: Dp = 20.dp,
    val cardGap: Dp = 16.dp,
    val cardPadding: Dp = 18.dp,
    val rowHeight: Dp = 48.dp,
    val sectionGap: Dp = 30.dp,
    val headerHeight: Dp = 70.dp,
    val glass: Float = 0.62f,
    val dividerAlpha: Float = 0.07f,
)

/** 设置页：两栏卡片，行高 48，开关 44×24，分段 8 圆角。 */
object SettingsScreen {
    val metrics = PaperScreenMetrics()
    const val COLUMNS_MIN_WIDTH_DP = 1180   // 低于此宽度退化为单栏（可配置）
    const val CHECKBOX_DP = 13
    const val SWITCH_TRACK_W = 44
    const val SWITCH_TRACK_H = 24
}

/** 相册：4 列网格，卡片 16 圆角，缩略图 16:9，多选条 20 圆角。 */
object GalleryScreen {
    val metrics = PaperScreenMetrics(card = 16.dp)
    const val COLUMNS_DEFAULT = 4
    const val COLUMNS_MIN = 2
    const val COLUMNS_MAX = 5
    const val THUMB_ASPECT = 16f / 9f
    const val SELECTION_BAR_HEIGHT_DP = 60
    const val SELECTION_BAR_RADIUS_DP = 20
    const val TAB_UNDERLINE_DP = 2
}

/** 播放器：顶栏 64 玻璃、浮动控制卡 24 圆角、进度条 4、A/B 标 2×16。 */
object PlayerScreen {
    val metrics = PaperScreenMetrics(card = 24.dp)
    const val TOP_BAR_HEIGHT_DP = 64
    const val DOCK_HEIGHT_DP = 140
    const val DOCK_RADIUS_DP = 24
    const val DOCK_SIDE_INSET_DP = 100
    const val SEEK_TRACK_DP = 4
    const val SEEK_KNOB_DP = 14
    const val AB_MARK_W = 2
    const val AB_MARK_H = 16
    const val CONTROLS_ROW_GAP_DP = 24

    /** 与既有播放引擎一致：帧步进、倍速、AB、音轨、剪辑、光弧修复入口不变 */
    val controls: List<String> = listOf(
        "帧后退", "播放/暂停", "帧步进", "fps",
        "A", "B", "循环", "清除",
        "单视频循环", "倍速", "镜像", "音轨", "剪辑", "光弧修复",
    )
}

/** 三屏共用的玻璃卡片修饰（与 xplat/GlassSurface 同源）。 */
object PaperCard {
    val radius = XRadius.level7      // 24dp 基准，具体由 PaperScreenMetrics.card 覆盖
    val highlightAlpha = 0.28f
    val borderAlpha = 0.10f
}
