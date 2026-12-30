package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P3/P4 收尾回归守卫（2026-12-21 全界面改造）：
 * - 四级异常承载件（Toast 堆叠 / Banner / InlineNote / FullState）的规格不被回退；
 * - 相机/相册/播放/比较/设置页保持新承载件与语义色接入；
 * - LiquidMerge 运行期接线与俯仰仪右上独立叠加不被回退；
 * - HUD 手动读数小字保持 textHi（满足 §0.4 对比度）。
 */
class P3ComponentsGuardTest {

    private fun src(rel: String): String =
        KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText(rel))

    @Test
    fun `提示承载公共件规格在位`() {
        val notice = src("ui/design/Notice.kt")
        listOf(
            "fun WotaNotice(",
            "fun WotaNoticeStack(",
            "data class WotaNoticeData(",
            "fun WotaBanner(",
            "fun WotaInlineNote(",
            "fun WotaFullState(",
            "maxVisible: Int = 2",
            "durationMs: Long = 2600L",
            "Arrangement.spacedBy(8.dp)",
            "tier = WotaGlass.regular",
            "corner = WotaShape.level6",
            "liveRegion = LiveRegionMode.Polite",
            "LiveRegionMode.Polite",
        ).forEach { token ->
            assertTrue("Notice.kt 缺 P3 规格要件：$token", notice.contains(token))
        }
    }

    @Test
    fun `相机 Toast 堆叠与右上仪表叠加在位`() {
        val cam = src("ui/CameraScreen.kt")
        assertTrue("相机页提示必须走 WotaNoticeStack", cam.contains("WotaNoticeStack("))
        assertFalse("旧 HintBar 单槽必须已移除", cam.contains("HintBar("))
        assertTrue("相机 Toast 驻留 2600ms", cam.contains("HINT_MS = 2_600L"))
        assertTrue("俯仰仪右上独立叠加必须在场", cam.contains("AttitudeCard("))
        assertTrue("LEVEL 从右轨渲染列表剔除", cam.contains("rightRailItems"))
    }

    @Test
    fun `LiquidMerge 运行期接线不被回退`() {
        val hud = src("ui/HudLayer.kt")
        listOf(
            "mergePlanFor(motion.mode)",
            "mergeProgressWithHook(plan, absorbed",
            "wotaPillHost(scene, plan, progress, vertical = vertical)",
            "MergeScene.LENS",
            "MergeScene.THUMB",
            "chipTravelForScene(scene, MergeScene.LENS",
            "chipTravelForScene(scene, MergeScene.THUMB",
            "chipClicksAccepted(progress())",
        ).forEach { token ->
            assertTrue("HudLayer 缺 LiquidMerge 运行期接线：$token", hud.contains(token))
        }
    }

    @Test
    fun `HUD 手动读数保持白字对比度`() {
        val hud = src("ui/HudLayer.kt")
        assertTrue(
            "手动读数必须用 textHi（accent×hudScrim 4.33<4.5）",
            hud.contains("valueColor = if (manual) WotaColor.textHi else null")
        )
        assertFalse(
            "禁止回退到 accent 小字读数",
            hud.contains("valueColor = if (manual) WotaColor.accent else null")
        )
    }

    @Test
    fun `各页异常态接入新承载件与语义色`() {
        val gallery = src("media/GalleryScreen.kt")
        assertTrue("相册反馈条走堆叠 Toast", gallery.contains("WotaNoticeStack("))
        assertTrue("相册语义色映射在位", gallery.contains("galleryNoticeTone"))

        val settings = src("ui/SettingsScreen.kt")
        assertTrue("设置诊断状态带语义色", settings.contains("DiagStatus("))
        assertTrue("设置失败回执用 InlineNote", settings.contains("WotaInlineNote("))

        val player = src("player/PlayerScreen.kt")
        assertTrue("播放器缺失态用 FullState", player.contains("WotaFullState("))
        assertTrue("播放器进行中/结果用 Banner", player.contains("WotaBanner("))
        assertTrue("播放器结果条用 InlineNote", player.contains("WotaInlineNote("))
        assertTrue("播放器语义色映射在位", player.contains("playerNoticeTone"))

        val compare = src("player/CompareScreen.kt")
        assertTrue("比较页缺失态用 FullState", compare.contains("WotaFullState("))
        assertTrue("比较页结果条用 InlineNote", compare.contains("WotaInlineNote("))
        assertTrue("比较页语义色映射在位", compare.contains("compareNoticeTone"))
    }
}
