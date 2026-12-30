package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.source.KotlinSourceScan.bodyOf
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import com.wotagei.cam.ui.design.menuMotionParamsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 紧凑菜单弹层 [WotaMenuPopup] 与设置页「动画风格」三档联动及自适应液态玻璃壳的守卫与单元测试。
 */
class WotaMenuPopupMotionTest {

    @Test
    fun `菜单动效参数随PLAIN与FLUENT与LIQUID及reduced准确切换`() {
        val plain = menuMotionParamsFor(MotionSpec(MotionMode.PLAIN, timeScale = 1f, reduced = false))
        assertFalse(plain.animateEntrance)
        assertEquals(1f, plain.initialScale, 0f)
        assertEquals(0f, plain.riseDp, 0f)
        assertFalse(plain.staggerRows)
        assertEquals(0.98f, plain.rowPressScale, 0f)

        val fluent = menuMotionParamsFor(MotionSpec(MotionMode.FLUENT, timeScale = 1f, reduced = false))
        assertTrue(fluent.animateEntrance)
        assertEquals(0.95f, fluent.initialScale, 0f)
        assertEquals(4f, fluent.riseDp, 0f)
        assertFalse(fluent.staggerRows)
        assertEquals(0.97f, fluent.rowPressScale, 0f)

        val liquid = menuMotionParamsFor(MotionSpec(MotionMode.LIQUID, timeScale = 1f, reduced = false))
        assertTrue(liquid.animateEntrance)
        assertEquals(0.88f, liquid.initialScale, 0f)
        assertEquals(8f, liquid.riseDp, 0f)
        assertTrue(liquid.staggerRows)
        assertEquals(0.97f, liquid.rowPressScale, 0f)

        // 系统减少动效：即使是 LIQUID 也立即降级为无入场动画、无错峰、无按压缩放
        val reducedLiquid = menuMotionParamsFor(MotionSpec(MotionMode.LIQUID, timeScale = 1f, reduced = true))
        assertFalse(reducedLiquid.animateEntrance)
        assertEquals(1f, reducedLiquid.initialScale, 0f)
        assertEquals(0f, reducedLiquid.riseDp, 0f)
        assertFalse(reducedLiquid.staggerRows)
        assertEquals(1f, reducedLiquid.rowPressScale, 0f)
    }

    @Test
    fun `WotaMenuPopup接线三档动画且宽度自适应无死黑底`() {
        val masked = codeOnly(KotlinSourceScan.mainSourceText("ui/design/Widgets.kt"))
        val popup = bodyOf(masked, "WotaMenuPopup")
        val row = bodyOf(masked, "WotaMenuRow")
        assertTrue("必须读取 LocalMotion.current", popup.contains("LocalMotion.current"))
        assertTrue("必须通过 menuMotionParamsFor 解析动效参数", popup.contains("menuMotionParamsFor("))
        assertTrue("必须通过 CompositionLocalProvider 透传 LocalMotion", popup.contains("LocalMotion provides motion"))
        assertTrue("主体入场必须走 motion.float", popup.contains("motion.float"))
        assertTrue("弹窗宽度必须使用 IntrinsicSize.Max 自适应内容", popup.contains("IntrinsicSize.Max"))
        assertFalse("不得残留旧 0.80f 死黑遮罩底板", popup.contains("alpha = 0.80f"))
        assertTrue("液态档错峰行入场必须走 motion.staggerIn", row.contains("motion.staggerIn"))
        assertTrue("按压微缩必须走 motion.press", row.contains("motion.press"))
    }

    @Test
    fun `全仓二级弹窗统一接入WotaGlassDialog与三档动画且视频卡片含即时收藏钮`() {
        val widgets = codeOnly(KotlinSourceScan.mainSourceText("ui/design/Widgets.kt"))
        val dialogShell = bodyOf(widgets, "WotaGlassDialog")
        assertTrue("WotaGlassDialog 必须走 GlassSurface", dialogShell.contains("GlassSurface("))
        assertTrue("WotaGlassDialog 必须走 WotaGlass.regular", dialogShell.contains("tier = WotaGlass.regular"))
        assertTrue("WotaGlassDialog 必须走 WotaShape.menu", dialogShell.contains("corner = WotaShape.menu"))
        assertTrue("WotaGlassDialog 必须读取 LocalMotion.current", dialogShell.contains("LocalMotion.current"))
        assertTrue("WotaGlassDialog 必须走 menuMotionParamsFor", dialogShell.contains("menuMotionParamsFor("))
        assertTrue("WotaGlassDialog 必须走 motion.float", dialogShell.contains("motion.float"))

        val gallery = codeOnly(KotlinSourceScan.mainSourceText("media/GalleryScreen.kt"))
        assertTrue("GalleryGlassDialog 必须委托 WotaGlassDialog", bodyOf(gallery, "GalleryGlassDialog").contains("WotaGlassDialog("))
        assertTrue("ClipCard 必须放置 CardLikeButton", bodyOf(gallery, "ClipCard").contains("CardLikeButton("))
        assertTrue(
            "CardLikeButton 必须位于更多操作按钮之前",
            bodyOf(gallery, "ClipCard").indexOf("CardLikeButton(") <
                bodyOf(gallery, "ClipCard").indexOf("Icons.Outlined.MoreHoriz")
        )

        val mediaAccess = codeOnly(KotlinSourceScan.mainSourceText("ui/dialog/MediaAccessDialog.kt"))
        assertTrue("MediaAccessDialog 必须接入 WotaGlassDialog", mediaAccess.contains("WotaGlassDialog("))

        val settings = codeOnly(KotlinSourceScan.mainSourceText("ui/SettingsScreen.kt"))
        assertTrue("UpdatePromptDialog 必须接入 WotaGlassDialog", bodyOf(settings, "UpdatePromptDialog").contains("WotaGlassDialog("))
        assertTrue("UpdateDownloadDialog 必须接入 WotaGlassDialog", bodyOf(settings, "UpdateDownloadDialog").contains("WotaGlassDialog("))

        val main = codeOnly(KotlinSourceScan.mainSourceText("ui/MainActivity.kt"))
        assertTrue("MainActivity 权限提示框必须接入 WotaGlassDialog", main.contains("WotaGlassDialog("))

        val guide = codeOnly(KotlinSourceScan.mainSourceText("ui/SettingVisualGuideDialog.kt"))
        assertTrue("SettingVisualGuideDialog 必须联动 LocalMotion.current", guide.contains("LocalMotion.current"))
        assertTrue("SettingVisualGuideDialog 必须走 menuMotionParamsFor", guide.contains("menuMotionParamsFor("))
    }
}
