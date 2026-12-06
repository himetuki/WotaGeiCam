package com.wotagei.cam.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CLCA-ASW L2 交付侧选择（2026-12-06）。
 *
 * 钉住四件事：
 * 1. 非满窗一律关闭（不动其它档位）；
 * 2. 无音轨用标称步长（step=0 是"交给 GL 算 1e9/fps"的既有约定）；
 * 3. 有音轨用实际帧长且不压缩时间；
 * 4. 有音轨但实际帧长缺失/小于标称时退回旧口径，绝不把音频拉快。
 */
class CadenceRetimeTest {

    private val nominal24 = 41_666_666L
    private val actual24 = 42_070_000L

    @Test
    fun `非满窗一律关闭`() {
        val c = CadenceRetime.choose(
            fullWindow = false, hasAudio = true,
            nominalStepNs = nominal24, actualStepNs = actual24
        )
        assertFalse(c.enabled)
        assertEquals(0L, c.stepNs)
    }

    @Test
    fun `无音轨用标称步长`() {
        val c = CadenceRetime.choose(
            fullWindow = true, hasAudio = false,
            nominalStepNs = nominal24, actualStepNs = actual24
        )
        assertTrue(c.enabled)
        assertEquals("0 表示 GL 用 1e9/fps 的标称步长", 0L, c.stepNs)
    }

    @Test
    fun `有音轨用实际帧长_不压缩时间`() {
        val c = CadenceRetime.choose(
            fullWindow = true, hasAudio = true,
            nominalStepNs = nominal24, actualStepNs = actual24
        )
        assertTrue(c.enabled)
        assertEquals(actual24, c.stepNs)
    }

    @Test
    fun `有音轨实际帧长等于标称时也均匀化`() {
        val c = CadenceRetime.choose(
            fullWindow = true, hasAudio = true,
            nominalStepNs = nominal24, actualStepNs = nominal24
        )
        assertTrue(c.enabled)
        assertEquals(nominal24, c.stepNs)
    }

    @Test
    fun `有音轨实际帧长缺失或更快时退回旧口径`() {
        val missing = CadenceRetime.choose(
            fullWindow = true, hasAudio = true,
            nominalStepNs = nominal24, actualStepNs = 0L
        )
        assertFalse(missing.enabled)
        assertEquals(0L, missing.stepNs)

        val faster = CadenceRetime.choose(
            fullWindow = true, hasAudio = true,
            nominalStepNs = nominal24, actualStepNs = nominal24 - 100_000L
        )
        assertFalse(faster.enabled)
        assertEquals(0L, faster.stepNs)
    }

    @Test
    fun `标称步长不可用时关闭`() {
        val c = CadenceRetime.choose(
            fullWindow = true, hasAudio = false,
            nominalStepNs = 0L, actualStepNs = actual24
        )
        assertFalse(c.enabled)
    }
}
