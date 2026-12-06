package com.wotagei.cam.camera

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * CLCA-ASW L2 均匀重定时（2026-12-06）。
 *
 * 钉三件事：
 * 1. 第 n 帧固定落在 `base + n×step`，与墙钟/源本征节拍无关（源慢也按标称走）；
 * 2. 重复帧号/时钟回退时严格递增（容器同轨戳不许倒退）；
 * 3. step 不可用时原样返回最后一枚（与自适应口径的不可用分支同义）。
 */
class EncoderRetimedPtsTest {

    private val step24 = 41_666_666L
    private val base = 1_000_000_000L

    @Test
    fun `帧号决定戳_源慢也按标称步长走`() {
        var last = 0L
        for (i in 0 until 4) {
            last = encoderRetimedPtsNs(base, step24, last, i)
        }
        assertEquals(base + 3 * step24, last)
    }

    @Test
    fun `相邻帧严格等距`() {
        val p0 = encoderRetimedPtsNs(base, step24, 0L, 0)
        val p1 = encoderRetimedPtsNs(base, step24, p0, 1)
        val p2 = encoderRetimedPtsNs(base, step24, p1, 2)
        assertEquals(step24, p1 - p0)
        assertEquals(step24, p2 - p1)
    }

    @Test
    fun `重复帧号不倒退_退到上一枚加一步`() {
        val p0 = encoderRetimedPtsNs(base, step24, 0L, 0)
        val p0Again = encoderRetimedPtsNs(base, step24, p0, 0)
        assertEquals("同帧号重入必须前进，不许同格/倒退", p0 + step24, p0Again)
    }

    @Test
    fun `步长不可用原样返回`() {
        assertEquals(123L, encoderRetimedPtsNs(base, 0L, 123L, 5))
        assertEquals(123L, encoderRetimedPtsNs(base, -1L, 123L, 5))
    }
}
