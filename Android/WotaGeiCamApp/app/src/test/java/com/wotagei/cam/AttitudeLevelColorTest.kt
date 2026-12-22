package com.wotagei.cam

import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.widget.horizonBubbleColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 2026-12-22 用户口径：俯仰仪图示态回正标准时中心气泡转绿，偏斜保持蓝。 */
class AttitudeLevelColorTest {
    @Test
    fun centerBubbleIsGreenWhenLevelBlueWhenTilted() {
        assertEquals(WotaColor.confirm, horizonBubbleColor(true))
        assertEquals(WotaColor.accent, horizonBubbleColor(false))
        assertNotEquals(horizonBubbleColor(true), horizonBubbleColor(false))
    }
}
