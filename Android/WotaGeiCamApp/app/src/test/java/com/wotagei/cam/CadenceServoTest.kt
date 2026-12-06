package com.wotagei.cam

import com.wotagei.cam.core.CadenceCaps
import com.wotagei.cam.core.CadenceKind
import com.wotagei.cam.core.CadenceServo
import com.wotagei.cam.core.CadenceWeld
import com.wotagei.cam.core.FrameCadence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CLCA-ASW L0/L1/L3 纯模型（2026-12-06）。
 *
 * 这组用例钉三件事：
 * 1. 请求帧长永远不低过 HAL 下限（高通 HAL 会把低于下限的请求夹回去，或进入跳帧临界区）；
 * 2. 节拍分类的优先级：空洞 > 拉长 > 精确 > 未知，且未知时也要给保守值；
 * 3. 物理填充率如实 = 曝光/帧长，不把"满窗请求"当成"物理 100%"；焊缝只在亚像素~10px 之间动作。
 */
class CadenceServoTest {

    private val t24 = 41_666_666L
    private val t25 = 40_000_000L
    private val slow24 = 42_120_000L
    private val readout = 500_000L

    private fun caps(
        minNs: Long,
        maxNs: Long = 200_000_000L,
        readoutNs: Long? = readout
    ): CadenceCaps = CadenceCaps(minNs, maxNs, readoutNs)

    private fun summaryOf(vararg intervals: Long, periodNs: Long = t24) =
        FrameCadence.summarize(intervals.toList(), periodNs)

    @Test
    fun `L0 请求帧长取最小帧长与标称的较大者`() {
        assertEquals("24 档最小 40ms 时，请求仍应为 24 标称", t24, CadenceServo.requestFrameDurationNs(caps(40_000_000L), 24))
        assertEquals("25 档最小 40ms 时，正好 40ms", t25, CadenceServo.requestFrameDurationNs(caps(40_000_000L), 25))
        assertEquals("最小帧长 42.12ms 时，不许请求 41.67ms", slow24, CadenceServo.requestFrameDurationNs(caps(slow24), 24))
    }

    @Test
    fun `L0 请求帧长被上界夹住且不小于下界`() {
        val c = caps(minNs = 40_000_000L, maxNs = 40_000_000L)
        assertEquals("上界 40ms 时 24 档只能 40ms", 40_000_000L, CadenceServo.requestFrameDurationNs(c, 24))
        val bad = caps(minNs = 50_000_000L, maxNs = 40_000_000L)
        assertEquals("下界高于上界时按上下界一致处理", 50_000_000L, CadenceServo.requestFrameDurationNs(bad, 24))
    }

    @Test
    fun `L1 精确档_零空洞零Δ_帧长标称且不变速`() {
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(t24, readoutNs = 0L), 24, s)
        assertEquals(CadenceKind.EXACT, d.kind)
        assertEquals(t24, d.frameDurationNs)
        assertEquals("读出为 0 时满窗曝光 = 帧长", t24, d.exposureNs)
        assertEquals(1.0, d.physicalFill, 0.0)
        assertEquals("精确档不变速", 1.0, d.retimeFactor, 0.0)
        assertFalse(d.needsRetime)
    }

    @Test
    fun `L1 精确档有读出时曝光扣掉读出_填充率小于1`() {
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(t24), 24, s)
        assertEquals(t24, d.frameDurationNs)
        assertEquals(t24 - readout, d.exposureNs)
        assertEquals(readout, d.gapNs)
        assertEquals((t24 - readout).toDouble() / t24.toDouble(), d.physicalFill, 1e-9)
        assertTrue("物理填充率必须小于 1", d.physicalFill < 1.0)
    }

    @Test
    fun `L1 拉长档_用实测中位数并标记重整`() {
        val s = summaryOf(*LongArray(32) { slow24 })
        val d = CadenceServo.decide(caps(slow24), 24, s)
        assertEquals(CadenceKind.STRETCHED, d.kind)
        assertEquals(slow24, d.frameDurationNs)
        assertEquals(slow24 - readout, d.exposureNs)
        assertEquals(t24.toDouble() / slow24.toDouble(), d.retimeFactor, 1e-9)
        assertTrue(d.needsRetime)
    }

    @Test
    fun `L1 丢帧档优先于拉长_帧长退回最小帧长`() {
        // 31 个 42.12ms + 1 个 83.33ms：中位数仍是 42.12ms，但空洞必须被看到
        val s = summaryOf(*LongArray(31) { slow24 }, 83_333_332L)
        assertEquals(1, s.holeCount)
        val d = CadenceServo.decide(caps(slow24), 24, s)
        assertEquals(CadenceKind.DROPPED, d.kind)
        assertEquals("丢帧时退回 HAL 下限，不再请求名义 24", slow24, d.frameDurationNs)
        assertEquals(slow24 - readout, d.exposureNs)
        assertEquals(t24.toDouble() / slow24.toDouble(), d.retimeFactor, 1e-9)
    }

    @Test
    fun `L1 无样本_未知档按 L0 保守值且不假装精确`() {
        val empty = FrameCadence.summarize(emptyList(), t24)
        val d = CadenceServo.decide(caps(slow24), 24, empty)
        assertEquals(CadenceKind.UNKNOWN, d.kind)
        assertEquals(slow24, d.frameDurationNs)
        assertEquals(slow24 - readout, d.exposureNs)
        assertTrue(d.needsRetime)
        assertEquals(0, empty.samples)
    }

    @Test
    fun `L1 无样本且最小帧长等于标称_未知档不变速`() {
        val empty = FrameCadence.summarize(emptyList(), t24)
        val d = CadenceServo.decide(caps(t24), 24, empty)
        assertEquals(CadenceKind.UNKNOWN, d.kind)
        assertEquals(t24, d.frameDurationNs)
        assertEquals(1.0, d.retimeFactor, 0.0)
    }

    @Test
    fun `L1 25fps 标称 40ms_与24同一套判据`() {
        val s = summaryOf(*LongArray(32) { t25 }, periodNs = t25)
        val d = CadenceServo.decide(caps(t25, readoutNs = 0L), 25, s)
        assertEquals(CadenceKind.EXACT, d.kind)
        assertEquals(t25, d.frameDurationNs)
        assertEquals(1.0, d.retimeFactor, 0.0)
    }

    @Test
    fun `L1 非满窗请求曝光被夹在帧长减读出以内`() {
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(t24), 24, s, requestedExposureNs = 20_000_000L)
        assertEquals("请求 1-48 时曝光 20ms", 20_000_000L, d.exposureNs)
        assertEquals("缝变宽，留给 L3 判断", t24 - 20_000_000L, d.gapNs)
        assertEquals(20_000_000.0 / t24.toDouble(), d.physicalFill, 1e-9)
    }

    @Test
    fun `L1 请求曝光越窗时被夹到帧长减读出`() {
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(t24), 24, s, requestedExposureNs = 80_000_000L)
        assertEquals("曝光不许超过帧长减读出", t24 - readout, d.exposureNs)
        assertEquals(readout, d.gapNs)
    }

    @Test
    fun `L1 读出未知时用保守默认值`() {
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(t24, readoutNs = null), 24, s)
        assertEquals(CadenceServo.DEFAULT_READOUT_NS, d.readoutNs)
        assertEquals(t24 - CadenceServo.DEFAULT_READOUT_NS, d.exposureNs)
    }

    @Test
    fun `L1 帧长永远不低过能力下限`() {
        // 最小帧长比标称慢 0.24%：仍在 0.5% 死区内，但请求必须被抬到最小帧长，且重整因子超过 0.1% 死区
        val near = t24 + 100_000L
        val s = summaryOf(*LongArray(32) { t24 })
        val d = CadenceServo.decide(caps(near), 24, s)
        assertTrue("不许低于 HAL 下限", d.frameDurationNs >= near)
        assertEquals(near, d.frameDurationNs)
        assertTrue("0.1% 的差仍应被识别为需要重整", d.needsRetime)
    }

    @Test
    fun `L3 亚像素缝不焊_可见缝才焊_超上限不焊`() {
        assertFalse("0.45px 不焊", CadenceWeld.shouldWeld(1.0, 450_000L))
        assertEquals(0.0, CadenceWeld.weldWidthPx(1.0, 450_000L), 0.0)

        assertTrue("2.25px 该焊", CadenceWeld.shouldWeld(5.0, 450_000L))
        assertEquals(2.25, CadenceWeld.weldWidthPx(5.0, 450_000L), 1e-9)

        assertFalse("45px 超过上限，不造弧", CadenceWeld.shouldWeld(100.0, 450_000L))
        assertEquals(0.0, CadenceWeld.weldWidthPx(100.0, 450_000L), 0.0)
    }

    @Test
    fun `L3 零速度或零缝不焊`() {
        assertEquals(0.0, CadenceWeld.gapPx(0.0, 450_000L), 0.0)
        assertEquals(0.0, CadenceWeld.gapPx(5.0, 0L), 0.0)
        assertFalse(CadenceWeld.shouldWeld(0.0, 450_000L))
        assertFalse(CadenceWeld.shouldWeld(5.0, 0L))
    }
}
