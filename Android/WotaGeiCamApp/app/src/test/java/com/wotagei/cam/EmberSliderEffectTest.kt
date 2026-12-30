package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import com.wotagei.cam.ui.design.EmberPalette
import com.wotagei.cam.ui.design.EmberSliderState
import com.wotagei.cam.ui.design.computeEmberFlameTail
import com.wotagei.cam.ui.design.computeEmberRakeSparkles
import com.wotagei.cam.ui.design.shouldUseEmberSlider
import com.wotagei.cam.ui.design.stepEmberHeat
import com.wotagei.cam.ui.design.stepEmberTailEnergy
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun `短焰尾按住不动零绘制且拖动方向反向拉出4颗短细拉丝焰粒`() {
        // 按住不动（tailEnergy=0）或无方向（dragDir=0）或静止（heat=0）必须无焰尾
        assertNull("静止无焰尾", computeEmberFlameTail(0.2f, heat = 0f, tailEnergy = 0.8f, dragDir = 1f))
        assertNull("按住不动(tailEnergy=0)不得长假尾巴", computeEmberFlameTail(0.2f, heat = 1f, tailEnergy = 0f, dragDir = 1f))
        assertNull("无明确拖动方向不得出焰尾", computeEmberFlameTail(0.2f, heat = 1f, tailEnergy = 0.8f, dragDir = 0f))

        listOf(false, true).forEach { wide ->
            // 向右拖动：尾巴严格落在推子左后方（dx < 0，且尾端比前端更靠左）
            val rightTail = computeEmberFlameTail(0.37f, heat = 1f, tailEnergy = 0.85f, dragDir = 1f, wideSpread = wide)
            assertNotNull("向右拖动必须产生短焰尾", rightTail)
            rightTail!!
            assertEquals(1f, rightTail.dirSign, 0.001f)
            assertTrue("热尾晕应短促克制: ${rightTail.glowLengthDp}", rightTail.glowLengthDp in 13.0f..29.5f)
            assertTrue("热尾晕透明度须克制 <=0.46: ${rightTail.glowAlpha}", rightTail.glowAlpha in 0.22f..0.46f)
            assertEquals("短细拉丝焰粒必须为 4 颗", 4, rightTail.streaks.size)
            rightTail.streaks.forEach { s ->
                assertTrue("向右拖尾巴必须位于推子左侧: start=${s.startDxDp}, end=${s.endDxDp}", s.endDxDp < s.startDxDp && s.startDxDp < 0f)
                val len = abs(s.endDxDp - s.startDxDp)
                assertTrue("单颗拉丝长度须短促清晰(4.0..11.0dp): $len", len in 4.0f..11.0f)
                assertTrue("拉丝粗细须精细(1.0..1.7dp): ${s.strokeDp}", s.strokeDp in 1.00f..1.70f)
                assertTrue("须贴近轨道窄带(|dy|<=4.2dp): ${s.startDyDp}, ${s.endDyDp}", abs(s.startDyDp) <= 4.2f && abs(s.endDyDp) <= 4.2f)
                assertTrue("透明度克制 <=0.92: ${s.alpha}", s.alpha in 0f..0.92f)
            }

            // 向左拖动：尾巴严格落在推子右后方（dx > 0，且尾端比前端更靠右）
            val leftTail = computeEmberFlameTail(0.37f, heat = 1f, tailEnergy = 0.85f, dragDir = -1f, wideSpread = wide)
            assertNotNull("向左拖动必须产生短焰尾", leftTail)
            leftTail!!.streaks.forEach { s ->
                assertTrue("向左拖尾巴必须位于推子右侧: start=${s.startDxDp}, end=${s.endDxDp}", s.endDxDp > s.startDxDp && s.startDxDp > 0f)
            }
        }
    }

    @Test
    fun `短焰尾跟手拉出且停手或松手约160ms迅速收短熄灭`() {
        var energy = 0f
        // 开始横向拖动 5 帧（80ms）：应迅速拉出
        repeat(5) {
            energy = stepEmberTailEnergy(energy, targetEnergy = 0.9f, active = true, dtMs = 16L)
        }
        assertTrue("横向拖动 80ms 内须迅速拉出短焰尾(>0.72)，实际=$energy", energy > 0.72f)

        // 拖动中手指停住不动（target=0）经 14 帧（224ms）：迅速收短
        var holdStill = energy
        repeat(14) {
            holdStill = stepEmberTailEnergy(holdStill, targetEnergy = 0f, active = true, dtMs = 16L)
        }
        assertTrue("拖动中停手约 220ms 内须迅速收短(<0.06)，实际=$holdStill", holdStill < 0.06f)

        // 松手经 11 帧（176ms）：更干脆熄灭
        var released = energy
        repeat(11) {
            released = stepEmberTailEnergy(released, targetEnergy = 0f, active = false, dtMs = 16L)
        }
        assertTrue("松手 176ms 后须基本熄灭(<0.04)，实际=$released", released < 0.04f)
        repeat(6) {
            released = stepEmberTailEnergy(released, targetEnergy = 0f, active = false, dtMs = 16L)
        }
        assertEquals("短焰尾最终必须完全归零", 0f, released, 0.0001f)
    }

    @Test
    fun `状态机按住不动零尾巴且快速折返折减旧方向尾能`() {
        val state = EmberSliderState()
        state.onDragStart()
        state.onValueChanged(0.40f) // 按下首点无位移
        assertEquals("按住不动首点不得产生焰尾动能", 0f, state.tailImpulse, 0.0001f)

        // 向右滑动
        state.onValueChanged(0.46f)
        assertTrue("向右滑动应注入焰尾动能", state.tailImpulse > 0.25f)
        assertTrue("向右滑动 tailDir 应为正", state.tailDir > 0.4f)

        // 模拟已有满尾能后突然反向折返向左
        state.tailEnergy = 0.90f
        state.onValueChanged(0.40f)
        assertTrue("反向折返须立刻折减旧方向尾能防生硬倒转", state.tailEnergy < 0.40f)
    }

    @Test
    fun `无动画模式与系统减少动效关闭燃薪滑块并恢复原样式`() {
        assertFalse("PLAIN(无动画) 必须停用燃薪滑块", shouldUseEmberSlider(MotionSpec(MotionMode.PLAIN, 1f)))
        assertFalse("系统减少动效必须停用燃薪滑块", shouldUseEmberSlider(MotionSpec(MotionMode.FLUENT, 1f, reduced = true)))
        assertFalse("LIQUID + 系统减少动效必须停用燃薪滑块", shouldUseEmberSlider(MotionSpec(MotionMode.LIQUID, 1f, reduced = true)))
        assertTrue("FLUENT(流畅) 应启用燃薪滑块", shouldUseEmberSlider(MotionSpec(MotionMode.FLUENT, 1f)))
        assertTrue("LIQUID(液态) 应启用燃薪滑块", shouldUseEmberSlider(MotionSpec(MotionMode.LIQUID, 1f)))
    }

    @Test
    fun `全站滑块与视频进度条均已接入燃薪引擎守卫`() {
        val motionSrc = codeOnly(mainSourceText("ui/anim/Motion.kt"))
        val emberSrc = codeOnly(mainSourceText("ui/design/EmberSlider.kt"))
        val popupSrc = codeOnly(mainSourceText("ui/design/PillPopup.kt"))
        val paramSrc = codeOnly(mainSourceText("ui/widget/ParamSlider.kt"))
        val settingsSrc = codeOnly(mainSourceText("ui/SettingsScreen.kt"))
        val btSrc = codeOnly(mainSourceText("ui/dialog/BtSpeakerPanel.kt"))
        val camSrc = codeOnly(mainSourceText("ui/CameraScreen.kt"))
        val playerSrc = codeOnly(mainSourceText("player/PlayerScreen.kt"))
        val guideSrc = codeOnly(mainSourceText("ui/SettingVisualGuideDialog.kt"))

        // 1. MotionSpec 单一总闸与 EmberSlider 核心（含短焰尾与无动画还原）
        assertTrue("MotionSpec 必须暴露 emberSliderEnabled 单一总闸", motionSrc.contains("val emberSliderEnabled"))
        assertTrue("EmberSlider 必须遵循 LocalMotion 无动画总闸", emberSrc.contains("LocalMotion.current") && emberSrc.contains("shouldUseEmberSlider("))
        assertTrue("EmberSlider 必须提供短焰尾热尾晕与拉丝焰粒绘制", emberSrc.contains("drawEmberFlameTailGlow(") && emberSrc.contains("drawEmberFlameTailStreaks("))
        assertTrue("EmberSlider 必须提供原版胶囊滑块降级绘制", emberSrc.contains("drawLegacyPillSliderTrackAndThumb("))
        assertTrue("EmberSlider 必须提供通用 EmberSlider 组件", emberSrc.contains("fun EmberSlider("))
        assertFalse("EmberSlider 禁止使用动画颜色 API", emberSrc.contains("animateColorAsState"))

        // 2. PillSlider 接入燃薪 + 短焰尾 + 无动画恢复原滑块
        assertTrue("PillSlider 必须接入燃薪状态、短焰尾与无动画降级", popupSrc.contains("isEmberSliderEnabled()") && popupSrc.contains("drawEmberTrackAndThumb(") && popupSrc.contains("drawLegacyPillSliderTrackAndThumb("))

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

        // 6. CameraScreen 站位线间距滑杆接入燃薪与无动画还原
        assertTrue("CameraScreen 间距滑杆必须接入燃薪引擎与无动画降级", camSrc.contains("isEmberSliderEnabled()") && camSrc.contains("drawEmberTrackAndThumb("))

        // 7. WotaSeekBar 接入燃薪、短焰尾与无动画还原，并保留帧步进蓝星闪与上移微提示
        assertTrue("WotaSeekBar 必须接入无动画总闸与燃薪状态", playerSrc.contains("isEmberSliderEnabled()") && playerSrc.contains("rememberEmberSliderState()"))
        assertTrue("WotaSeekBar 激活轨道必须使用暗红→暖橙炭火渐变", playerSrc.contains("EmberPalette.trackColors("))
        assertTrue("WotaSeekBar 拖动必须绘制短焰尾与微弱燃薪火星", playerSrc.contains("drawEmberFlameTailGlow(") && playerSrc.contains("drawEmberFlameTailStreaks(") && playerSrc.contains("drawEmberSparkles("))
        assertTrue("WotaSeekBar 必须保留帧步进蓝色星闪", playerSrc.contains("computeFrameScrubSparkles("))
        assertTrue("WotaSeekBar 必须保留普通上移微提示", playerSrc.contains("computeUpwardScrubHint("))

        // 8. 设置页「滑杆连续微调」演示同步燃薪、短焰尾与无动画还原
        assertTrue("设置页滑杆预览应同步燃薪、短焰尾与无动画降级", guideSrc.contains("isEmberSliderEnabled()") && guideSrc.contains("drawEmberFlameTailStreaks(") && guideSrc.contains("drawEmberSparkles("))
    }
}
