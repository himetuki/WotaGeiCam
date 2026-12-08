package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L3-B1 焊缝的结构守卫（plan36 §L3-B1）。
 *
 * 这里只钉“桥接算法/接线没有在重构里被换成混合或 CPU 回读”：
 * - shader 必须同时采当前/历史帧、按 8 方向、整颗颜色搬运（`add = ahead`），不能逐通道 max；
 * - 录制引擎必须先画离屏 cur、再焊缝、再 copyCurToPrev，最后才 stamp/swap；
 * - 默认必须关闭（零资源）；开关必须从 profile 下发。
 */
class ArcWeldGuardTest {

    private fun main(rel: String): String = KotlinSourceScan.mainSourceText(rel)

    @Test
    fun `焊缝shader只搬整颗历史高光不造色`() {
        val shaders = main("camera/Shaders.kt")
        assertTrue("必须定义 ARC_WELD_FS", shaders.contains("val ARC_WELD_FS"))
        listOf(
            "uniform sampler2D uCur",
            "uniform sampler2D uPrev",
            "uniform float uG",
            "uniform float uThreshold",
            "uniform float uMotion",
            "prevAhead",
            "motion >= uMotion",
            "la + lb > best",
            "add = ahead",
            "best > 0.0 ? add : cur"
        ).forEach {
            assertTrue("L3 shader 缺少桥接不变量：$it", shaders.contains(it))
        }
        val pass = main("camera/ArcWeldPass.kt")
        assertTrue("ArcWeldPass 必须下发运动门控", pass.contains("weldUMotion") && pass.contains("motion = 0.06f"))
        assertTrue("ArcWeldPass 必须有 setMotion", pass.contains("fun setMotion"))
    }

    @Test
    fun `引擎走先离屏再焊缝再历史拷贝的顺序`() {
        val engine = main("camera/GlRenderEngine.kt")
        listOf(
            "fun setArcWeld",
            "private fun drawEncoderWelded",
            "weld.curFbo()",
            "weld.drawWelded()",
            "weld.copyCurToPrev()"
        ).forEach {
            assertTrue("L3 引擎接线缺少：$it", engine.contains(it))
        }
        val order = listOf("weld.curFbo()", "weld.drawWelded()", "weld.copyCurToPrev()")
            .map { engine.indexOf(it) }
        assertTrue("L3 顺序必须是 离屏→焊缝→历史拷贝，实际=$order", order == order.sorted())
    }

    @Test
    fun `焊缝默认关闭且从profile下发`() {
        val profile = main("record/RecordProfile.kt")
        assertTrue("arcWeld 必须默认 false", profile.contains("val arcWeld: Boolean = false"))
        val screen = main("ui/CameraScreen.kt")
        assertTrue(
            "起录必须下发 arcWeld 与 g/threshold/motion",
            screen.contains("profile.arcWeld, profile.arcWeldG, profile.arcWeldThreshold, profile.arcWeldMotion")
        )
        val settings = main("ui/SettingsScreen.kt")
        assertTrue("arc_weld_enabled 默认 false", settings.contains("prefs.getBoolean(KEY_ARC_WELD, false)"))
        assertTrue("g 默认 1.5 且夹 0.5..3", settings.contains("getFloat(KEY_ARC_WELD_G, 1.5f).coerceIn(0.5f, 3.0f)"))
        assertTrue(
            "threshold 默认 0.55 且夹 0.3..0.8",
            settings.contains("getFloat(KEY_ARC_WELD_THRESHOLD, 0.55f).coerceIn(0.3f, 0.8f)")
        )
        assertTrue(
            "motion 默认 0.06 且夹 0.02..0.15",
            settings.contains("getFloat(KEY_ARC_WELD_MOTION, 0.06f).coerceIn(0.02f, 0.15f)")
        )
        assertTrue(
            "L3 必须由 高级+实验+功能 三段门控",
            settings.contains("advanced(prefs) && experimental(prefs) && arcWeld(prefs)")
        )
        assertTrue("高级开关关闭时必须隐藏实验区", settings.contains("if (advancedOn) {"))
        assertTrue("录制页必须读 effective 值", screen.contains("arcWeldEffective"))
        val gl = main("camera/GlRenderEngine.kt")
        assertTrue("L3-B1 日志必须诚实标注没有 CPU 拟合", gl.contains("noCpuFit=true"))
    }
}
