package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 分屏属于 plan36 的实验项：高级或实验任一关闭时，录制页不得再出现分屏入口，
 * 也不能从“对着左片练”的深链自动切进分屏。
 */
class ExperimentalSplitGateTest {

    @Test
    fun `分屏入口与自动进入都由实验门控`() {
        val camera = KotlinSourceScan.mainSourceText("ui/CameraScreen.kt")
        assertTrue(
            "实验有效值必须是 高级 && 实验",
            camera.contains("val experimentalOn = advancedOn && WotaSettings.experimental(settingsPrefs)")
        )
        assertTrue("关闭实验时必须收起分屏", camera.contains("if (!experimentalOn) splitOn = false"))
        assertTrue("深链自动进入必须判实验门", camera.contains("practiceLeftId != null && experimentalOn"))
        assertTrue(
            "入口图标必须在 if (experimentalOn) 里",
            camera.contains("if (experimentalOn) {\n                        WotaIconButton(")
        )
        assertTrue(
            "顶栏预留量必须随入口隐藏归零",
            camera.contains("val splitChromeReserveDp = if (experimentalOn)")
        )
    }
}
