package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 音画同步常态：音频 PTS 只由采样计数推进，首包定一次绝对锚点。
 *
 * 这些用例钉的是 JVM 可证的部分：包戳抖动不再进入后续 PTS；入队失败不提前推进；
 * 非整帧字节不丢时间；不同采样率/声道数的整数换算。
 */
class AudioPtsClockTest {

    @Test
    fun `首包用绝对锚点_后续按样本数推进`() {
        val c = AudioPtsClock(sampleRate = 48_000, channels = 2)
        assertFalse(c.anchored)
        c.anchor(1_000_000L)
        assertEquals(1_000_000L, c.ptsUs())
        c.advance(4096) // 48k 双声道 4B/帧 => 1024 帧 = 21.333ms
        assertEquals(1_021_333L, c.ptsUs())
        c.advance(4096)
        assertEquals(1_042_666L, c.ptsUs())
    }

    @Test
    fun `包戳抖动不进入后续PTS`() {
        val c = AudioPtsClock(48_000, 2)
        c.anchor(500_000L)
        c.advance(4800) // 1200 帧 = 25ms
        assertEquals(525_000L, c.ptsUs())
        // 模拟下一包墙钟晚了 37ms：不调用任何墙钟接口，PTS 仍只按样本走
        assertEquals(525_000L, c.ptsUs())
    }

    @Test
    fun `入队失败不推进_下一包仍从同一位开始`() {
        val c = AudioPtsClock(48_000, 2)
        c.anchor(0L)
        // 模拟 dequeueInputBuffer 返回 -1：包 held，不调用 advance
        assertEquals(0L, c.ptsUs())
        c.advance(4096)
        assertEquals(21_333L, c.ptsUs())
    }

    @Test
    fun `非整帧字节保留_下一次凑整帧`() {
        val c = AudioPtsClock(48_000, 2)
        c.anchor(0L)
        assertEquals(0L, c.advance(3)) // 3B 不足 4B 一帧
        assertEquals(0L, c.ptsUs())
        assertEquals(1L, c.advance(1)) // 凑满 4B
        assertEquals(20L, c.ptsUs()) // 1 帧 = 20µs（整数换算，不是 20.833ms）
        assertEquals(0L, c.advance(0))
    }

    @Test
    fun `单声道与44点1k按各自帧长换算`() {
        val mono = AudioPtsClock(48_000, 1)
        mono.anchor(10_000L)
        mono.advance(960) // 2B/帧 => 480 帧 = 10ms
        assertEquals(20_000L, mono.ptsUs())

        val cd = AudioPtsClock(44_100, 2)
        cd.anchor(0L)
        cd.advance(4096) // 4B/帧 => 1024 帧 = 23.219ms
        assertEquals(23_219L, cd.ptsUs())
    }

    @Test
    fun `重复锚定不覆盖首锚`() {
        val c = AudioPtsClock(48_000, 2)
        c.anchor(100L)
        c.anchor(9_999_999L)
        assertTrue(c.anchored)
        assertEquals(100L, c.ptsUs())
    }

    @Test
    fun `墙钟漂移只观测不改采样PTS`() {
        val c = AudioPtsClock(48_000, 2)
        c.anchor(1_000_000L)
        c.observeWall(1_000_000L)
        assertEquals(0L, c.driftUs)

        c.advance(4800) // 25ms 样本
        c.observeWall(1_030_000L) // 墙钟比样本账晚 5ms
        assertEquals(5_000L, c.driftUs)
        assertEquals(5_000L, c.maxAbsDriftUs)
        // 采样账仍是唯一时间轴，观测不推进
        assertEquals(1_025_000L, c.ptsUs())

        c.observeWall(1_020_000L) // 反向漂移 -5ms，绝对值不变
        assertEquals(-5_000L, c.driftUs)
        assertEquals(5_000L, c.maxAbsDriftUs)
    }

    @Test
    fun `未锚定时墙钟观测不算漂移`() {
        val c = AudioPtsClock(48_000, 2)
        c.observeWall(9_999_999L)
        assertEquals(0L, c.driftUs)
        assertEquals(0L, c.maxAbsDriftUs)
        assertFalse(c.anchored)
    }
}
