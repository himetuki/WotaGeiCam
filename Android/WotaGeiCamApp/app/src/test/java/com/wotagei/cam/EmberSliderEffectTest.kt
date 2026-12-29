package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import com.wotagei.cam.ui.design.EmberPalette
import com.wotagei.cam.ui.design.computeEmberRakeSparkles
import com.wotagei.cam.ui.design.stepEmberHeat
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 全站滑块「燃薪拖动特效」守卫：
 * 1. 纯函数验证微粒数量/微小尺寸/安全边界/拖动反方向尾迹；
 * 2. 激活轨道暗红→暖橙炭火渐变与拖动升温提亮逻辑；
 * 3. 起燃响应快且松手快速熄灭；
 * 4. 全站滑块（PillSlider / ContinuousSlider / SettingsScreen / BtSpeakerPanel / CameraScreen MarkerSpread / WotaSeekBar）
 *    与设置页滑杆演示全部接入统一燃薪引擎，且 WotaSeekBar 保留帧步进蓝色星闪专属模式。
 */
class EmberSliderEffectTest {

    private fun redOf(argb: Int) = (argb ushr 16) and 0xFF
    private fun greenOf(argb: Int) = (argb ushr 8) and 0xFF
    private fun blueOf(argb: Int) = argb and 0xFF
    private fun brightness(argb: Int) = redOf(argb) + greenOf(argb) + blueOf(argb)

    @Test
    fun `静止零粒子且拖动6颗微弱炭烬微粒严格留在安全边界内`() {
        assertTrue("静止 heat=0 必须零粒子", computeEmberRakeSparkles(0.3f, 0f, 0f).isEmpty())
        assertTrue("低于起燃阈值必须零粒子", computeEmberRakeSparkles(0.3f, 0.02f, 0f).isEmpty())

        val phases = listOf(0f, 0.17f, 0.39f, 0.63f, 0.84f, 0.96f)
        listOf(false, true).forEach { wide ->
            var minAlpha = 1f
            var maxAlpha = 0f
            phases.forEach { ph ->
                val list = computeEmberRakeSparkles(ph, heat = 1f, dragDir = 0.8f, wideSpread = wide)
                assertEquals("必须为 6 颗微粒", 6, list.size)
                val maxDx = if (wide) 12.5f else 10.5f
                val minDy = if (wide) -10.5f else -14.0f
                val maxDy = if (wide) 4.5f else 4.0f
                list.forEach { sp ->
                    assertTrue("横向不得越界: dx=${sp.dxDp}", abs(sp.dxDp) <= maxDx + 0.001f)
                    assertTrue("纵向不得越界(防画布裁切): dy=${sp.dyDp}", sp.dyDp in minDy - 0.001f..maxDy + 0.001f)
                    assertTrue("半径必须极微弱 <=1.35dp: ${sp.radiusDp}", sp.radiusDp in 0.45f..1.35f)
                    assertTrue("透明度需克制 <=0.88: ${sp.alpha}", sp.alpha in 0f..0.88f)
                    assertTrue("色调档位需在 0..2: ${sp.colorTier}", sp.colorTier in 0..2)
                    if (sp.alpha < minAlpha) minAlpha = sp.alpha
                    if (sp.alpha > maxAlpha) maxAlpha = sp.alpha
                }
            }
            assertTrue("跨相位微粒必须有明显生灭明暗变化: range=${maxAlpha - minAlpha}", maxAlpha - minAlpha > 0.25f)
        }
    }

    @Test
    fun `拖动方向产生反方向微尾迹散逸`() {
        val phase = 0.31f
        val rightSamples = List(6) { i ->
            computeEmberRakeSparkles((phase + i * 0.07f) % 1f, heat = 1f, dragDir = 1f).map { it.dxDp }.average()
        }.average()
        val leftSamples = List(6) { i ->
            computeEmberRakeSparkles((phase + i * 0.07f) % 1f, heat = 1f, dragDir = -1f).map { it.dxDp }.average()
        }.average()
        assertTrue(
            "向右拖动时微粒应略偏推子左后方（反方向拖尾），实际 right=$rightSamples left=$leftSamples",
            rightSamples < leftSamples - 1.0
        )
    }

    @Test
    fun `激活轨道为暗红到暖橙炭火渐变且拖动升温提亮`() {
        // 静止态：起点暗红、终点暖橙
        val coolStart = EmberPalette.trackStartArgb(0f)
        val coolEnd = EmberPalette.trackEndArgb(0f)
        assertTrue("静止起点应为暗红(r>g)", redOf(coolStart) > greenOf(coolStart) + 40)
        assertTrue("静止起点应足够克制(非荧光亮红)", redOf(coolStart) < 0xC0)
        assertTrue("静止终点应为暖橙(r>g>b)", redOf(coolEnd) > greenOf(coolEnd) && greenOf(coolEnd) > blueOf(coolEnd) + 40)
        assertTrue("静止终点暖橙清晰可辨", redOf(coolEnd) >= 0xD0)

        // 升温态：起/中/终三段色温与亮度均高于静止态
        val hotStart = EmberPalette.trackStartArgb(1f)
        val hotMid = EmberPalette.trackMidArgb(1f)
        val coolMid = EmberPalette.trackMidArgb(0f)
        val hotEnd = EmberPalette.trackEndArgb(1f)
        assertTrue("升温起点应更亮", brightness(hotStart) > brightness(coolStart))
        assertTrue("升温中段应更亮", brightness(hotMid) > brightness(coolMid))
        assertTrue("升温终点应更暖亮", brightness(hotEnd) > brightness(coolEnd))

        // 推子炭芯：拖动升温后更明亮
        assertTrue(
            "推子内芯须随拖动升温变亮",
            brightness(EmberPalette.thumbCoreArgb(1f)) > brightness(EmberPalette.thumbCoreArgb(0f))
        )
    }

    @Test
    fun `按住约起燃且松手240ms内快速熄灭`() {
        var heat = 0f
        // 按住 12 帧 × 16ms ≈ 192ms
        repeat(12) {
            heat = stepEmberHeat(heat, active = true, speed01 = 0.5f, dtMs = 16L)
        }
        assertTrue("按住拖动须快速起燃(>0.85)", heat > 0.85f)

        // 松手 15 帧 × 16ms = 240ms：必须基本熄灭完毕
        repeat(15) {
            heat = stepEmberHeat(heat, active = false, speed01 = 0f, dtMs = 16L)
        }
        assertTrue("松手 240ms 后须快速熄灭(<0.08)，实际=$heat", heat < 0.08f)

        // 再经过 8 帧必须完全归零
        repeat(8) {
            heat = stepEmberHeat(heat, active = false, speed01 = 0f, dtMs = 16L)
        }
        assertEquals("最终必须完全归零", 0f, heat, 0.0001f)
    }

    @Test
    fun `全站滑块与视频进度条均已接入燃薪引擎守卫`() {
        val emberSrc = codeOnly(mainSourceText("ui/design/EmberSlider.kt"))
        val popupSrc = codeOnly(mainSourceText("ui/design/PillPopup.kt"))
        val paramSrc = codeOnly(mainSourceText("ui/widget/ParamSlider.kt"))
        val settingsSrc = codeOnly(mainSourceText("ui/SettingsScreen.kt"))
        val btSrc = codeOnly(mainSourceText("ui/dialog/BtSpeakerPanel.kt"))
        val camSrc = codeOnly(mainSourceText("ui/CameraScreen.kt"))
        val playerSrc = codeOnly(mainSourceText("player/PlayerScreen.kt"))
        val guideSrc = codeOnly(mainSourceText("ui/SettingVisualGuideDialog.kt"))

        // 1. EmberSlider 核心：静止零帧循环与减少动效降级在场，且不含禁用 API
        assertTrue("EmberSlider 必须遵循 LocalMotion 减少动效闸门", emberSrc.contains("LocalMotion.current") && emberSrc.contains("permBreathEnabled"))
        assertTrue("EmberSlider 必须提供通用 EmberSlider 组件", emberSrc.contains("fun EmberSlider("))
        assertFalse("EmberSlider 禁止使用动画颜色 API", emberSrc.contains("animateColorAsState"))

        // 2. PillSlider 接入燃薪
        assertTrue("PillSlider 必须接入燃薪状态与绘制", popupSrc.contains("rememberEmberSliderInteraction(") && popupSrc.contains("drawEmberTrackAndThumb("))

        // 3. ContinuousSlider 接入 EmberSlider
        assertTrue("ContinuousSlider 必须改用 EmberSlider", paramSrc.contains("EmberSlider("))

        // 4. SettingsScreen 弧焊缝三根原生 Slider 全部迁为 EmberSlider
        assertTrue(
            "SettingsScreen 不得残留原生 Material Slider 调用（全部走 EmberSlider）",
            !Regex("""(?<![A-Za-z])Slider\(""").containsMatchIn(settingsSrc) && settingsSrc.contains("EmberSlider(")
        )

        // 5. BtSpeakerPanel 音量滑杆接入 EmberSlider 且保留只读总闸
        assertTrue("BtSpeakerPanel 音量滑杆必须走 EmberSlider", btSrc.contains("EmberSlider("))
        assertTrue("BtSpeakerPanel 必须保留 enabled = maxVolume > 0 && editable 只读总闸", btSrc.contains("enabled = maxVolume > 0 && editable"))

        // 6. CameraScreen 站位线间距滑杆接入燃薪
        assertTrue("CameraScreen 间距滑杆必须接入燃薪引擎", camSrc.contains("rememberEmberSliderInteraction(") && camSrc.contains("drawEmberTrackAndThumb("))

        // 7. WotaSeekBar 接入燃薪并保留帧步进蓝星闪与上移微提示
        assertTrue("WotaSeekBar 必须接入燃薪状态", playerSrc.contains("rememberEmberSliderState()"))
        assertTrue("WotaSeekBar 激活轨道必须使用暗红→暖橙炭火渐变", playerSrc.contains("EmberPalette.trackColors("))
        assertTrue("WotaSeekBar 拖动必须绘制微弱燃薪火星", playerSrc.contains("drawEmberSparkles("))
        assertTrue("WotaSeekBar 必须保留帧步进蓝色星闪", playerSrc.contains("computeFrameScrubSparkles("))
        assertTrue("WotaSeekBar 必须保留普通上移微提示", playerSrc.contains("computeUpwardScrubHint("))

        // 8. 设置页「滑杆连续微调」演示同步燃薪
        assertTrue("设置页滑杆预览应同步燃薪视觉", guideSrc.contains("EmberPalette.trackColors(") && guideSrc.contains("drawEmberSparkles("))
    }
}
