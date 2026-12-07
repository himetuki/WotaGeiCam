package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class L5ConformFlowTest {

    private fun frame(w: Int, h: Int, y0: Int = 16): Yuv420Frame =
        Yuv420Frame(w, h, ByteArray(w * h) { y0.toByte() }, ByteArray(((w + 1) / 2) * ((h + 1) / 2)) { 128.toByte() }, ByteArray(((w + 1) / 2) * ((h + 1) / 2)) { 128.toByte() })

    private fun setY(f: Yuv420Frame, x: Int, y: Int, v: Int) {
        f.y[y * f.width + x] = v.toByte()
    }

    @Test
    fun `顺序送入后输出总数与合成数一致`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        val flow = L5ConformFlow(plan)
        val sources = (0 until plan.sourceFrames).map { frame(16, 16) }
        val out = ArrayList<L5ReadyFrame>()
        sources.forEachIndexed { i, f -> out += flow.onSource(i, f) }
        out += flow.onEos()
        assertEquals(plan.targetFrames, out.size)
        assertEquals(plan.syntheticFrames, out.count { it.synthetic })
        assertEquals(plan.frames.map { it.ptsUs }, out.map { it.ptsUs })
        flow.assertConsumed()
    }

    @Test
    fun `合成位等下一真实帧到达后才输出且带前后高光`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        val syn = plan.frames.indexOfFirst { it.synthetic }
        val bgSource = plan.frames[syn].sourceIndex
        val nextSource = plan.frames.drop(syn + 1).first { !it.synthetic }.sourceIndex
        val sources = (0 until plan.sourceFrames).map { frame(16, 16) }
        setY(sources[bgSource], 2, 2, 240)
        setY(sources[nextSource], 6, 2, 250)

        val flow = L5ConformFlow(plan)
        val out = ArrayList<L5ReadyFrame>()
        for (i in sources.indices) {
            val ready = flow.onSource(i, sources[i])
            // 合成位不能在下一真实帧到达前出现：检查当前批里不含“指向未来源”的合成位
            ready.filter { it.synthetic }.forEach {
                assertTrue("合成位必须等后帧，当前 i=$i", i > bgSource)
            }
            out += ready
        }
        out += flow.onEos()
        val synthetic = out.filter { it.synthetic }
        assertEquals(2, synthetic.size)
        assertTrue(synthetic.any { f ->
            (f.frame.y[2 * 16 + 2].toInt() and 0xFF) == 240 &&
                (f.frame.y[2 * 16 + 6].toInt() and 0xFF) == 250
        })
        // 真实位复用送入对象，不做无谓拷贝
        assertSame(sources[0], out.first().frame)
    }

    @Test
    fun `尾端挂起合成位用前一帧兜底`() {
        val plan = OutputConformPlan(
            applicable = true,
            sourceFrames = 2,
            targetFrames = 2,
            syntheticFrames = 1,
            targetNum = 24,
            targetDen = 1,
            frames = listOf(
                ConformFrame(0, 0, 0L, false),
                ConformFrame(1, 0, 41_666L, true)
            ),
            reason = "test-tail"
        )
        val flow = L5ConformFlow(plan)
        val first = frame(16, 16, y0 = 30)
        val out0 = flow.onSource(0, first)
        assertEquals(1, out0.size)
        assertTrue(!out0[0].synthetic)
        val tail = flow.onEos()
        assertEquals(1, tail.size)
        assertTrue(tail[0].synthetic)
        assertEquals(41_666L, tail[0].ptsUs)
        assertEquals(30, tail[0].frame.y[0].toInt() and 0xFF)
    }

    @Test
    fun `乱序送入立即失败`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        val flow = L5ConformFlow(plan)
        assertThrows(IllegalArgumentException::class.java) {
            flow.onSource(1, frame(16, 16))
        }
    }

    @Test
    fun `不可用计划不能构造`() {
        assertThrows(IllegalArgumentException::class.java) {
            L5ConformFlow(OutputConformPlan.none("x"))
        }
    }
}
