package com.wotagei.cam.record

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * L5 合成弧帧的像素纪律：
 * - 背景像素不被邻居“顺手”提亮；
 * - 只有过阈高光进入合成帧；
 * - 两边都亮取整颗更亮者，U/V 不许逐通道混；
 * - 输入尺寸不一致立即失败，不静默裁切。
 */
class L5FrameComposerTest {

    private fun frame(w: Int, h: Int, y0: Int = 16, u0: Int = 128, v0: Int = 128): Yuv420Frame =
        Yuv420Frame(w, h, ByteArray(w * h) { y0.toByte() }, ByteArray(((w + 1) / 2) * ((h + 1) / 2)) { u0.toByte() }, ByteArray(((w + 1) / 2) * ((h + 1) / 2)) { v0.toByte() })

    private fun setY(f: Yuv420Frame, x: Int, y: Int, value: Int) {
        f.y[y * f.width + x] = value.toByte()
    }

    private fun setUv(f: Yuv420Frame, x: Int, y: Int, u: Int, v: Int) {
        val cw = (f.width + 1) / 2
        val i = (y / 2) * cw + (x / 2)
        f.u[i] = u.toByte()
        f.v[i] = v.toByte()
    }

    @Test
    fun `纯暗场时合成帧与背景逐字节相同`() {
        val bg = frame(16, 16, y0 = 20, u0 = 100, v0 = 120)
        val before = frame(16, 16, y0 = 10, u0 = 90, v0 = 110)
        val after = frame(16, 16, y0 = 12, u0 = 95, v0 = 115)
        val out = L5FrameComposer.compose(bg, before, after)
        assertArrayEquals(bg.y, out.y)
        assertArrayEquals(bg.u, out.u)
        assertArrayEquals(bg.v, out.v)
    }

    @Test
    fun `背景自身高亮不会被搬进合成帧`() {
        val bg = frame(16, 16, y0 = 20)
        setY(bg, 4, 4, 250)
        setUv(bg, 4, 4, 30, 40)
        val before = frame(16, 16, y0 = 10)
        val after = frame(16, 16, y0 = 12)
        val out = L5FrameComposer.compose(bg, before, after)
        assertEquals(250, out.y[4 * 16 + 4].toInt() and 0xFF)
        assertEquals(30, out.u[(4 / 2) * 8 + (4 / 2)].toInt() and 0xFF)
    }

    @Test
    fun `前帧过阈高光连整颗颜色搬入`() {
        val bg = frame(16, 16)
        val before = frame(16, 16)
        setY(before, 2, 2, 240)
        setUv(before, 2, 2, 60, 200)
        val after = frame(16, 16)
        val out = L5FrameComposer.compose(bg, before, after)
        assertEquals(240, out.y[2 * 16 + 2].toInt() and 0xFF)
        val ci = (2 / 2) * 8 + (2 / 2)
        assertEquals(60, out.u[ci].toInt() and 0xFF)
        assertEquals(200, out.v[ci].toInt() and 0xFF)
    }

    @Test
    fun `两边都亮取更亮者且色度同源`() {
        val bg = frame(16, 16)
        val before = frame(16, 16)
        setY(before, 6, 6, 210)
        setUv(before, 6, 6, 10, 20)
        val after = frame(16, 16)
        setY(after, 6, 6, 250)
        setUv(after, 6, 6, 220, 30)
        val out = L5FrameComposer.compose(bg, before, after)
        assertEquals(250, out.y[6 * 16 + 6].toInt() and 0xFF)
        val ci = (6 / 2) * 8 + (6 / 2)
        assertEquals(220, out.u[ci].toInt() and 0xFF)
        assertEquals(30, out.v[ci].toInt() and 0xFF)
    }

    @Test
    fun `没有前后帧时只回背景拷贝`() {
        val bg = frame(8, 8, y0 = 33)
        val out = L5FrameComposer.compose(bg, null, null)
        assertArrayEquals(bg.y, out.y)
        assertArrayEquals(bg.u, out.u)
        assertArrayEquals(bg.v, out.v)
    }

    @Test
    fun `尺寸不符立即失败`() {
        val bg = frame(16, 16)
        val bad = frame(8, 8)
        assertThrows(IllegalArgumentException::class.java) {
            L5FrameComposer.compose(bg, bad, null)
        }
    }

    @Test
    fun `序列合成只改合成位且使用前后真实帧`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        assertEquals(2, plan.syntheticFrames)
        val sources = (0 until plan.sourceFrames).map { frame(16, 16) }
        val syn = plan.frames.indexOfFirst { it.synthetic }
        val bgSource = plan.frames[syn].sourceIndex
        val nextReal = plan.frames.drop(syn + 1).first { !it.synthetic }.sourceIndex
        setY(sources[bgSource], 1, 1, 240)
        setUv(sources[bgSource], 1, 1, 10, 20)
        setY(sources[nextReal], 5, 1, 250)
        setUv(sources[nextReal], 5, 1, 30, 40)

        val out = L5FrameSequenceComposer.render(plan, sources)
        assertEquals(plan.targetFrames, out.size)
        // 真实位复用源帧，不改像素
        plan.frames.forEachIndexed { i, f ->
            if (!f.synthetic) assertArrayEquals(sources[f.sourceIndex].y, out[i].y)
        }
        // 合成位同时出现前后两枚真实高光；背景仍是暗的
        assertEquals(240, out[syn].y[1 * 16 + 1].toInt() and 0xFF)
        assertEquals(250, out[syn].y[1 * 16 + 5].toInt() and 0xFF)
        assertEquals(16, out[syn].y[8 * 16 + 8].toInt() and 0xFF)
    }

    @Test
    fun `序列合成拒绝不可用计划`() {
        val plan = OutputConformPlan.at24(300, 30, 1)
        assertThrows(IllegalArgumentException::class.java) {
            L5FrameSequenceComposer.render(plan, emptyList())
        }
    }

    @Test
    fun `非法平面大小构造即失败`() {
        assertThrows(IllegalArgumentException::class.java) {
            Yuv420Frame(4, 4, ByteArray(15), ByteArray(4), ByteArray(4))
        }
    }
}
