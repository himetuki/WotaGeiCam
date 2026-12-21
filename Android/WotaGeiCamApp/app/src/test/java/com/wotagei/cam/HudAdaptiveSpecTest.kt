package com.wotagei.cam

import com.wotagei.cam.ui.design.HudRailSpec
import com.wotagei.cam.ui.design.dockScaleFor
import com.wotagei.cam.ui.design.railSpecFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HUD 自适应纯函数守卫（2026-12-21 全界面适配返工）：
 * Dock 比例由实际可用宽高算出（不固定 334×88 硬塞手机横屏）；轨道规格按带高与条目数动态选，
 * 必须给上下留出 ≥14% 呼吸区，避免 6 项机械填满。
 */
class HudAdaptiveSpecTest {

    @Test
    fun `设计基准1600x900保持Pixso原尺寸`() {
        assertEquals(1f, dockScaleFor(1600f, 900f), 0.0001f)
        assertEquals(1f, dockScaleFor(2000f, 1200f), 0.0001f)
    }

    @Test
    fun `手机横屏800x360的Dock缩到约六成而不是334dp`() {
        val s = dockScaleFor(800f, 360f)
        assertEquals(0.62f, s, 0.001f)
        val w = 334f * s
        val h = 88f * s
        assertTrue("Dock 宽应 ≤ 42% 屏宽，实际 $w / 800", w <= 800f * 0.42f + 0.01f)
        assertTrue("Dock 高应落在 50..60dp，实际 $h", h in 50f..60f)
    }

    @Test
    fun `窄竖屏受宽度上限约束不撑满`() {
        val s = dockScaleFor(320f, 568f)
        val w = 334f * s
        assertTrue("Dock 宽应 ≤ 76% 屏宽，实际 $w / 320", w <= 320f * 0.76f + 0.01f)
        assertTrue("Dock 不可缩得过小", s >= 0.58f)
    }

    @Test
    fun `大屏横屏按高度插值并保留上限`() {
        assertEquals(0.8f, dockScaleFor(1280f, 720f), 0.001f)
        assertEquals(1f, dockScaleFor(2400f, 1600f), 0.001f)
    }

    @Test
    fun `轨道规格随带高动态选择`() {
        assertEquals(HudRailSpec.Standard, railSpecFor(900, 6))
        assertEquals(HudRailSpec.Standard, railSpecFor(720, 6))
        assertEquals(HudRailSpec.Compact, railSpecFor(400, 6))
        assertEquals(HudRailSpec.Mini, railSpecFor(304, 6))
    }

    @Test
    fun `Mini档6项总高在304dp带内留出呼吸区`() {
        val spec = HudRailSpec.Mini
        val itemH = spec.button.value + spec.dotGap.value + spec.labelLineHeight.value
        val total = 6 * itemH + 5 * spec.itemGap.value
        assertTrue("Mini 6 项总高 $total 应 ≤ 304×0.86（不塞满）", total <= 304f * 0.86f + 0.01f)
        assertTrue("Mini 仍需可辨识圆钮 ≥ 28dp", spec.button.value >= 28f)
    }

    @Test
    fun `条目少时不会误降到Mini`() {
        assertEquals(HudRailSpec.Standard, railSpecFor(304, 3))
    }
}
