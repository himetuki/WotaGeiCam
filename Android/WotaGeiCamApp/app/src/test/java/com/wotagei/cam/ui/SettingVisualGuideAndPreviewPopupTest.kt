package com.wotagei.cam.ui

import android.content.SharedPreferences
import com.wotagei.cam.player.formatScrubTimecode
import com.wotagei.cam.player.shouldLiveSeekMainVideo
import com.wotagei.cam.player.shouldShowFramePreviewPopup
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceFile
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1. 「预览小窗」开关持久化（默认开启）与内置播放器双模式（小窗 vs 主画面直览）行为测试；
 * 2. 设置页 13 项矢量 Info 图标 + 真实/模拟效果预览弹窗接线与「绝不在开关/配置时自动弹出」守卫。
 */
class SettingVisualGuideAndPreviewPopupTest {

    private class FakePrefs : SharedPreferences {
        private val map = HashMap<String, Any?>()
        override fun getAll(): MutableMap<String, *> = HashMap(map)
        override fun getString(key: String, def: String?): String? = map[key] as String? ?: def
        override fun getStringSet(key: String, def: MutableSet<String>?): MutableSet<String>? = def
        override fun getInt(key: String, def: Int): Int = (map[key] as Int?) ?: def
        override fun getLong(key: String, def: Long): Long = (map[key] as Long?) ?: def
        override fun getFloat(key: String, def: Float): Float = (map[key] as Float?) ?: def
        override fun getBoolean(key: String, def: Boolean): Boolean = (map[key] as Boolean?) ?: def
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            override fun putString(key: String, value: String?) = apply { map[key] = value }
            override fun putStringSet(key: String, value: MutableSet<String>?) = apply { map[key] = value }
            override fun putInt(key: String, value: Int) = apply { map[key] = value }
            override fun putLong(key: String, value: Long) = apply { map[key] = value }
            override fun putFloat(key: String, value: Float) = apply { map[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { map[key] = value }
            override fun remove(key: String) = apply { map.remove(key) }
            override fun clear() = apply { map.clear() }
            override fun commit(): Boolean = true
            override fun apply() = Unit
        }
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    @Test
    fun `预览小窗开关缺键默认开启且读写回环一致`() {
        val prefs = FakePrefs()
        assertTrue("预览小窗默认必须为开启", WotaSettings.playerScrubPreviewPopup(prefs))
        WotaSettings.setPlayerScrubPreviewPopup(prefs, false)
        assertFalse(WotaSettings.playerScrubPreviewPopup(prefs))
        WotaSettings.setPlayerScrubPreviewPopup(prefs, true)
        assertTrue(WotaSettings.playerScrubPreviewPopup(prefs))
    }

    @Test
    fun `开启小窗与关闭小窗主画面直览严格互斥`() {
        // 未进入逐帧态：两者均不激活
        assertFalse(shouldShowFramePreviewPopup(frameScrubActive = false, popupEnabled = true))
        assertFalse(shouldLiveSeekMainVideo(frameScrubActive = false, popupEnabled = true))
        assertFalse(shouldShowFramePreviewPopup(frameScrubActive = false, popupEnabled = false))
        assertFalse(shouldLiveSeekMainVideo(frameScrubActive = false, popupEnabled = false))

        // 开启「预览小窗」：只显示小窗，不直寻主画面
        assertTrue(shouldShowFramePreviewPopup(frameScrubActive = true, popupEnabled = true))
        assertFalse(shouldLiveSeekMainVideo(frameScrubActive = true, popupEnabled = true))

        // 关闭「预览小窗」：不显示小窗，改为直接以主视频画面实时预览
        assertFalse(shouldShowFramePreviewPopup(frameScrubActive = true, popupEnabled = false))
        assertTrue(shouldLiveSeekMainVideo(frameScrubActive = true, popupEnabled = false))
    }

    @Test
    fun `逐帧时间码格式化精确输出MMSSFF`() {
        assertEquals("00:00.00", formatScrubTimecode(0L, 25f))
        assertEquals("00:09.12", formatScrubTimecode(9_480L, 25f))
        assertEquals("01:02.15", formatScrubTimecode(62_500L, 30f))
    }

    @Test
    fun `全部13项视觉预览均接入设置页且使用矢量Info图标而非emoji字符`() {
        val settingsSrc = codeOnly(mainSourceText("ui/SettingsScreen.kt"))
        val rawGuide = mainSourceText("ui/SettingVisualGuideDialog.kt")
        val guideSrc = codeOnly(rawGuide)
        val rawSettings = mainSourceText("ui/SettingsScreen.kt")

        // 1. 全部 13 项 SettingVisualGuide 均在设置页接入
        assertEquals(13, allVisualGuides().size)
        allVisualGuides().forEach { guide ->
            assertTrue(
                "设置页漏接 SettingVisualGuide.${guide.name}",
                settingsSrc.contains("SettingVisualGuide.${guide.name}")
            )
        }

        // 2. 图标使用矢量 Icons.Outlined.Info，绝不使用 emoji 字符 ℹ️ (U+2139)
        assertTrue("Info 按钮必须使用矢量 Icons.Outlined.Info", guideSrc.contains("Icons.Outlined.Info"))
        assertFalse("SettingsScreen 禁止使用字符 ℹ/ℹ️", rawSettings.contains("\u2139"))
        assertFalse("SettingVisualGuideDialog 禁止使用字符 ℹ/ℹ️", rawGuide.contains("\u2139"))

        // 3. 精简文案与内嵌模式合法性守卫：底部文案须精简至最多两行以内、默认选中索引合法
        assertTrue(
            "弹窗底部说明需保持精简紧凑（<=44 字），避免挤压主体画布",
            allVisualGuides().all { it.summary.length <= 44 }
        )
        allVisualGuides().forEach { guide ->
            if (guide.modeOptions.isNotEmpty()) {
                assertTrue(
                    "${guide.name} 的 defaultMode 必须落在 modeOptions 范围内",
                    guide.defaultMode in guide.modeOptions.indices
                )
            }
        }

        // 4. 仅由点击 Info 图标触发打开（activeGuide 赋值仅 2 处：LocalSettingGuideOpener 与 onDismiss）
        val assignments = Regex("""activeGuide\s*=""").findAll(settingsSrc).count()
        assertEquals(
            "activeGuide 仅允许在 LocalSettingGuideOpener 和 onDismiss 两处写入（禁止在开关/配置回调中自动弹出）",
            2,
            assignments
        )
    }

    @Test
    fun `全部13项视觉预览接入真实摄影底图与液态玻璃组件守卫`() {
        val rawGuide = mainSourceText("ui/SettingVisualGuideDialog.kt")
        val guideSrc = codeOnly(rawGuide)
        var cursor: File? = mainSourceFile("ui/SettingVisualGuideDialog.kt").parentFile
        while (cursor != null && !File(cursor, "res/drawable-nodpi").isDirectory) {
            cursor = cursor.parentFile
        }
        val resDir = cursor?.let { File(it, "res/drawable-nodpi") }
        assertTrue(
            "预览底图资源目录 res/drawable-nodpi 应存在",
            resDir != null && resDir.isDirectory
        )
        val stageJpg = File(resDir, "guide_bg_stage.jpg")
        val viewfinderJpg = File(resDir, "guide_bg_viewfinder.jpg")
        assertTrue("暗场舞台底图 guide_bg_stage.jpg 必须存在且非空", stageJpg.isFile && stageJpg.length() > 20_000L)
        assertTrue("暮色取景底图 guide_bg_viewfinder.jpg 必须存在且非空", viewfinderJpg.isFile && viewfinderJpg.length() > 20_000L)

        assertTrue("预览弹窗必须加载真实暗场舞台底图", guideSrc.contains("R.drawable.guide_bg_stage"))
        assertTrue("预览弹窗必须加载真实暮色取景底图", guideSrc.contains("R.drawable.guide_bg_viewfinder"))
        assertTrue("预览弹窗必须复用真实 GlassSurface 液态玻璃容器", guideSrc.contains("GlassSurface("))
        assertTrue("预览弹窗必须使用真实 wotaGlass 液态玻璃修饰", guideSrc.contains("wotaGlass("))
        assertTrue("预览小窗必须还原真机 FramePreviewOverlay 逐帧角标与帧码", rawGuide.contains("逐帧") && rawGuide.contains("实时直览"))
        assertTrue("预览小窗必须还原真实播放器顶栏 fps 与运输控件", rawGuide.contains("25.0 fps") && guideSrc.contains("SkipPrevious"))
        assertTrue("预览弹窗进度条必须复用真实星闪算法", guideSrc.contains("computeFrameScrubSparkles("))
    }
}
