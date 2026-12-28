package com.wotagei.cam

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import com.wotagei.cam.core.LumaGrid
import com.wotagei.cam.core.LumaGridMath
import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.source.KotlinSourceScan.bodyOf
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.ui.design.sampleWindowRectLuma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 录制页 HUD 逐控件局部明暗自适应单元测试（2026-12-28）：
 * 覆盖：
 * 1. OpenGL 左下原点 → 屏幕左上原点 Y 轴翻转；
 * 2. 16:9 纯黑边按 0f 计入、跨黑边/画面边界精确面积加权；
 * 3. 同帧半暗半亮 + 黑边多控件互不联动；
 * 4. 逐控件独立双阈值滞回与 EMA 平滑；
 * 5. DIRECT 模式（grid == null）安全回退浅色模式；
 * 6. 零额外 glReadPixels 与去整轨 zoneBright 接线守卫。
 */
class HudLocalAdaptiveTest {

    /** 生成 64×64 OpenGL 左下原点 RGBA 缓冲（glY=0 为画面底边，glY=srcH-1 为画面顶边）。 */
    private fun makeGlRgba(
        srcW: Int = 64,
        srcH: Int = 64,
        pixelRgb: (x: Int, glY: Int) -> Triple<Int, Int, Int>,
    ): ByteArray {
        val out = ByteArray(srcW * srcH * 4)
        for (glY in 0 until srcH) {
            for (x in 0 until srcW) {
                val (r, g, b) = pixelRgb(x, glY)
                val i = (glY * srcW + x) * 4
                out[i] = r.coerceIn(0, 255).toByte()
                out[i + 1] = g.coerceIn(0, 255).toByte()
                out[i + 2] = b.coerceIn(0, 255).toByte()
                out[i + 3] = 255.toByte()
            }
        }
        return out
    }

    @Test
    fun `OpenGL左下原点正确Y翻转为屏幕左上原点网格`() {
        // OpenGL 坐标系：glY >= 32 为画面上半屏（纯白），glY < 32 为画面下半屏（纯黑）
        val rgba = makeGlRgba { _, glY ->
            if (glY >= 32) Triple(255, 255, 255) else Triple(0, 0, 0)
        }
        val grid = LumaGridMath.fromGlRgbaBottomUp(rgba, 64, 64, cols = 16, rows = 16)
        // 屏幕上半（row = 0..7）应为亮 1.0；下半（row = 8..15）应为暗 0.0
        for (r in 0..7) {
            assertEquals("屏幕顶部 row=$r 应映射为纯白 1.0", 1f, grid.at(8, r), 1e-4f)
        }
        for (r in 8..15) {
            assertEquals("屏幕底部 row=$r 应映射为纯黑 0.0", 0f, grid.at(8, r), 1e-4f)
        }

        val preview = Rect(240f, 0f, 2160f, 1080f)
        val topWidget = Rect(900f, 40f, 1100f, 160f)
        val bottomWidget = Rect(900f, 880f, 1100f, 1000f)
        assertEquals(1f, sampleWindowRectLuma(topWidget, preview, grid), 1e-4f)
        assertEquals(0f, sampleWindowRectLuma(bottomWidget, preview, grid), 1e-4f)
    }

    @Test
    fun `黑边区域恒返回0且跨黑边按实际重叠面积精确加权`() {
        // 全画面亮度固定 0.8f
        val grid = LumaGrid(16, 16, FloatArray(256) { 0.8f })
        val preview = Rect(240f, 0f, 2160f, 1080f)

        // 完全在左黑边 / 右黑边
        assertEquals(0f, sampleWindowRectLuma(Rect(10f, 100f, 200f, 300f), preview, grid), 1e-4f)
        assertEquals(0f, sampleWindowRectLuma(Rect(2200f, 100f, 2380f, 300f), preview, grid), 1e-4f)

        // 50% 在左黑边（0f）+ 50% 在画面（0.8f）→ 精确 0.4f
        assertEquals(0.4f, sampleWindowRectLuma(Rect(190f, 200f, 290f, 300f), preview, grid), 1e-4f)

        // 25% 在左黑边 + 75% 在画面（0.8f）→ 精确 0.6f
        assertEquals(0.6f, sampleWindowRectLuma(Rect(215f, 200f, 315f, 300f), preview, grid), 1e-4f)

        // 75% 在左黑边 + 25% 在画面（0.8f）→ 精确 0.2f
        assertEquals(0.2f, sampleWindowRectLuma(Rect(165f, 200f, 265f, 300f), preview, grid), 1e-4f)

        // IntRect 重载一致
        assertEquals(0.4f, sampleWindowRectLuma(IntRect(190, 200, 290, 300), preview, grid), 1e-4f)
    }

    @Test
    fun `同屏左暗右亮加左右黑边场景下各控件完全独立判定`() {
        // 左半画面暗（RGB=20 → luma≈0.078），右半画面亮（RGB=235 → luma≈0.922）
        val rgba = makeGlRgba { x, _ ->
            if (x < 32) Triple(20, 20, 20) else Triple(235, 235, 235)
        }
        val grid = LumaGridMath.fromGlRgbaBottomUp(rgba, 64, 64)
        val preview = Rect(240f, 0f, 2160f, 1080f) // 中心线 x = 1200

        val leftBlackBarBtn = Rect(24f, 400f, 120f, 500f)
        val leftDarkInfo = Rect(300f, 30f, 620f, 110f)
        val rightBrightReadout = Rect(1680f, 880f, 2080f, 1020f)
        val rightBlackBarBtn = Rect(2240f, 400f, 2360f, 500f)
        val dockLensSlotDark = Rect(960f, 920f, 1100f, 1040f)
        val dockThumbSlotBright = Rect(1300f, 920f, 1440f, 1040f)

        assertFalse(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(leftBlackBarBtn, preview, grid)))
        assertFalse(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(leftDarkInfo, preview, grid)))
        assertTrue(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(rightBrightReadout, preview, grid)))
        assertFalse(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(rightBlackBarBtn, preview, grid)))
        // 底 Dock 左镜头槽落在暗半屏 → 浅色模式；右相册槽落在亮半屏 → 深色模式
        assertFalse(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(dockLensSlotDark, preview, grid)))
        assertTrue(LumaGridMath.hysteresisBright(false, sampleWindowRectLuma(dockThumbSlotBright, preview, grid)))
    }

    @Test
    fun `逐控件独立滞回双阈值避免闪烁且彼此不串扰`() {
        var widgetABright = false
        var widgetBBright = false

        // A 缓慢升亮：0.43 未过 0.44 维持暗；0.45 跨过切亮
        widgetABright = LumaGridMath.hysteresisBright(widgetABright, 0.43f)
        widgetBBright = LumaGridMath.hysteresisBright(widgetBBright, 0.12f)
        assertFalse(widgetABright)
        assertFalse(widgetBBright)

        widgetABright = LumaGridMath.hysteresisBright(widgetABright, 0.45f)
        widgetBBright = LumaGridMath.hysteresisBright(widgetBBright, 0.12f)
        assertTrue("A 跨过 0.44 应切深色模式", widgetABright)
        assertFalse("B 仍在暗区不应被 A 联动", widgetBBright)

        // A 在死区 [0.38, 0.44] 内回落到 0.40 应继续保持深色模式
        widgetABright = LumaGridMath.hysteresisBright(widgetABright, 0.40f)
        assertTrue("A 落入滞回带 0.40 应维持深色模式", widgetABright)

        // A 跌破 0.38 退回浅色模式，同时 B 跨过 0.44 独立切入深色模式
        widgetABright = LumaGridMath.hysteresisBright(widgetABright, 0.37f)
        widgetBBright = LumaGridMath.hysteresisBright(widgetBBright, 0.72f)
        assertFalse("A 跌至 0.37 应退回浅色模式", widgetABright)
        assertTrue("B 独立进入亮区应切深色模式", widgetBBright)
    }

    @Test
    fun `EMA平滑与DIRECT无网格回退安全`() {
        val black = LumaGrid(16, 16, FloatArray(256) { 0f })
        val whiteRgba = makeGlRgba { _, _ -> Triple(255, 255, 255) }
        val step1 = LumaGridMath.fromGlRgbaBottomUp(whiteRgba, 64, 64, prev = black, emaAlpha = 0.55f)
        assertEquals(0.55f, step1.at(4, 4), 1e-4f)
        val step2 = LumaGridMath.fromGlRgbaBottomUp(whiteRgba, 64, 64, prev = step1, emaAlpha = 0.55f)
        assertEquals(0.7975f, step2.at(4, 4), 1e-4f)

        // DIRECT 模式 grid == null 或 preview == null 或空矩形，恒回退 0f（默认暗背景 → 浅色模式）
        val preview = Rect(240f, 0f, 2160f, 1080f)
        assertEquals(0f, sampleWindowRectLuma(Rect(400f, 200f, 600f, 400f), preview, null), 1e-6f)
        assertEquals(0f, sampleWindowRectLuma(Rect(400f, 200f, 600f, 400f), null, step2), 1e-6f)
        assertEquals(0f, sampleWindowRectLuma(Rect.Zero, preview, step2), 1e-6f)
    }

    @Test
    fun `源码守卫_零额外glReadPixels且去除整轨zoneBright与锚点一刀切`() {
        val gl = codeOnly(KotlinSourceScan.mainSourceText("camera/GlRenderEngine.kt"))
        assertEquals(
            "GlRenderEngine 仅允许复用既有 1 处 glReadPixels，禁止新增第二次 GPU 回读",
            1,
            KotlinSourceScan.occurrences(gl, "glReadPixels").size
        )
        assertTrue("GL 侧必须发布 sceneLumaGrid", gl.contains("sceneLumaGrid = grid"))

        val hudLayer = codeOnly(KotlinSourceScan.mainSourceText("ui/HudLayer.kt"))
        val dockBody = bodyOf(hudLayer, "HudDockZone")
        assertFalse(
            "HudDockZone 不许再用整轨共享 zoneBright 一刀切",
            dockBody.contains("zoneBright")
        )

        val screen = codeOnly(KotlinSourceScan.mainSourceText("ui/CameraScreen.kt"))
        assertTrue(
            "CameraScreen 必须经稳定 LocalHudLumaSource 下发网格",
            screen.contains("LocalHudLumaSource provides hudLumaSource")
        )
        assertEquals(
            "AI站位与站位线三弹窗必须按弹窗自身 onPlaced 落点矩形采样",
            3,
            KotlinSourceScan.occurrences(screen, "onPlaced =").size
        )
    }
}
