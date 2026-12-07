package com.wotagei.cam.record

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 归一化画面坐标（像素）；纯模型不依赖 GL/Android。 */
data class WeldPoint(val x: Float, val y: Float)

/**
 * 一帧里提取到的高光弧中心线（按运动方向排序）。
 * [peakLuma] 是弧内最高亮度；低于门限的“弧”只是噪声，不参与焊缝。
 */
data class WeldTrace(
    val points: List<WeldPoint>,
    val widthPx: Float,
    val peakLuma: Int
)

/** 焊到后帧上的一小段弧；[alpha] 两端羽化，[widthPx] 取前后弧宽均值。 */
data class WeldSegment(
    val points: List<WeldPoint>,
    val widthPx: Float,
    val alpha: Float
)

enum class WeldFitKind { LINE, QUAD, CIRCLE, NONE }

/**
 * L3-A 纯模型输出。只描述“该不该焊、焊哪一段”，不含任何 GL 资源。
 *
 * 契约：
 * - [enabled] 为 false 时 [segments] 必须为空；
 * - 不增加帧数、不改 PTS；调用方只能把段画到**后一帧**上；
 * - [gPx] 是前后真实帧之间光弧移动的像素数，`g = v × r`。
 */
data class WeldPlan(
    val enabled: Boolean,
    val gPx: Float,
    val kind: WeldFitKind,
    val residualPx: Float,
    val reason: String,
    val segments: List<WeldSegment>
) {
    companion object {
        fun skip(reason: String, gPx: Float = 0f, kind: WeldFitKind = WeldFitKind.NONE, residualPx: Float = 0f) =
            WeldPlan(false, gPx, kind, residualPx, reason, emptyList())
    }
}

/**
 * L3-A：弧中心线拟合 + 焊缝规划。
 *
 * 只处理**读出缝**：前帧弧末端到后帧弧起点之间，沿前后切线做 Hermite 短段。
 * 背景/暗部不进入模型；本类不产生整帧混合、不复制帧、不改曝光。
 *
 * 门控（任何一条不过都跳过，不造光）：
 * - 两帧弧点均 ≥3、弧宽 >0、峰值亮度 ≥ [minPeakLuma]；
 * - `g < 0.5px`（亚像素，本来不用焊）或 `g > 10px`（会拉出假弧）；
 * - 单帧拟合残差 > [maxResidualPx]；
 * - 端点切线与缝方向夹角 > [maxTangentDeg]。
 */
object ArcWeldPlanner {

    const val MIN_GAP_PX = 0.5f
    const val MAX_GAP_PX = 10.0f
    const val MIN_POINTS = 3
    const val MAX_RESIDUAL_PX = 1.2f
    const val MAX_TANGENT_DEG = 35.0f
    const val DEFAULT_MIN_PEAK_LUMA = 140

    /** 采样步长（像素）：缝 1px 也至少给 2 个点，避免 GL 画不出线段 */
    private const val SAMPLE_STEP_PX = 0.5f

    fun plan(
        prev: WeldTrace?,
        cur: WeldTrace?,
        velocityPxPerMs: Float,
        readoutGapMs: Float,
        minPeakLuma: Int = DEFAULT_MIN_PEAK_LUMA
    ): WeldPlan {
        if (prev == null || cur == null) return WeldPlan.skip("missing-arc")
        if (velocityPxPerMs <= 0f || readoutGapMs <= 0f) return WeldPlan.skip("invalid-motion")
        val g = velocityPxPerMs * readoutGapMs
        if (g < MIN_GAP_PX) return WeldPlan.skip("gap-too-small", g)
        if (g > MAX_GAP_PX) return WeldPlan.skip("gap-too-large", g)
        if (prev.points.size < MIN_POINTS || cur.points.size < MIN_POINTS) {
            return WeldPlan.skip("too-few-points", g)
        }
        if (prev.widthPx <= 0f || cur.widthPx <= 0f) return WeldPlan.skip("zero-width", g)
        if (prev.peakLuma < minPeakLuma || cur.peakLuma < minPeakLuma) {
            return WeldPlan.skip("not-highlight", g)
        }

        val pf = fit(prev.points) ?: return WeldPlan.skip("prev-fit-failed", g)
        val cf = fit(cur.points) ?: return WeldPlan.skip("cur-fit-failed", g)
        if (pf.residual > MAX_RESIDUAL_PX || cf.residual > MAX_RESIDUAL_PX) {
            return WeldPlan.skip(
                "fit-residual", g, betterKind(pf.kind, cf.kind), max(pf.residual, cf.residual)
            )
        }

        val p0 = prev.points.last()
        val p1 = cur.points.first()
        val gapLen = hypot(p1.x - p0.x, p1.y - p0.y)
        if (gapLen < 0.01f) return WeldPlan.skip("endpoints-coincide", g)
        // 端点本身已经隔得很远：不是读出缝，硬焊会拉出一整段假弧
        if (gapLen > MAX_GAP_PX) return WeldPlan.skip("endpoint-gap-too-large", g)
        val gapDir = WeldPoint((p1.x - p0.x) / gapLen, (p1.y - p0.y) / gapLen)
        val m0 = pf.tangentEnd()
        val m1 = cf.tangentStart()
        if (angleDeg(gapDir, m0) > MAX_TANGENT_DEG || angleDeg(gapDir, m1) > MAX_TANGENT_DEG) {
            return WeldPlan.skip("tangent-mismatch", g, betterKind(pf.kind, cf.kind))
        }

        val n = ceil(g / SAMPLE_STEP_PX).toInt().coerceIn(2, 32)
        val points = ArrayList<WeldPoint>(n + 1)
        for (i in 0..n) {
            val t = i.toFloat() / n
            points += hermite(p0, p1, m0, m1, g, t)
        }
        val seg = WeldSegment(
            points = points,
            widthPx = (prev.widthPx + cur.widthPx) * 0.5f,
            alpha = 0.92f
        )
        return WeldPlan(
            enabled = true,
            gPx = g,
            kind = betterKind(pf.kind, cf.kind),
            residualPx = max(pf.residual, cf.residual),
            reason = "weld",
            segments = listOf(seg)
        )
    }

    private fun betterKind(a: WeldFitKind, b: WeldFitKind): WeldFitKind =
        if (fitRank(a) >= fitRank(b)) a else b

    // region 拟合

    private data class Fit(
        val kind: WeldFitKind,
        val residual: Float,
        val sample: (Float) -> WeldPoint,
        val tangentStart: () -> WeldPoint,
        val tangentEnd: () -> WeldPoint
    )

    /** 残差小的优先；同残差时圆 > 二次 > 直线（WOTA 旋转弧优先曲线） */
    private fun fit(points: List<WeldPoint>): Fit? {
        val line = fitLine(points)
        val quad = fitQuad(points)
        val circle = fitCircle(points)
        val candidates = listOfNotNull(line, quad, circle)
        if (candidates.isEmpty()) return null
        return candidates.minWithOrNull(
            compareBy<Fit> { if (it.residual < 1e-3f) 0f else it.residual }
                .thenBy { fitRank(it.kind) }
        )
    }

    private fun fitRank(kind: WeldFitKind): Int = when (kind) {
        WeldFitKind.CIRCLE -> 3
        WeldFitKind.QUAD -> 2
        WeldFitKind.LINE -> 1
        WeldFitKind.NONE -> 0
    }

    private fun fitLine(points: List<WeldPoint>): Fit? {
        if (points.size < 2) return null
        val n = points.size
        var sx = 0.0
        var sy = 0.0
        for (p in points) {
            sx += p.x
            sy += p.y
        }
        val cx = sx / n
        val cy = sy / n
        var sxx = 0.0
        var syy = 0.0
        var sxy = 0.0
        for (p in points) {
            val dx = p.x - cx
            val dy = p.y - cy
            sxx += dx * dx
            syy += dy * dy
            sxy += dx * dy
        }
        val theta = 0.5 * atan2(2.0 * sxy, sxx - syy)
        val dx = cos(theta)
        val dy = sin(theta)
        if (abs(dx) < 1e-6 && abs(dy) < 1e-6) return null
        var tMin = Double.MAX_VALUE
        var tMax = -Double.MAX_VALUE
        for (p in points) {
            val t = (p.x - cx) * dx + (p.y - cy) * dy
            tMin = min(tMin, t)
            tMax = max(tMax, t)
        }
        val span = (tMax - tMin).toFloat()
        if (span < 1e-3) return null
        var residual = 0.0
        for (p in points) {
            val t = (p.x - cx) * dx + (p.y - cy) * dy
            val qx = cx + t * dx
            val qy = cy + t * dy
            residual += (p.x - qx) * (p.x - qx) + (p.y - qy) * (p.y - qy)
        }
        val rms = sqrt(residual / n).toFloat()
        val sample = { t: Float ->
            val tt = tMin + t * span
            WeldPoint((cx + tt * dx).toFloat(), (cy + tt * dy).toFloat())
        }
        val tangent = normalize(WeldPoint(dx.toFloat(), dy.toFloat()))
        return Fit(WeldFitKind.LINE, rms, sample, { tangent }, { tangent })
    }

    private fun fitQuad(points: List<WeldPoint>): Fit? {
        if (points.size < 4) return null
        val n = points.size
        val ts = FloatArray(n)
        var total = 0f
        for (i in 1 until n) total += dist(points[i - 1], points[i])
        if (total < 1e-3f) return null
        var acc = 0f
        ts[0] = 0f
        for (i in 1 until n) {
            acc += dist(points[i - 1], points[i])
            ts[i] = acc / total
        }
        // 正规方程：sum [1,t,t2] * [1,t,t2]^T 求 x(t), y(t)
        val m = Array(3) { DoubleArray(3) }
        val bx = DoubleArray(3)
        val by = DoubleArray(3)
        for (i in 0 until n) {
            val t = ts[i].toDouble()
            val basis = doubleArrayOf(1.0, t, t * t)
            for (r in 0..2) {
                for (c in 0..2) m[r][c] += basis[r] * basis[c]
                bx[r] += basis[r] * points[i].x
                by[r] += basis[r] * points[i].y
            }
        }
        val ax = solve3(m, bx) ?: return null
        val ay = solve3(m, by) ?: return null
        val sample = { t: Float ->
            val tt = t.toDouble()
            WeldPoint(
                (ax[0] + ax[1] * tt + ax[2] * tt * tt).toFloat(),
                (ay[0] + ay[1] * tt + ay[2] * tt * tt).toFloat()
            )
        }
        var residual = 0.0
        for (i in 0 until n) {
            val q = sample(ts[i])
            residual += (points[i].x - q.x) * (points[i].x - q.x) +
                (points[i].y - q.y) * (points[i].y - q.y)
        }
        val rms = sqrt(residual / n).toFloat()
        val t0 = sample(0f)
        val t1 = sample(1f)
        return Fit(
            WeldFitKind.QUAD, rms, sample,
            tangentStart = { derivative(ax, ay, 0.0) },
            tangentEnd = { derivative(ax, ay, 1.0) }
        ).also {
            // t0/t1 只用于确认采样非退化；空引用会被编译器拒绝，这里显式消费
            if (dist(t0, t1) < 1e-3f) return null
        }
    }

    private fun fitCircle(points: List<WeldPoint>): Fit? {
        if (points.size < 3) return null
        // Kasa 代数拟合：x²+y² + D x + E y + F = 0
        val m = Array(3) { DoubleArray(3) }
        val b = DoubleArray(3)
        for (p in points) {
            val x = p.x.toDouble()
            val y = p.y.toDouble()
            val z = -(x * x + y * y)
            val row = doubleArrayOf(x, y, 1.0)
            for (r in 0..2) {
                for (c in 0..2) m[r][c] += row[r] * row[c]
                b[r] += row[r] * z
            }
        }
        val s = solve3(m, b) ?: return null
        val cx = -s[0] / 2.0
        val cy = -s[1] / 2.0
        val r2 = cx * cx + cy * cy - s[2]
        if (r2 <= 1e-6) return null
        val r = sqrt(r2)
        var residual = 0.0
        for (p in points) {
            val d = hypot(p.x - cx, p.y - cy) - r
            residual += d * d
        }
        val rms = sqrt(residual / points.size).toFloat()
        val a0 = atan2(points.first().y - cy, points.first().x - cx)
        var a1 = atan2(points.last().y - cy, points.last().x - cx)
        // 取短弧方向，避免绕远路
        var delta = a1 - a0
        while (delta > Math.PI) delta -= 2 * Math.PI
        while (delta < -Math.PI) delta += 2 * Math.PI
        a1 = a0 + delta
        val sample = { t: Float ->
            val a = a0 + (a1 - a0) * t
            WeldPoint((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat())
        }
        val tangent = { t: Float ->
            val a = a0 + (a1 - a0) * t
            val sign = if (a1 >= a0) 1.0 else -1.0
            normalize(WeldPoint((-sin(a) * sign).toFloat(), (cos(a) * sign).toFloat()))
        }
        return Fit(WeldFitKind.CIRCLE, rms, sample, { tangent(0f) }, { tangent(1f) })
    }

    private fun derivative(ax: DoubleArray, ay: DoubleArray, t: Double): WeldPoint =
        normalize(WeldPoint((ax[1] + 2 * ax[2] * t).toFloat(), (ay[1] + 2 * ay[2] * t).toFloat()))

    private fun solve3(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val m = Array(3) { a[it].copyOf() }
        val v = b.copyOf()
        for (col in 0..2) {
            var pivot = col
            for (r in col + 1..2) if (abs(m[r][col]) > abs(m[pivot][col])) pivot = r
            if (abs(m[pivot][col]) < 1e-9) return null
            if (pivot != col) {
                val tmp = m[col]; m[col] = m[pivot]; m[pivot] = tmp
                val tv = v[col]; v[col] = v[pivot]; v[pivot] = tv
            }
            val div = m[col][col]
            for (c in col..2) m[col][c] /= div
            v[col] /= div
            for (r in 0..2) {
                if (r == col) continue
                val f = m[r][col]
                if (abs(f) < 1e-15) continue
                for (c in col..2) m[r][c] -= f * m[col][c]
                v[r] -= f * v[col]
            }
        }
        return v
    }

    // endregion

    // region 几何

    private fun hermite(p0: WeldPoint, p1: WeldPoint, m0: WeldPoint, m1: WeldPoint, g: Float, t: Float): WeldPoint {
        val t2 = t * t
        val t3 = t2 * t
        val h00 = 2 * t3 - 3 * t2 + 1
        val h10 = t3 - 2 * t2 + t
        val h01 = -2 * t3 + 3 * t2
        val h11 = t3 - t2
        return WeldPoint(
            h00 * p0.x + h10 * (m0.x * g) + h01 * p1.x + h11 * (m1.x * g),
            h00 * p0.y + h10 * (m0.y * g) + h01 * p1.y + h11 * (m1.y * g)
        )
    }

    private fun angleDeg(a: WeldPoint, b: WeldPoint): Float {
        val na = hypot(a.x, a.y)
        val nb = hypot(b.x, b.y)
        if (na < 1e-6f || nb < 1e-6f) return 180f
        val c = ((a.x * b.x + a.y * b.y) / (na * nb)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(c).toDouble()).toFloat()
    }

    private fun normalize(p: WeldPoint): WeldPoint {
        val n = hypot(p.x, p.y)
        return if (n < 1e-6f) WeldPoint(0f, 0f) else WeldPoint(p.x / n, p.y / n)
    }

    private fun dist(a: WeldPoint, b: WeldPoint): Float = hypot(a.x - b.x, a.y - b.y)

    // endregion
}
