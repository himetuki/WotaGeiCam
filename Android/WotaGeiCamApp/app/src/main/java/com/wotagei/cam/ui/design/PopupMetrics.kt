package com.wotagei.cam.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 弹窗尺寸与内距（设计规范 §3 / 画布 04 · 2026-12-21 全界面改造）。
 *
 * 统一口径：
 * - 内边距 20vp、分区间距 24vp、行高 48vp（紧凑行 40vp）、圆角 32vp、尖角距触发控件 8vp；
 * - 录制页 320–380vp（尽量窄，少遮挡取景器）→ 默认 [Popups.recording] = 340；
 * - 播放页 360–420vp（避开画面中心）→ 默认 [Popups.player] = 380；
 * - 相册/设置 400–560vp → 默认 [Popups.paper] = 440；
 * - 极窄场景 320vp（[Popups.compact]）；
 * - 半模态最小高 320vp、最大高 = 屏幕短边 90%（[PopupMetrics.minHeight] / [PopupMetrics.maxHeightFraction]）。
 *
 * 全部数值都是可配置默认值（Q-5 / Q-12）：调用点可显式传不同的 [PopupMetrics]，
 * 不在组件里再写死弹窗宽度。
 */
@Immutable
data class PopupMetrics(
    val width: Dp,
    val minHeight: Dp = 320.dp,
    val maxHeightFraction: Float = 0.90f,
    val padding: Dp = 20.dp,
    val sectionGap: Dp = 24.dp,
    val rowHeight: Dp = 48.dp,
    val compactRowHeight: Dp = 40.dp,
    val corner: Dp = WotaShape.sheet,
    val anchorGap: Dp = 8.dp,
)

object Popups {
    /** 录制页弹窗：尽量窄，少遮挡取景器 */
    val recording = PopupMetrics(width = 340.dp)

    /** 播放页弹窗：避开画面中心 */
    val player = PopupMetrics(width = 380.dp)

    /** 相册 / 设置弹窗 */
    val paper = PopupMetrics(width = 440.dp)

    /** 极窄场景（单项读数、开关） */
    val compact = PopupMetrics(width = 320.dp, rowHeight = 40.dp)
}
