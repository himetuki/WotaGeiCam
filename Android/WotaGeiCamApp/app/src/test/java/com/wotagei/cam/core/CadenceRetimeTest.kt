package com.wotagei.cam.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CLCA-ASW L2 交付侧选择（2026-12-07 真实速度定版）。
 *
 * 钉住三件事：
 * 1. 非满窗一律关闭（不动其它档位）；
 * 2. 满窗有实际帧长就按实际帧长均匀落戳，**不写标称、不加减速**；
 * 3. 无有效实际帧长时退回旧自适应，绝不拿标称步长把音频/画面拉快。
 */
class CadenceRetimeTest {

    private val nominal24 = 41_666_666L
    private val actual24 = 42_070_000L

    @Test
    fun `非满窗一律关闭`() {
        val c = CadenceRetime.choose(fullWindow = false, actualStepNs = actual24)
        assertFalse(c.enabled)
        assertEquals(0L, c.stepNs)
    }

    @Test
    fun `满窗按实际帧长均匀_不压缩时间`() {
        val c = CadenceRetime.choose(fullWindow = true, actualStepNs = actual24)
        assertTrue(c.enabled)
        assertEquals(actual24, c.stepNs)
    }

    @Test
    fun `实际帧长等于标称时也均匀化`() {
        val c = CadenceRetime.choose(fullWindow = true, actualStepNs = nominal24)
        assertTrue(c.enabled)
        assertEquals(nominal24, c.stepNs)
    }

    @Test
    fun `实际帧长小于标称也按实际_不拉慢`() {
        val faster = nominal24 - 100_000L
        val c = CadenceRetime.choose(fullWindow = true, actualStepNs = faster)
        assertTrue(c.enabled)
        assertEquals("真实速度优先：源更快就按快的步长，不用标称拉慢", faster, c.stepNs)
    }

    @Test
    fun `无有效实际帧长时关闭_退回旧口径`() {
        val c = CadenceRetime.choose(fullWindow = true, actualStepNs = 0L)
        assertFalse(c.enabled)
        assertEquals(0L, c.stepNs)

        val negative = CadenceRetime.choose(fullWindow = true, actualStepNs = -1L)
        assertFalse(negative.enabled)
    }
}
