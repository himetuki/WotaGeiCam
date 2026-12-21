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

/** 相册竖屏/窄屏按可用宽度上限列数的最小可读卡宽（dp，随字体缩放增大）。 */
private fun galleryMinCardWidthDp(fontScale: Float): Float =
    128f + ((fontScale - 1f).coerceAtLeast(0f) * 40f)

private fun galleryPageMarginDp(widthDp: Float): Float = if (widthDp < 480f) 16f else 32f

/** 画布 01 的 4 列卡位止于 x=1552（左 32、右 48）；只在 ≥1200dp 大屏启用，手机对称页边。 */
private fun galleryEndMarginDp(widthDp: Float): Float =
    if (widthDp >= 1200f) 48f else galleryPageMarginDp(widthDp)

private fun galleryColumnGapDp(widthDp: Float): Float = if (widthDp < 480f) 12f else 16f

/** 当前可用宽度下允许的最大列数：由最小可读卡宽与列距推导，绝不把卡片压到看不清。 */
fun galleryMaxColumns(widthDp: Float, fontScale: Float = 1f): Int {
    if (widthDp <= 0f) return 1
    val inner = (widthDp - galleryPageMarginDp(widthDp) - galleryEndMarginDp(widthDp)).coerceAtLeast(1f)
    val gap = galleryColumnGapDp(widthDp)
    val minCard = galleryMinCardWidthDp(fontScale)
    return ((inner + gap) / (minCard + gap)).toInt().coerceIn(1, 5)
}

/** 请求列数（偏好/自动）在当前屏宽下实际可用的列数：只能收窄不能放大。 */
fun galleryEffectiveColumns(requestedColumns: Int, widthDp: Float, fontScale: Float = 1f): Int =
    requestedColumns.coerceIn(1, 5).coerceAtMost(galleryMaxColumns(widthDp, fontScale)).coerceAtLeast(1)

/**
 * 竖屏/窄屏列数 chip 的下一档：只在 2..maxColumns 之间循环；maxColumns<=2 时固定 2。
 * maxColumns>=5 时仍走完整 2→3→4→5→2 档位。
 */
fun nextGalleryColumnsWithin(current: Int, maxColumns: Int): Int {
    val cap = maxColumns.coerceIn(2, 5)
    val tiers = listOf(2, 3, 4, 5).filter { it <= cap }
    val idx = tiers.indexOf(current)
    return if (idx < 0) tiers.first() else tiers[(idx + 1) % tiers.size]
}

/** 相册网格的响应式几何（纯计算，JVM 可直接测）。 */
data class GalleryGridMetrics(
    val columns: Int,
    val pageMarginDp: Float,
    /** 右侧页边（≥1200dp 按画布 01 的 48dp，手机与左侧对称） */
    val endMarginDp: Float,
    val columnGapDp: Float,
    val rowGapDp: Float,
    val topPadDp: Float,
    val bottomPadDp: Float,
    val cardWidthDp: Float,
    val thumbHeightDp: Float,
    val cornerDp: Float,
    val scrimHeightDp: Float,
    val compact: Boolean,
)

/**
 * 按实际网格可用宽度动态给出列数、卡片宽高、圆角与底遮罩高：
 * - 1600dp + 4 列 → 368×207、r16、遮罩 46（与 Pixso 01 逐值一致）；
 * - 800dp + 4 列 → 172×96.75、r8、遮罩 30.96；
 * - 360dp + 4 列偏好 → 收窄到 2 列：158×88.9、r10、遮罩 28.4、标题可用 2 行；
 * - 320dp → 收窄到 2 列：138×77.6、r10、遮罩 24.8。
 */
fun galleryGridMetrics(
    widthDp: Float,
    requestedColumns: Int,
    fontScale: Float = 1f,
): GalleryGridMetrics {
    val safeWidth = widthDp.coerceAtLeast(1f)
    val margin = galleryPageMarginDp(safeWidth)
    val endMargin = galleryEndMarginDp(safeWidth)
    val gap = galleryColumnGapDp(safeWidth)
    val columns = galleryEffectiveColumns(requestedColumns, safeWidth, fontScale)
    val inner = (safeWidth - margin - endMargin).coerceAtLeast(1f)
    val cardWidth = ((inner - gap * (columns - 1)) / columns).coerceAtLeast(48f)
    val thumbHeight = cardWidth * 9f / 16f
    val compact = safeWidth < 520f
    val corner = (cardWidth * 16f / 368f).coerceIn(if (compact) 10f else 8f, 16f)
    val scrim = (thumbHeight * 46f / 207f).coerceIn(24f, 46f)
    return GalleryGridMetrics(
        columns = columns,
        pageMarginDp = margin,
        endMarginDp = endMargin,
        columnGapDp = gap,
        rowGapDp = if (compact) 20f else 28f,
        topPadDp = if (compact) 18f else 26f,
        bottomPadDp = 24f,
        cardWidthDp = cardWidth,
        thumbHeightDp = thumbHeight,
        cornerDp = corner,
        scrimHeightDp = scrim,
        compact = compact,
    )
}
