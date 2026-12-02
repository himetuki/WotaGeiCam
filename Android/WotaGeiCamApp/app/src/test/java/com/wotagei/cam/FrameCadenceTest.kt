package com.wotagei.cam

import com.wotagei.cam.core.ExposureCorrection
import com.wotagei.cam.core.FrameCadence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 探测窗口帧节奏摘要（2026-12-02）：Δ 只看中位数，**整帧空洞必须另有出口**。
 *
 * 这组用例钉住四件事：
 * 1. 满窗轻微慢速（42.12ms/帧）算出的 Δ 与旧口径一致，空洞为 0；
 * 2. 偶发丢整帧不会改中位数（这正是 2026-12-02 排查踩的坑），必须由 holes 报出来；
 * 3. 空洞判据是帧周期 ×1.5，边界值半开半闭不能含糊；
 * 4. 空窗口/负 Δ 不抛异常、不出 NaN。
 */
class FrameCadenceTest {

    private val t24 = 41_666_666L

    /** 小米 24129PN74C 满窗实测：42.12ms/帧，66.59s 零空洞 */
    private val slowStable = List(32) { 42_120_000L }

    @Test
    fun stableSlowWindowKeepsOldDeltaAndReportsNoHoles() {
        val s = FrameCadence.summarize(slowStable, t24)
        assertEquals(32, s.samples)
        assertEquals(42_120_000L, s.medianIntervalNs)
        assertEquals(453_334L, s.deltaNs)
        assertEquals("满窗稳定慢速不该有空洞", 0, s.holeCount)
        assertEquals(0f, s.holeRatio, 0f)
        assertEquals(42_120_000L, s.maxIntervalNs)
        // 与旧口径逐值一致：probeDeltaNs 现在就是这条摘要的 deltaNs
        assertEquals(s.deltaNs, ExposureCorrection.probeDeltaNs(slowStable, t24))
    }

    @Test
    fun singleDroppedFrameIsInvisibleToMedianButCountedAsHole() {
        val one = slowStable.drop(1) + 83_333_332L
        val s = FrameCadence.summarize(one, t24)
        assertEquals("中位数看不见单次丢帧", 453_334L, s.deltaNs)
        assertEquals("但空洞计数必须报出来", 1, s.holeCount)
        assertEquals(83_333_332L, s.maxIntervalNs)
        assertEquals(1f / 32f, s.holeRatio, 1e-6f)
    }

    @Test
    fun halfDroppedFramesPullMedianAndFillHoleRatio() {
        val half = List(16) { 42_120_000L } + List(16) { 83_333_332L }
        val s = FrameCadence.summarize(half, t24)
        assertEquals("16+16 取中间两数平均", 62_726_666L, s.medianIntervalNs)
        assertEquals(21_060_000L, s.deltaNs)
        assertEquals(16, s.holeCount)
        assertEquals(0.5f, s.holeRatio, 1e-6f)
    }

    @Test
    fun holeThresholdIsOneAndAHalfFramePeriods() {
        // 41,666,666 × 150 / 100 = 62,499,999（整数除截断）⇒ ≥ 才算空洞
        assertEquals(62_499_999L, FrameCadence.holeThresholdNs(t24))
        assertEquals(
            "刚好到阈值算空洞",
            1,
            FrameCadence.summarize(listOf(42_120_000L, 62_499_999L), t24).holeCount
        )
        assertEquals(
            "差 1ns 不算",
            0,
            FrameCadence.summarize(listOf(42_120_000L, 62_499_998L), t24).holeCount
        )
    }

    @Test
    fun evenSampleMedianAveragesMiddleTwoAndNeverGoesNegative() {
        val even = FrameCadence.summarize(listOf(40_000_000L, 44_000_000L), t24)
        assertEquals(42_000_000L, even.medianIntervalNs)
        assertEquals(333_334L, even.deltaNs)

        val fasterThanRequest = FrameCadence.summarize(listOf(40_000_000L, 40_000_000L), t24)
        assertEquals("跑得比请求还快不是负拉长", 0L, fasterThanRequest.deltaNs)
        assertEquals(0, fasterThanRequest.holeCount)
    }

    @Test
    fun emptyWindowIsAllZeroAndDescribable() {
        val s = FrameCadence.summarize(emptyList(), t24)
        assertEquals(0, s.samples)
        assertEquals(0L, s.deltaNs)
        assertEquals(0L, s.maxIntervalNs)
        assertEquals(0, s.holeCount)
        assertEquals("空样本比例不能是 NaN", 0f, s.holeRatio, 0f)
        assertTrue(s.describe().startsWith("samples=0"))
    }

    @Test
    fun describeCarriesDeltaHolesAndMaxInOneLine() {
        val line = FrameCadence.summarize(slowStable.drop(1) + 83_333_332L, t24).describe()
        assertTrue("要 Δ：$line", line.contains("Δ=453334ns"))
        assertTrue("要空洞数：$line", line.contains("holes=1"))
        assertTrue("要最长间隔：$line", line.contains("max=83.3ms"))
    }
}
