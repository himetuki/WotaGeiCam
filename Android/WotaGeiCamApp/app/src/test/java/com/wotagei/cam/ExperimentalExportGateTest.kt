package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 30→24/25 补弧导出属于实验功能（plan36 §11.3）：高级或实验任一关闭时，
 * 播放器不得显示补弧入口/弹层，避免“极简版仍能改画面”。
 */
class ExperimentalExportGateTest {

    private fun main(rel: String): String = KotlinSourceScan.mainSourceText(rel)

    @Test
    fun `播放器补弧入口由高级与实验双门控`() {
        val player = main("player/PlayerScreen.kt")
        assertTrue(
            "实验有效值必须是 高级 && 实验",
            player.contains("WotaSettings.advanced(prefs) && WotaSettings.experimental(prefs)")
        )
        assertTrue("入口必须包在实验门里", player.contains("if (experimentalOn) {"))
        assertTrue("弹层也必须再判一次", player.contains("arcMenu && experimentalOn"))
        assertTrue("设置返回必须重读总开关", player.contains("settingsEpoch++"))
        assertTrue("关闭实验时必须收起已开的弹层", player.contains("if (!experimentalOn) arcMenu = false"))
    }
}
