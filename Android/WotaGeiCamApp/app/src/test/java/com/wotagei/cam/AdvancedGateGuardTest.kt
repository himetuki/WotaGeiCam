package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 高级功能总开关的“不应用”守卫（plan36 §11.3）。
 *
 * 关态只隐藏控件是不够的：已持久化的 Glow/残影/色调/曲线/降噪如果继续下发，用户会得到
 * “极简版仍在偷偷调色/降噪”的假象。这里钉住组合期存在 effective 值，且录制 profile 的
 * 音频降噪也按总开关强制 OFF。
 */
class AdvancedGateGuardTest {

    private fun main(rel: String): String = KotlinSourceScan.mainSourceText(rel)

    @Test
    fun `高级关闭时所有画面算法走effective关值`() {
        val cam = main("ui/CameraScreen.kt")
        listOf(
            "val advancedOn = WotaSettings.advanced(settingsPrefs)",
            "effectiveFrameEffect = if (advancedOn) frameEffect else FrameEffect.NONE",
            "effectiveCurve = if (advancedOn) curveStack else com.wotagei.cam.core.CurveStack.IDENTITY",
            "effectiveTone = if (advancedOn) toneParams else com.wotagei.cam.core.ToneParams.IDENTITY",
            "effectiveGlow = if (advancedOn) glowParams else com.wotagei.cam.core.GlowParams.DEFAULT",
            "effectiveEcho = if (advancedOn) echoParams else com.wotagei.cam.core.EchoParams()",
            "effectiveVideoDenoise"
        ).forEach {
            assertTrue("高级关卡缺：$it", cam.contains(it))
        }
        assertTrue("Glow 下发必须走 effective", cam.contains("setGlowParams(effectiveGlow)"))
        assertTrue("残影下发必须走 effective", cam.contains("setEchoParams(effectiveEcho)"))
        assertTrue("曲线/色调下发必须走 effective", cam.contains("setCurve(effectiveCurve, effectiveTone)"))
    }

    @Test
    fun `高级关闭时降噪控件隐藏且录音档强制OFF`() {
        val cam = main("ui/CameraScreen.kt")
        assertTrue("高级控件必须从可见集过滤", cam.contains("advancedOn || p !in advancedPills"))
        assertTrue(
            "音频降噪必须按高级总开关回 OFF",
            cam.contains("if (WotaSettings.advanced(WotaSettings.of(app)))") &&
                cam.contains("com.wotagei.cam.core.AudioDenoise.OFF")
        )
        val settings = main("ui/SettingsScreen.kt")
        assertTrue("高级总开关默认关", settings.contains("getBoolean(KEY_ADVANCED, false)"))
        assertTrue("实验子开关默认关", settings.contains("getBoolean(KEY_EXPERIMENTAL, false)"))
    }

    @Test
    fun `高级关闭时HAL降噪也按OFF下发`() {
        val engine = main("camera/Camera2Engine.kt")
        assertTrue(
            "videoDenoiseActual 必须先看高级总开关",
            engine.contains("if (!params.advancedEnabled.value)")
        )
        assertTrue(
            "总开关翻转必须触发脏刷新",
            engine.contains("params.advancedEnabled.drop(1)")
        )
        val cam = main("ui/CameraScreen.kt")
        assertTrue("录制页必须把总开关写入参数总线", cam.contains("params.advancedEnabled.value = advancedOn"))
    }

    @Test
    fun `高级关闭时硬释放GL离屏资源`() {
        val gl = main("camera/GlRenderEngine.kt")
        listOf(
            "fun setAdvancedEnabled",
            "glowChain?.release()",
            "echoChain?.release()",
            "arcWeldPass?.release()"
        ).forEach { assertTrue("高级关态释放缺：$it", gl.contains(it)) }
        assertTrue(
            "高级关态必须清 glow/echo program 缓存",
            gl.contains("purgeAdvancedPrograms()") && gl.contains("if (key.glow || key.echo)")
        )
        val cam = main("ui/CameraScreen.kt")
        assertTrue("录制页必须把总开关下发给 GL", cam.contains("glEngine?.setAdvancedEnabled(advancedOn)"))
    }
}
