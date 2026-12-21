package com.wotagei.cam

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.anim.LiquidSpring
import com.wotagei.cam.ui.anim.WotaSpring
import com.wotagei.cam.ui.design.NoticeTone
import com.wotagei.cam.ui.design.Popups
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaDock
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaSpace
import com.wotagei.cam.ui.design.WotaStarRing
import com.wotagei.cam.ui.design.wotaGlassShouldDegrade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-12-21 全界面改造 · P0 设计系统守卫（纯 JVM）。
 *
 * 钉住规范 §0 / §2 / §3 / 画布 04 的数值真源：
 * - 液态玻璃 4 档 alpha/blur、1vp 高光/描边、叠层 ≤2、Android <API31 0.72 实底；
 * - 官方圆角 8 档与旧字段映射、4vp 栅格（含 48）；
 * - 弹窗尺寸/内距默认值；
 * - §2.0 深色色板与三级文本。
 */
class GlassTokensTest {

    @Test
    fun `液态玻璃四档与高光描边符合规范`() {
        val all = WotaGlass.all
        assertEquals(4, all.size)
        assertEquals(listOf(0.28f, 0.42f, 0.58f, 0.72f), all.map { it.alpha })
        assertEquals(listOf(20.dp, 32.dp, 40.dp, 48.dp), all.map { it.blur })
        assertEquals(listOf("glassThin", "glassRegular", "glassThick", "glassUltra"), all.map { it.name })
        assertEquals(0.30f, WotaGlass.HIGHLIGHT_ALPHA, 0f)
        assertEquals(0.20f, WotaGlass.BORDER_ALPHA, 0f)
        assertTrue(all.all { it.highlightAlpha == 0.30f && it.borderAlpha == 0.20f })
    }

    @Test
    fun `Android低版本回退0点72实底且最多叠两层`() {
        assertEquals(0.72f, WotaGlass.FALLBACK_SOLID_ALPHA, 0f)
        assertTrue(WotaGlass.all.all { it.fallbackAlpha == 0.72f })
        assertEquals(2, WotaGlass.MAX_LAYERS)
        assertFalse(wotaGlassShouldDegrade(0))
        assertFalse(wotaGlassShouldDegrade(1))
        assertTrue(wotaGlassShouldDegrade(2))
        assertTrue(wotaGlassShouldDegrade(3))
    }

    @Test
    fun `官方圆角八档与旧字段映射`() {
        assertEquals(
            listOf(2.dp, 4.dp, 6.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp),
            listOf(
                WotaShape.level1, WotaShape.level2, WotaShape.level3, WotaShape.level4,
                WotaShape.level5, WotaShape.level6, WotaShape.level7, WotaShape.sheet,
            )
        )
        // 旧字段全部落回合法 token，避免非规范圆角残留
        assertEquals(WotaShape.level7, WotaShape.card)
        assertEquals(WotaShape.sheet, WotaShape.dialog)
        assertEquals(WotaShape.level7, WotaShape.menu)
        assertEquals(WotaShape.level6, WotaShape.button)
        assertEquals(WotaShape.level4, WotaShape.chip)
        assertEquals(WotaShape.level4, WotaShape.icon)
        assertEquals(WotaShape.level2, WotaShape.check)
        assertEquals(WotaShape.level6, WotaShape.radiusCard)
        assertEquals(WotaShape.level6, WotaShape.radiusLarge)
        assertEquals(WotaShape.level4, WotaShape.radiusSmall)
        assertEquals(WotaShape.level5, WotaShape.radiusMedium)
    }

    @Test
    fun `WotaSpring按v2点3槽位值转发到LiquidSpring`() {
        assertEquals(0.32f, WotaSpring.float.response, 0f)
        assertEquals(0.65f, WotaSpring.float.dampingFraction, 0f)
        assertEquals(0.42f, WotaSpring.offset.response, 0f)
        assertEquals(0.80f, WotaSpring.offset.dampingFraction, 0f)
        assertEquals(0.20f, WotaSpring.press.response, 0f)
        assertEquals(0.90f, WotaSpring.press.dampingFraction, 0f)
        val spec = WotaSpring.spec<Float>(WotaSpring.float)
        assertEquals(0.65f, spec.dampingRatio, 0.0001f)
        assertEquals(LiquidSpring.stiffnessOf(0.32f), spec.stiffness, 0.5f)
    }

    @Test
    fun `提示条语义色按画布14取色`() {
        fun hex(c: androidx.compose.ui.graphics.Color) = c.toArgb()
        assertEquals(0xFFED6F21.toInt(), hex(NoticeTone.Warn.dotColor))
        assertEquals(0xFF64BB5C.toInt(), hex(NoticeTone.Success.dotColor))
        assertEquals(0xFFE84026.toInt(), hex(NoticeTone.Error.dotColor))
        assertEquals(0xFFA6A6A6.toInt(), hex(NoticeTone.Neutral.dotColor))
        assertEquals(0xFF1F71FF.toInt(), hex(NoticeTone.Info.dotColor))
    }

    @Test
    fun `Dock与星环几何采用画布334x88与行星56默认`() {
        val d = WotaDock.metrics
        assertEquals(334.dp, d.width)
        assertEquals(88.dp, d.height)
        assertEquals(45.dp, d.corner)
        assertEquals(22.dp, d.padding)
        assertEquals(64.dp, d.sideSlotWidth)
        assertEquals(48.dp, d.sideSlotHeight)
        assertEquals(24.dp, d.sideSlotCorner)
        assertEquals(37.dp, d.slotGap)
        assertEquals(0.55f, d.bodyAlpha, 0f)
        assertEquals(0.49f, d.borderAlpha, 0f)
        assertEquals(56.dp, WotaStarRing.spec.planetDiameter)
        assertEquals(88.dp, WotaStarRing.spec.ringDiameter)
        assertEquals(3.dp, WotaStarRing.spec.ringStroke)
        assertEquals(24f, WotaStarRing.spec.gapDegrees, 0f)
        assertEquals(2, WotaStarRing.spec.maxLayers)
        assertEquals(420, WotaStarRing.spec.burstDurationMs)
        assertEquals(112.dp, WotaStarRing.spec.orbitWidth)
        assertEquals(30.dp, WotaStarRing.spec.orbitHeight)
        assertEquals(90.dp, WotaStarRing.spec.haloDiameter)
    }

    @Test
    fun `4vp栅格包含48档`() {
        assertEquals(
            listOf(2.dp, 4.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp, 48.dp),
            listOf(
                WotaSpace.xxs, WotaSpace.xs, WotaSpace.s, WotaSpace.m,
                WotaSpace.l, WotaSpace.xl, WotaSpace.xxl, WotaSpace.xxxl,
            )
        )
    }

    @Test
    fun `弹窗尺寸与内距默认值符合规范`() {
        assertEquals(340.dp, Popups.recording.width)
        assertEquals(380.dp, Popups.player.width)
        assertEquals(440.dp, Popups.paper.width)
        assertEquals(320.dp, Popups.compact.width)
        assertEquals(40.dp, Popups.compact.rowHeight)
        val m = Popups.recording
        assertEquals(320.dp, m.minHeight)
        assertEquals(0.90f, m.maxHeightFraction, 0f)
        assertEquals(20.dp, m.padding)
        assertEquals(24.dp, m.sectionGap)
        assertEquals(48.dp, m.rowHeight)
        assertEquals(40.dp, m.compactRowHeight)
        assertEquals(WotaShape.sheet, m.corner)
        assertEquals(8.dp, m.anchorGap)
        // 进度/走查色板：录音/播放/相册/设置都在规范区间内
        assertTrue(Popups.recording.width.value in 320f..380f)
        assertTrue(Popups.player.width.value in 360f..420f)
        assertTrue(Popups.paper.width.value in 400f..560f)
    }

    @Test
    fun `深色色板符合v2点3定案`() {
        fun hex(c: androidx.compose.ui.graphics.Color) = c.toArgb()
        assertEquals(0xFF1F71FF.toInt(), hex(WotaColor.brand))
        assertEquals(0xFFE84026.toInt(), hex(WotaColor.warning))
        assertEquals(0xFFED6F21.toInt(), hex(WotaColor.alert))
        assertEquals(0xFF64BB5C.toInt(), hex(WotaColor.confirm))
        assertEquals(0xFF000000.toInt(), hex(WotaColor.bg))
        assertEquals(0xFF1A1A1A.toInt(), hex(WotaColor.surface))
        assertEquals(0xFF262626.toInt(), hex(WotaColor.layer))
        assertEquals(0xFF2E2E2E.toInt(), hex(WotaColor.surfaceHigher))
        assertEquals(0xFF3A3A3A.toInt(), hex(WotaColor.divider))
        assertEquals(0xFFFFFFFF.toInt(), hex(WotaColor.textHi))
        assertEquals(0xA8FFFFFF.toInt(), hex(WotaColor.textMid))
        assertEquals(0x66FFFFFF.toInt(), hex(WotaColor.textLo))
        // 旧字段映射同步到新语义，保持调用点零改动
        assertEquals(0xFF1F71FF.toInt(), hex(WotaColor.accent))
        assertEquals(0xFFE84026.toInt(), hex(WotaColor.rec))
        assertEquals(0xFFED6F21.toInt(), hex(WotaColor.warn))
        // accentSurface 仍保留旧 AA 安全面（白字 5.55:1），不随 brand 改成 #1F71FF
        assertEquals(0xFF0A59F7.toInt(), hex(WotaColor.accentSurface))
    }
}
