package com.wotagei.cam.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * “只有 30fps 可用”的档位隐藏判据（plan36 §9）。
 *
 * 只隐藏 24/25 两档并给出口径提示；30 仍可用。任一 24/25 可用都不能隐藏——
 * 否则会把能在设备内抽帧的机型也推去播放器后处理。
 */
class OnlyThirtyFpsTest {

    @Test
    fun `只有30可用时隐藏24和25`() {
        assertTrue(onlyThirtyFpsAvailable(has30 = true, has24 = false, has25 = false))
    }

    @Test
    fun `30不可用不触发隐藏`() {
        assertFalse(onlyThirtyFpsAvailable(has30 = false, has24 = false, has25 = false))
    }

    @Test
    fun `24或25任一可用都不隐藏`() {
        assertFalse(onlyThirtyFpsAvailable(has30 = true, has24 = true, has25 = false))
        assertFalse(onlyThirtyFpsAvailable(has30 = true, has24 = false, has25 = true))
        assertFalse(onlyThirtyFpsAvailable(has30 = true, has24 = true, has25 = true))
    }
}
