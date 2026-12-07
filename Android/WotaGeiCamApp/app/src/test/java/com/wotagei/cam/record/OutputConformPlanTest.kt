package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L5 输出 conform：23.77 真实素材 → 24.000 / 23.976 的**帧位次表**。
 *
 * 只钉纯规划：目标帧数、合成位次、源帧背景下标、精确有理 PTS；不生成像素、不碰音频。
 * 降帧（30→24）必须判 not-upsample，交给 ArcRepair，不能在这里重复造帧。
 */
class OutputConformPlanTest {

    @Test
    fun `23点77十秒到24_只插少量合成帧`() {
        // 238 帧 @23.77 ≈ 10.013s → 24.000 约 240 帧
        val plan = OutputConformPlan.at24(238, 2377, 100)
        assertTrue(plan.applicable)
        assertEquals(240, plan.targetFrames)
        assertEquals(2, plan.syntheticFrames)
        assertEquals(2, plan.frames.count { it.synthetic })
        // 第一帧必须是真实帧；每枚合成位都紧跟在同源真实帧之后
        assertFalse(plan.frames.first().synthetic)
        assertEquals(0, plan.frames.first().sourceIndex)
        for (i in 1 until plan.frames.size) {
            if (plan.frames[i].synthetic) {
                assertEquals(plan.frames[i - 1].sourceIndex, plan.frames[i].sourceIndex)
                assertFalse(plan.frames[i - 1].synthetic)
            }
        }
        assertEquals(238, plan.frames.last().sourceIndex + 1)
    }

    @Test
    fun `23点976目标也保持真实速度`() {
        val plan = OutputConformPlan.at23976(238, 2377, 100)
        assertTrue(plan.applicable)
        assertEquals(240, plan.targetFrames)
        assertEquals(2, plan.syntheticFrames)
        // 末位 PTS = (N-1)*1e6*1001/24000
        assertEquals(239L * 1_000_000L * 1001L / 24_000L, plan.frames.last().ptsUs)
        assertTrue("PTS 必须严格递增", plan.frames.zipWithNext().all { (a, b) -> b.ptsUs > a.ptsUs })
    }

    @Test
    fun `24目标末尾PTS按整数帧长`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        assertEquals(239L * 1_000_000L / 24L, plan.frames.last().ptsUs)
    }

    @Test
    fun `源帧恰好等于目标帧数时不标记合成`() {
        // 240 帧 @24 → 24.000：目标与源相同，应可直接 conform，无插帧
        val plan = OutputConformPlan.at24(240, 24, 1)
        assertTrue(plan.applicable)
        assertEquals(240, plan.targetFrames)
        assertEquals(0, plan.syntheticFrames)
        // 239 帧也按 1:1 输出，不硬凑第 240 帧
        val up = OutputConformPlan.at24(239, 24, 1)
        assertTrue(up.applicable)
        assertEquals(239, up.targetFrames)
        assertEquals(0, up.syntheticFrames)
    }

    @Test
    fun `降帧明确拒绝`() {
        val p = OutputConformPlan.at24(300, 30, 1)
        assertFalse(p.applicable)
        assertEquals("not-upsample", p.reason)
        assertTrue(p.frames.isEmpty())
    }

    @Test
    fun `坏参数不崩`() {
        assertFalse(OutputConformPlan.of(0, 24, 1, 24, 1).applicable)
        assertFalse(OutputConformPlan.of(10, 0, 1, 24, 1).applicable)
        assertFalse(OutputConformPlan.of(10, 24, 1, 0, 1).applicable)
        assertFalse(OutputConformPlan.of(10, 24, 1, 24, 0).applicable)
    }
}
