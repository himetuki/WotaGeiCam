package com.wotagei.cam.core

import kotlin.math.ceil
import kotlin.math.floor

/**
 * 预览画面的 2D 局部亮度网格快照（纯 Kotlin，无 Android/Compose 依赖，便于 JVM 单测）。
 *
 * 坐标约定：严格采用**屏幕左上原点行主序**（`row = 0` 为预览内容最顶行，`row = rows - 1` 为最底行；
 * `col = 0` 为预览内容最左列，`col = cols - 1` 为最右列）。
 * 水平镜像与画面旋转由 `GlRenderEngine.drawPass(encoderPass = false)` 提前烘焙进 64×64 FBO；
 * 仅剩的 OpenGL 左下原点 → 屏幕左上原点 Y 轴翻转在 [LumaGridMath.fromGlRgbaBottomUp] 一次性完成。
 *
 * 快照不可变，由 GL 线程经 `@Volatile` 引用替换发布，读侧免锁。
 */
class LumaGrid(
    val cols: Int,
    val rows: Int,
    val values: FloatArray,
) {
    init {
        require(cols > 0 && rows > 0) { "LumaGrid dimensions must be positive: ${cols}x$rows" }
        require(values.size == cols * rows) {
            "LumaGrid values length ${values.size} != ${cols * rows}"
        }
    }

    /** 读取指定格（超界钳制至合法索引），返回 0..1 归一化亮度。 */
    fun at(col: Int, row: Int): Float {
        val c = col.coerceIn(0, cols - 1)
        val r = row.coerceIn(0, rows - 1)
        return values[r * cols + c]
    }

    /** 全画面平均亮度（0..1），复用网格均值避免再遍历一次 64×64 RGBA 缓冲。 */
    fun mean(): Float {
        var sum = 0f
        for (v in values) sum += v
        return (sum / values.size).coerceIn(0f, 1f)
    }
}

/**
 * 录制页逐控件局部明暗自适应纯函数核心：
 * 1. [fromGlRgbaBottomUp]：把 OpenGL `glReadPixels` 读出的左下原点 RGBA 下采样并 Y 翻转成左上原点 2D 网格；
 * 2. [sampleRectLuma]：按控件窗口矩形与预览 FIT 矩形精确加权平均亮度（黑边像素严格按 `0f` 计入）；
 * 3. [hysteresisBright]：独立双阈值滞回，避免亮度在边界附近抖动闪烁。
 */
object LumaGridMath {
    const val DEFAULT_COLS = 16
    const val DEFAULT_ROWS = 16
    const val DEFAULT_EMA_ALPHA = 0.55f

    /** 进入「深色模式（亮背景）」的亮度上限阈值。 */
    const val BRIGHT_ENTER_THRESHOLD = 0.44f

    /** 退回「浅色模式（暗背景）」的亮度下限阈值。 */
    const val BRIGHT_EXIT_THRESHOLD = 0.38f

    /**
     * 将 OpenGL `glReadPixels(GL_RGBA, GL_UNSIGNED_BYTE)` 读出的**左下原点**像素数组
     * 下采样为**屏幕左上原点**的 `cols × rows` 归一亮度网格（Rec.709），并可选逐格做 EMA 平滑。
     */
    fun fromGlRgbaBottomUp(
        rgba: ByteArray,
        srcW: Int,
        srcH: Int,
        cols: Int = DEFAULT_COLS,
        rows: Int = DEFAULT_ROWS,
        prev: LumaGrid? = null,
        emaAlpha: Float = DEFAULT_EMA_ALPHA,
    ): LumaGrid {
        require(srcW > 0 && srcH > 0) { "Source dimensions must be positive: ${srcW}x$srcH" }
        require(cols > 0 && rows > 0) { "Grid dimensions must be positive: ${cols}x$rows" }
        require(rgba.size >= srcW * srcH * 4) {
            "RGBA buffer too small: ${rgba.size} < ${srcW * srcH * 4}"
        }
        val cellCount = cols * rows
        val sums = FloatArray(cellCount)
        val counts = IntArray(cellCount)
        for (glY in 0 until srcH) {
            // OpenGL glReadPixels：glY = 0 是画面最底边，glY = srcH - 1 是画面最顶边；
            // Compose 窗口坐标：screenY = 0 是画面最顶边。
            val screenY = srcH - 1 - glY
            val row = ((screenY * rows) / srcH).coerceIn(0, rows - 1)
            val rowOffset = row * cols
            var byteIdx = glY * srcW * 4
            for (x in 0 until srcW) {
                val col = ((x * cols) / srcW).coerceIn(0, cols - 1)
                val r = rgba[byteIdx].toInt() and 0xFF
                val g = rgba[byteIdx + 1].toInt() and 0xFF
                val b = rgba[byteIdx + 2].toInt() and 0xFF
                val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                val cellIdx = rowOffset + col
                sums[cellIdx] += luma
                counts[cellIdx]++
                byteIdx += 4
            }
        }
        val alpha = emaAlpha.coerceIn(0f, 1f)
        val prevValues = if (prev != null && prev.cols == cols && prev.rows == rows) prev.values else null
        val out = FloatArray(cellCount)
        for (i in 0 until cellCount) {
            val cur = if (counts[i] > 0) (sums[i] / counts[i]).coerceIn(0f, 1f) else 0f
            out[i] = if (prevValues == null) cur else (prevValues[i] * (1f - alpha) + cur * alpha).coerceIn(0f, 1f)
        }
        return LumaGrid(cols = cols, rows = rows, values = out)
    }

    /**
     * 按控件在窗口中的矩形 `(rectLeft, rectTop, rectRight, rectBottom)` 与预览内容 FIT 矩形
     * `(previewLeft, previewTop, previewRight, previewBottom)` 计算该控件背后的真实平均亮度（0..1）：
     * - `grid == null`（如 DIRECT 模式无 GL 采样）或空矩形 → 返回 `0f`（暗背景 → 浅色模式）；
     * - 超出预览内容区的黑边像素严格按 `luma = 0f` 计入；
     * - 跨黑边/画面边界的控件按实际重叠面积加权平均；完全在黑边上的恒返回 `0f`。
     */
    fun sampleRectLuma(
        rectLeft: Float,
        rectTop: Float,
        rectRight: Float,
        rectBottom: Float,
        previewLeft: Float,
        previewTop: Float,
        previewRight: Float,
        previewBottom: Float,
        grid: LumaGrid?,
    ): Float {
        if (grid == null) return 0f
        val rectW = rectRight - rectLeft
        val rectH = rectBottom - rectTop
        if (rectW <= 0f || rectH <= 0f) return 0f
        val previewW = previewRight - previewLeft
        val previewH = previewBottom - previewTop
        if (previewW <= 0f || previewH <= 0f) return 0f

        val ix0 = maxOf(rectLeft, previewLeft)
        val iy0 = maxOf(rectTop, previewTop)
        val ix1 = minOf(rectRight, previewRight)
        val iy1 = minOf(rectBottom, previewBottom)
        if (ix1 <= ix0 || iy1 <= iy0) return 0f

        val gx0 = ((ix0 - previewLeft) / previewW * grid.cols).coerceIn(0f, grid.cols.toFloat())
        val gx1 = ((ix1 - previewLeft) / previewW * grid.cols).coerceIn(0f, grid.cols.toFloat())
        val gy0 = ((iy0 - previewTop) / previewH * grid.rows).coerceIn(0f, grid.rows.toFloat())
        val gy1 = ((iy1 - previewTop) / previewH * grid.rows).coerceIn(0f, grid.rows.toFloat())
        if (gx1 <= gx0 || gy1 <= gy0) return 0f

        val cStart = floor(gx0).toInt().coerceIn(0, grid.cols - 1)
        val cEnd = (ceil(gx1).toInt() - 1).coerceIn(cStart, grid.cols - 1)
        val rStart = floor(gy0).toInt().coerceIn(0, grid.rows - 1)
        val rEnd = (ceil(gy1).toInt() - 1).coerceIn(rStart, grid.rows - 1)

        var weightedSum = 0f
        var gridArea = 0f
        for (r in rStart..rEnd) {
            val h = (minOf(gy1, (r + 1).toFloat()) - maxOf(gy0, r.toFloat())).coerceAtLeast(0f)
            if (h <= 0f) continue
            for (c in cStart..cEnd) {
                val w = (minOf(gx1, (c + 1).toFloat()) - maxOf(gx0, c.toFloat())).coerceAtLeast(0f)
                if (w <= 0f) continue
                val cellArea = w * h
                weightedSum += grid.at(c, r) * cellArea
                gridArea += cellArea
            }
        }
        if (gridArea <= 1e-6f) return 0f
        val interMean = weightedSum / gridArea
        // 超出预览内容区的黑边像素按 luma = 0f 面积加权
        val coverage = (((ix1 - ix0) * (iy1 - iy0)) / (rectW * rectH)).coerceIn(0f, 1f)
        return (interMean * coverage).coerceIn(0f, 1f)
    }

    /**
     * 独立滞回状态转移：
     * - 当前为浅色模式（暗背景 `prevBright = false`）时，仅当 `luma > enterBright` 切入深色模式；
     * - 当前为深色模式（亮背景 `prevBright = true`）时，仅当 `luma <= exitBright` 退回浅色模式。
     */
    fun hysteresisBright(
        prevBright: Boolean,
        luma: Float,
        enterBright: Float = BRIGHT_ENTER_THRESHOLD,
        exitBright: Float = BRIGHT_EXIT_THRESHOLD,
    ): Boolean = if (prevBright) luma > exitBright else luma > enterBright
}
