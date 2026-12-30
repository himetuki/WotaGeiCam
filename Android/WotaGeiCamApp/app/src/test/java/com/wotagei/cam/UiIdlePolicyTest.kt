package com.wotagei.cam

import com.wotagei.cam.ui.LEVEL_ACTIVE_MIN_STEP_DEG
import com.wotagei.cam.ui.LEVEL_IDLE_MIN_STEP_DEG
import com.wotagei.cam.ui.LEVEL_WAKE_JUMP_DEG
import com.wotagei.cam.ui.selectIdleRefreshRateHz
import com.wotagei.cam.ui.shouldEmitLevelSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiIdlePolicyTest {

    @Test
    fun `单档60Hz屏幕不切换低刷新率`() {
        assertNull(selectIdleRefreshRateHz(listOf(60f), 25))
        assertNull(selectIdleRefreshRateHz(listOf(60f, 60f), 30))
        assertNull(selectIdleRefreshRateHz(emptyList(), 25))
    }

    @Test
    fun `多档高刷屏在预览帧率允许时选择低刷档`() {
        assertEquals(60f, selectIdleRefreshRateHz(listOf(60f, 90f, 120f), 25))
        assertEquals(60f, selectIdleRefreshRateHz(listOf(120f, 60f, 90f), 60))
        assertEquals(90f, selectIdleRefreshRateHz(listOf(90f, 120f), 25))
    }

    @Test
    fun `预览帧率高于候选低刷档时不降刷新率`() {
        assertNull(selectIdleRefreshRateHz(listOf(60f, 90f, 120f), 120))
        assertNull(selectIdleRefreshRateHz(listOf(60f, 90f), 90))
    }

    @Test
    fun `活跃态微变化达到活跃步进即放行`() {
        assertTrue(
            shouldEmitLevelSample(
                prevValue = 0f,
                nextValue = LEVEL_ACTIVE_MIN_STEP_DEG,
                elapsedSinceEmitMs = 16L,
                idleLowRate = false
            )
        )
        assertFalse(
            shouldEmitLevelSample(
                prevValue = 0f,
                nextValue = 0.04f,
                elapsedSinceEmitMs = 1000L,
                idleLowRate = false
            )
        )
    }

    @Test
    fun `空闲态低节流拦截微抖且按100ms与步进放行`() {
        assertFalse(
            "空闲态不足100ms且未达大跳变阈值应拦截",
            shouldEmitLevelSample(0f, 0.3f, elapsedSinceEmitMs = 50L, idleLowRate = true)
        )
        assertTrue(
            "空闲态满100ms且变化超过0.25度应放行",
            shouldEmitLevelSample(0f, LEVEL_IDLE_MIN_STEP_DEG, elapsedSinceEmitMs = 100L, idleLowRate = true)
        )
        assertFalse(
            "空闲态即使时间足够但变化小于0.25度应过滤",
            shouldEmitLevelSample(0f, 0.1f, elapsedSinceEmitMs = 250L, idleLowRate = true)
        )
    }

    @Test
    fun `空闲态大幅转动即时直通不卡手`() {
        assertTrue(
            shouldEmitLevelSample(0f, LEVEL_WAKE_JUMP_DEG, elapsedSinceEmitMs = 16L, idleLowRate = true)
        )
        assertTrue(
            shouldEmitLevelSample(10f, 10f - LEVEL_WAKE_JUMP_DEG, elapsedSinceEmitMs = 16L, idleLowRate = true)
        )
    }
}
