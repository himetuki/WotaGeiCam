package com.wotagei.cam.ui.design

/**
 * 统一响应式纯函数（2026-12-21 全界面适配）：
 * 各屏/弹窗只通过这里把「实际窗口 px / 密度 / 设计宽」换算成可用宽度，避免固定 360/380/400/420dp
 * 在 320/360dp 竖屏或带挖孔窗口直接溢出。
 */
object ResponsiveBreakpoints {
    /** 播放器在窄于该宽度时启用两行顶栏 / 两行底栏（360/411dp 竖屏命中，800dp 横屏不命中）。 */
    const val PLAYER_NARROW_WIDTH_DP: Float = 560f

    /** 弹窗距窗口左右边缘的最小安全缝（与 PillAnchor 的 6dp margin 同源）。 */
    const val POPUP_EDGE_MARGIN_DP: Float = 6f
}

/**
 * 设计宽（如 Pixso 弹窗 360/380/400/420dp）按实际可用窗口宽钳制。
 * @param availableWidthPx 可用窗口/root 宽度（px）；<=1 表示首帧未量到，原样返回设计宽
 * @param density 当前 density（px/dp）
 * @return 实际可用的最大宽度 dp，保证左右各留 [ResponsiveBreakpoints.POPUP_EDGE_MARGIN_DP]
 */
fun clampPopupWidthDp(
    designWidthDp: Float,
    availableWidthPx: Int,
    density: Float,
    marginDp: Float = ResponsiveBreakpoints.POPUP_EDGE_MARGIN_DP,
    minWidthDp: Float = 120f,
): Float {
    if (designWidthDp <= 0f) return 0f
    if (availableWidthPx <= 1 || density <= 0f) return designWidthDp
    val availableDp = availableWidthPx / density
    val maxUsable = (availableDp - marginDp * 2f).coerceAtLeast(minWidthDp)
    return minOf(designWidthDp, maxUsable)
}

/** 播放器窄屏判据：顶栏改两行（主行 + 可横滚动作行）、底栏改两行（进度卡 + 运输组）。 */
fun isNarrowPlayerWidth(widthDp: Float): Boolean =
    widthDp < ResponsiveBreakpoints.PLAYER_NARROW_WIDTH_DP

/**
 * 相册未显式设置列数时的自适应列数：<480dp → 2 列；480–719dp → 3 列；≥720dp → 4 列。
 * 只在用户没有显式点过「列数」chip（prefs 无 KEY_GALLERY_COLUMNS）时生效；显式选择仍优先。
 */
fun galleryAutoColumns(widthDp: Float): Int = when {
    widthDp < 480f -> 2
    widthDp < 720f -> 3
    else -> 4
}
