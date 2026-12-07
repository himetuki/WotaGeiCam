package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * L3-A 纯模型门控：只规划“前后弧之间该不该焊、焊哪一段”，不接 GL、不增帧。
 *
 * 关键契约：
 * - g<0.5px 跳过（亚像素，本来就不用焊）；
 * - g>10px 跳过（会拉出假弧）；
 * - 弧点不足/非高光/拟合残差大/切线夹角大，一律跳过且不产生段；
 * - 通过时段的端点贴住前后弧端点，宽度取两侧均值。
 */
class ArcWeldPlannerTest {

    private fun lineTrace(x0: Float, x1: Float, y: Float = 0f, n: Int = 12, peak: Int = 220) =
        WeldTrace(
            points = (0 until n).map { i ->
                WeldPoint(x0 + (x1 - x0) * i / (n - 1f), y)
            },
            widthPx = 3f,
            peakLuma = peak
        )

    private fun circleTrace(
        cx: Float, cy: Float, r: Float, fromDeg: Float, toDeg: Float,
        n: Int = 24, peak: Int = 220
    ): WeldTrace {
        val pts = (0 until n).map { i ->
            val a = Math.toRadians((fromDeg + (toDeg - fromDeg) * i / (n - 1f)).toDouble())
            WeldPoint(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
        }
        return WeldTrace(pts, widthPx = 4f, peakLuma = peak)
    }

    @Test
    fun `直线弧小缝_焊一段且端点贴合`() {
        // 前弧末端 (100,0)，后弧起点 (101.5,0)：g=1.5px
        val plan = ArcWeldPlanner.plan(
            prev = lineTrace(0f, 100f),
            cur = lineTrace(101.5f, 201.5f),
            velocityPxPerMs = 3.75f,
            readoutGapMs = 0.4f
        )
        assertTrue(plan.enabled)
        assertEquals("weld", plan.reason)
        assertEquals(1, plan.segments.size)
        assertEquals(1.5f, plan.gPx, 1e-4f)
        val seg = plan.segments.single()
        assertEquals(100f, seg.points.first().x, 1e-3f)
        assertEquals(101.5f, seg.points.last().x, 1e-3f)
        assertEquals(3.0f, seg.widthPx, 1e-4f)
        assertTrue(seg.alpha in 0.8f..1f)
        assertTrue(plan.kind == WeldFitKind.LINE)
    }

    @Test
    fun `旋转弧优先曲线拟合`() {
        // 两端角度 359°/1°，端点间隙约 3.49px；g 设为同一量级
        val prev = circleTrace(200f, 200f, 100f, 180f, 359f)
        val cur = circleTrace(200f, 200f, 100f, 1f, 170f)
        val gap = kotlin.math.hypot(
            cur.points.first().x - prev.points.last().x,
            cur.points.first().y - prev.points.last().y
        )
        val plan = ArcWeldPlanner.plan(
            prev, cur,
            velocityPxPerMs = gap / 0.4f,
            readoutGapMs = 0.4f
        )
        assertTrue("旋转弧应能焊，实际 ${plan.reason}", plan.enabled)
        assertEquals(WeldFitKind.CIRCLE, plan.kind)
        assertEquals(1, plan.segments.size)
        assertTrue(plan.residualPx < ArcWeldPlanner.MAX_RESIDUAL_PX)
    }

    @Test
    fun `亚像素缝跳过`() {
        val plan = ArcWeldPlanner.plan(
            prev = lineTrace(0f, 100f),
            cur = lineTrace(100.2f, 200.2f),
            velocityPxPerMs = 0.5f,
            readoutGapMs = 0.4f
        )
        assertFalse(plan.enabled)
        assertEquals("gap-too-small", plan.reason)
        assertTrue(plan.segments.isEmpty())
    }

    @Test
    fun `大缝跳过_不拉假弧`() {
        val plan = ArcWeldPlanner.plan(
            prev = lineTrace(0f, 100f),
            cur = lineTrace(120f, 220f),
            velocityPxPerMs = 50f,
            readoutGapMs = 0.4f
        )
        assertFalse(plan.enabled)
        assertEquals("gap-too-large", plan.reason)
        assertTrue(plan.segments.isEmpty())
    }

    @Test
    fun `低亮度弧不参与`() {
        val plan = ArcWeldPlanner.plan(
            prev = lineTrace(0f, 100f, peak = 90),
            cur = lineTrace(101.5f, 201.5f, peak = 90),
            velocityPxPerMs = 3.75f,
            readoutGapMs = 0.4f
        )
        assertFalse(plan.enabled)
        assertEquals("not-highlight", plan.reason)
    }

    @Test
    fun `点太少跳过`() {
        val plan = ArcWeldPlanner.plan(
            prev = WeldTrace(listOf(WeldPoint(100f, 0f)), 3f, 220),
            cur = lineTrace(101.5f, 201.5f),
            velocityPxPerMs = 3.75f,
            readoutGapMs = 0.4f
        )
        assertFalse(plan.enabled)
        assertEquals("too-few-points", plan.reason)
    }

    @Test
    fun `残差过大跳过`() {
        val jag = (0 until 16).map { i -> WeldPoint(i * 10f, if (i % 2 == 0) -12f else 12f) }
        val plan = ArcWeldPlanner.plan(
            prev = WeldTrace(jag, 3f, 220),
            cur = lineTrace(161.5f, 261.5f),
            velocityPxPerMs = 3.75f,
            readoutGapMs = 0.4f
        )
        assertFalse("锯齿弧不得被拟合后焊出假段：${plan.reason}", plan.enabled)
        assertEquals("fit-residual", plan.reason)
    }

    @Test
    fun `切线夹角过大跳过`() {
        // 前弧向右，后弧起点向下：缝方向向右，后弧切线 90° 不匹配
        val prev = lineTrace(0f, 100f)
        val cur = WeldTrace(
            points = (0 until 12).map { i -> WeldPoint(101.5f, i * 4f) },
            widthPx = 3f,
            peakLuma = 220
        )
        val plan = ArcWeldPlanner.plan(prev, cur, velocityPxPerMs = 3.75f, readoutGapMs = 0.4f)
        assertFalse(plan.enabled)
        assertEquals("tangent-mismatch", plan.reason)
    }

    @Test
    fun `缺帧或无效运动直接跳过`() {
        assertFalse(ArcWeldPlanner.plan(null, lineTrace(0f, 10f), 1f, 0.4f).enabled)
        assertFalse(ArcWeldPlanner.plan(lineTrace(0f, 10f), null, 1f, 0.4f).enabled)
        assertFalse(ArcWeldPlanner.plan(lineTrace(0f, 10f), lineTrace(11f, 20f), 0f, 0.4f).enabled)
        assertFalse(ArcWeldPlanner.plan(lineTrace(0f, 10f), lineTrace(11f, 20f), 1f, 0f).enabled)
    }
}
