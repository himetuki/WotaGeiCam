package com.wotagei.cam

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.ui.design.HudDockSlotSpec
import com.wotagei.cam.ui.design.HudP1Colors
import com.wotagei.cam.ui.design.HudRailSpec
import com.wotagei.cam.ui.design.HudReadoutSpec
import com.wotagei.cam.ui.design.HudTopBar
import com.wotagei.cam.ui.design.HudTopButtonSpec
import com.wotagei.cam.ui.design.StarRingMotion
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaDock
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaStarRing
import com.wotagei.cam.ui.design.WotaToolCapsuleSpec
import com.wotagei.cam.ui.design.WotaToolCapsuleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-12-21 全界面改造 · P1-A 录制页 HUD 视觉 token / 公共组件守卫（纯 JVM，不跑 Compose 运行时）。
 *
 * 钉两类东西：
 * 1. 数值真源：画布 05（顶栏 4 钮 / 6+6 工具列 / 读数 3×2 / Dock 侧槽）、画布 22 星环动效参数、
 *    画布 87 工具胶囊三主题参数；并复查 P0 `DockSpec.kt` 的 Dock 334×88 与星环 56/88/3/24/420/112/30/90
 *    没有被本块改动（`GlassTokensTest` 的既有断言同样保持有效）。
 * 2. 源码锚点：组件函数在场、按压走 `LocalMotion`、无限动画走 keyframes、命中区走
 *    `WotaHit.min` / `WotaHit.recordTouch`、星环几何从 `WotaStarRing.spec` 派生、三主题走
 *    `wotaGlass(WotaGlass.thin, …)`，且新源码不出现 MotionHygiene 红线的任何禁用 API。
 */
class HudP1TokensTest {

    // ---------------------------------------------------------------- 工具列（画布 05 §1.2）

    @Test
    fun `轨道圆钮 token 与画布 05 逐项一致`() {
        val s = HudRailSpec.Standard
        assertEquals(40.dp, s.button)
        assertEquals(18.dp, s.icon)
        assertEquals(9.sp, s.label)
        assertEquals(3.dp, s.dotGap)
        assertEquals(8.dp, s.itemGap)
        assertEquals(24.dp, s.edgeInset)
        assertEquals(63.dp, s.pitch)
        assertEquals(0xFF0A0A0A.toInt(), s.circleFill.toArgb())
        assertEquals(0.18f, s.borderAlpha, 0f)
        assertEquals(0.92f, s.iconTint.alpha, 0.003f)
        assertEquals(Color.White.copy(alpha = 0.92f), s.iconTint)
        assertEquals(0xFFA6A6A6.toInt(), s.labelColor.toArgb())
        assertEquals(HudP1Colors.textMid, s.labelColor)
        assertEquals(12.sp, s.labelLineHeight)
        assertEquals(0.18f, s.selectedFillAlpha, 0f)
        assertEquals(0.55f, s.selectedBorderAlpha, 0f)
        // 节距自洽：40 圆 + 3 间隙 + 12 标签行高 + 8 件间隙 = 63
        assertEquals(s.pitch, s.button + s.dotGap + s.labelLineHeight.value.dp + s.itemGap)
        // 颜色 token：实底 #0A0A0A、标签 #A6A6A6
        assertEquals(0xFF0A0A0A.toInt(), HudP1Colors.railCircle.toArgb())
        assertEquals(0xFFA6A6A6.toInt(), HudP1Colors.textMid.toArgb())
    }

    @Test
    fun `轨道紧凑档 36dp 8sp 50 节距可配置`() {
        val c = HudRailSpec.Compact
        assertEquals(36.dp, c.button)
        assertEquals(16.dp, c.icon)
        assertEquals(8.sp, c.label)
        assertEquals(50.dp, c.pitch)
        assertEquals(2.dp, c.dotGap)
        assertEquals(10.sp, c.labelLineHeight)
        assertEquals(c.pitch, c.button + c.dotGap + c.labelLineHeight.value.dp + c.itemGap)
        // 紧凑档沿用标准档的颜色/描边/图标色
        assertEquals(HudRailSpec.Standard.circleFill, c.circleFill)
        assertEquals(HudRailSpec.Standard.borderAlpha, c.borderAlpha, 0f)
        assertEquals(HudRailSpec.Standard.iconTint, c.iconTint)
        assertEquals(HudRailSpec.Standard.labelColor, c.labelColor)
    }

    // ---------------------------------------------------------------- 顶栏 4 钮（画布 05 §1.1）

    @Test
    fun `顶栏钮 token 与圆角 token 取档一致`() {
        val s = HudTopButtonSpec()
        assertEquals(32.dp, s.size)
        // 画布 r10 不在官方 8 档内：默认取最近 token level5 = 12，画布原值登记在 canvasCorner
        assertEquals(WotaShape.level5, s.corner)
        assertEquals(12.dp, s.corner)
        assertEquals(10.dp, s.canvasCorner)
        assertTrue(
            "绘制圆角必须落在官方 8 档内（不能同时用 10dp 绘制却声称合规）",
            s.corner in listOf(
                WotaShape.level1, WotaShape.level2, WotaShape.level3, WotaShape.level4,
                WotaShape.level5, WotaShape.level6, WotaShape.level7, WotaShape.sheet,
            )
        )
        assertEquals(0.08f, s.fillAlpha, 0f)
        assertEquals(0.18f, s.borderAlpha, 0f)
        assertEquals(14.dp, s.icon)
        assertEquals(0xFFA6A6A6.toInt(), s.iconTint.toArgb())
        assertEquals(16.dp, s.gap)
        assertEquals(0.18f, s.selectedFillAlpha, 0f)
        assertEquals(0.55f, s.selectedBorderAlpha, 0f)

        assertEquals(HudTopButtonSpec.Default, HudTopBar.button)
        assertEquals(4, HudTopBar.buttonCount)
        assertEquals(4, HudTopBar.order.size)
        assertEquals(listOf("stanceHint", "stanceLine", "split", "settings"), HudTopBar.order)
    }

    // ---------------------------------------------------------------- 读数（画布 05 §1.4）

    @Test
    fun `读数 token 9sp 15sp 六项三列两行`() {
        val s = HudReadoutSpec()
        assertEquals(9.sp, s.label)
        assertEquals(12.sp, s.labelLineHeight)
        assertEquals(15.sp, s.value)
        assertEquals(20.sp, s.valueLineHeight)
        assertEquals(4.dp, s.labelToValueGap)
        assertEquals(15.dp, s.rowGap)
        assertEquals(51.dp, s.rowPitch)
        assertEquals(139.dp, s.columnPitch)
        assertEquals(3, s.wideColumns)
        assertEquals(2, s.wideRows)
        assertEquals(2, s.narrowColumns)
        assertEquals(6, s.itemCount)
        assertEquals(s.wideColumns * s.wideRows, s.itemCount)
        assertEquals(0xFFA6A6A6.toInt(), s.labelColor.toArgb())
        assertEquals(0xFFFFFFFF.toInt(), s.valueColor.toArgb())
        assertEquals(WotaColor.textHi, s.valueColor)
        // 行距自洽：标签 12 + 标签→值 4 + 值 20 + 行间 15 = 51
        assertEquals(
            s.rowPitch,
            s.labelLineHeight.value.dp + s.labelToValueGap + s.valueLineHeight.value.dp + s.rowGap,
        )
    }

    // ---------------------------------------------------------------- 星环（画布 05 + 22）

    @Test
    fun `星环动效常量与 P0 几何派生一致`() {
        val m = StarRingMotion
        assertEquals(12_000, m.idlePeriodMs)
        assertEquals(4_000, m.recordingPeriodMs)
        assertEquals(6.8f, m.satelliteDiameter, 0f)
        assertEquals(24f, m.tiltDeg, 0f)
        assertEquals(0.02f, m.breathScale, 0f)
        assertEquals(4_000, m.breathPeriodMs)
        assertEquals(420, m.burstMs)
        assertEquals(160, m.stopSettleMs)
        assertEquals(0.22f, m.innerOrbitAlpha, 0f)
        assertEquals(0.22f, m.ringTrackAlpha, 0f)

        // 05/11/P0：行星 56（待确认 52）/ 环 88 / 环宽 3 / 缺口 24° / 最多 2 层 / 扩散 420
        val ring = WotaStarRing.spec
        assertEquals(56.dp, ring.planetDiameter)
        assertEquals(56.dp, m.planetDiameter)
        assertEquals(88.dp, ring.ringDiameter)
        assertEquals(88.dp, m.ringDiameter)
        assertEquals(3.dp, ring.ringStroke)
        assertEquals(3.dp, m.ringStroke)
        assertEquals(24f, ring.gapDegrees, 0f)
        assertEquals(24f, m.gapDegrees, 0f)
        assertEquals(2, ring.maxLayers)
        assertEquals(2, m.maxLayers)
        assertEquals(420, ring.burstDurationMs)
        assertEquals(420, m.burstDurationMs)
        assertEquals(m.burstMs, m.burstDurationMs)
        assertEquals(112.dp, ring.orbitWidth)
        assertEquals(112.dp, m.orbitWidth)
        assertEquals(30.dp, ring.orbitHeight)
        assertEquals(30.dp, m.orbitHeight)
        assertEquals(90.dp, ring.haloDiameter)
        assertEquals(90.dp, m.haloDiameter)

        // 22 动画细节：内轨道 88×20 @22% 1vp、高光 14、卫星 6.8、画布 120
        assertEquals(88.dp, m.innerOrbitWidth)
        assertEquals(20.dp, m.innerOrbitHeight)
        assertEquals(1.dp, m.innerOrbitStroke)
        assertEquals(2.dp, m.orbitStroke)
        assertEquals(14.dp, m.highlightDiameter)
        assertEquals(6.8f, m.satelliteDiameter.dp.value, 0f)
        assertEquals(120.dp, m.canvasSize)

        // 颜色：蓝环 brand 90% / 轨道 alert 50% / 光晕 brand 14% / 行星 rec / 高光白 25% / 卫星 alert
        assertEquals(WotaColor.brand.copy(alpha = 0.90f), m.ringColor)
        assertEquals(0.90f, m.ringColor.alpha, 0.003f)
        assertEquals(WotaColor.alert.copy(alpha = 0.50f), m.orbitColor)
        assertEquals(0.50f, m.orbitColor.alpha, 0.003f)
        assertEquals(WotaColor.alert.copy(alpha = 0.22f), m.innerOrbitColor)
        assertEquals(WotaColor.brand.copy(alpha = 0.14f), m.haloColor)
        assertEquals(0.14f, m.haloColor.alpha, 0.003f)
        assertEquals(WotaColor.rec, m.planetColor)
        assertEquals(Color.White.copy(alpha = 0.25f), m.planetHighlightColor)
        assertEquals(0.25f, m.planetHighlightColor.alpha, 0.003f)
        assertEquals(WotaColor.alert, m.satelliteColor)
    }

    // ---------------------------------------------------------------- Dock 侧槽与 P0 值不回退

    @Test
    fun `Dock 侧槽色与 P0 几何保持未改`() {
        // P0 Dock 334×88：本次不改 DockSpec，这里复查关键值防止被顺手改掉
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
        // 三段账：22 + 64 + 37 + 88 + 37 + 64 + 22 = 334
        assertEquals(334.dp, d.padding * 2 + d.sideSlotWidth * 2 + d.slotGap * 2 + d.ring.ringDiameter)

        // 侧槽：64×48 r24，白 10% 底 + 白 16% 边
        assertEquals(64.dp, HudDockSlotSpec.width)
        assertEquals(48.dp, HudDockSlotSpec.height)
        assertEquals(24.dp, HudDockSlotSpec.corner)
        assertEquals(WotaDock.metrics.sideSlotCorner, HudDockSlotSpec.corner)
        assertEquals(WotaShape.level7, HudDockSlotSpec.cornerToken)
        assertEquals(HudDockSlotSpec.corner, HudDockSlotSpec.cornerToken)
        assertEquals(0.10f, HudDockSlotSpec.FILL_ALPHA, 0f)
        assertEquals(0.16f, HudDockSlotSpec.BORDER_ALPHA, 0f)
        assertEquals(Color.White.copy(alpha = 0.10f), HudDockSlotSpec.fill)
        assertEquals(Color.White.copy(alpha = 0.16f), HudDockSlotSpec.border)
        assertEquals(10.sp, HudDockSlotSpec.label)
        assertEquals(WotaColor.textHi, HudDockSlotSpec.labelColor)
        assertEquals(7.sp, HudDockSlotSpec.subLabel)
        assertEquals(0xFFA6A6A6.toInt(), HudDockSlotSpec.subLabelColor.toArgb())

        // 相册缩略图栈：30×16 r4 #ED6F21@0.45（白 28% 边）+ 上叠 30×7 r4 #1F71FF@0.40
        assertEquals(WotaColor.alert.copy(alpha = 0.45f), HudDockSlotSpec.galleryCard)
        assertEquals(WotaColor.brand.copy(alpha = 0.40f), HudDockSlotSpec.galleryTop)
        assertEquals(Color.White.copy(alpha = 0.28f), HudDockSlotSpec.galleryBorder)
        assertEquals(30.dp, HudDockSlotSpec.galleryCardWidth)
        assertEquals(16.dp, HudDockSlotSpec.galleryCardHeight)
        assertEquals(4.dp, HudDockSlotSpec.galleryCardCorner)
        assertEquals(7.dp, HudDockSlotSpec.galleryTopHeight)
    }

    // ---------------------------------------------------------------- 工具胶囊 87 三主题

    @Test
    fun `工具胶囊 96x40 r20 三主题参数完整`() {
        assertEquals(96.dp, WotaToolCapsuleSpec.width)
        assertEquals(40.dp, WotaToolCapsuleSpec.height)
        assertEquals(20.dp, WotaToolCapsuleSpec.corner)
        assertEquals(11.sp, WotaToolCapsuleSpec.textSize)
        assertEquals(0.07f, WotaToolCapsuleSpec.REST_FILL_ALPHA, 0f)
        assertEquals(0.12f, WotaToolCapsuleSpec.REST_BORDER_ALPHA, 0f)
        assertEquals(0.18f, WotaToolCapsuleSpec.SELECTED_FILL_ALPHA, 0f)
        assertEquals(0.55f, WotaToolCapsuleSpec.SELECTED_BORDER_ALPHA, 0f)
        assertEquals(Color.White.copy(alpha = 0.07f), WotaToolCapsuleSpec.restFill)
        assertEquals(Color.White.copy(alpha = 0.12f), WotaToolCapsuleSpec.restBorder)
        assertEquals(WotaColor.brand.copy(alpha = 0.18f), WotaToolCapsuleSpec.selectedFill)
        assertEquals(WotaColor.brand.copy(alpha = 0.55f), WotaToolCapsuleSpec.selectedBorder)

        val themes = WotaToolCapsuleTheme.values().map { it.name }
        assertEquals(listOf("None", "Base", "Quality"), themes)
        assertEquals(3, themes.size)
        assertEquals(WotaToolCapsuleTheme.Quality, WotaToolCapsuleSpec.defaultTheme)
        assertEquals(WotaToolCapsuleTheme.Quality, WotaToolCapsuleTheme.Default)

        // 三主题效果栈（画布 87：无效果 / BACKGROUND_BLUR(4) / GLASS(8)）
        assertEquals(4f, WotaToolCapsuleSpec.BASE_BLUR_DP, 0f)
        assertEquals(0.8f, WotaToolCapsuleSpec.QUALITY_LIGHT_INTENSITY, 0f)
        assertEquals(0.8f, WotaToolCapsuleSpec.QUALITY_REFRACTION, 0f)
        assertEquals(20f, WotaToolCapsuleSpec.QUALITY_DEPTH, 0f)
        assertEquals(0.2f, WotaToolCapsuleSpec.QUALITY_SPLAY, 0f)
        assertEquals(-45f, WotaToolCapsuleSpec.QUALITY_LIGHT_ANGLE_DEG, 0f)
    }

    // ---------------------------------------------------------------- 既有 token 不回退

    @Test
    fun `既有命中区与玻璃档位不被 P1-A 改动`() {
        assertEquals(48.dp, WotaHit.min)
        assertEquals(50.dp, WotaHit.recordTouch)
        assertEquals(0.28f, WotaGlass.thin.alpha, 0f)
        assertEquals(0.30f, WotaGlass.HIGHLIGHT_ALPHA, 0f)
        assertEquals(0.20f, WotaGlass.BORDER_ALPHA, 0f)
        // 顶栏 4 钮顺序 + 四钮视觉间距（16）由 48 命中盒 − 32 可视件得到
        assertEquals(HudTopButtonSpec().gap, WotaHit.min - HudTopButtonSpec().size)
    }

    // ---------------------------------------------------------------- 源码锚点

    private fun masked(relative: String): String =
        KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText(relative))

    @Test
    fun `HudP1 新源码不含 MotionHygiene 红线 API`() {
        val banned = listOf(
            "tween(",
            "animateColorAsState",
            "animateDpAsState",
            "animateIntAsState",
            "animateValueAsState",
            "animateRectAsState",
            "animateSizeAsState",
            "expandIn(",
            "shrinkOut(",
        )
        for (file in listOf("ui/design/HudP1.kt", "ui/design/HudP1Widgets.kt")) {
            val code = masked(file)
            banned.forEach { api ->
                assertFalse("$file 不得出现禁用动画 API：$api", code.contains(api))
            }
        }
    }

    @Test
    fun `HudP1 token 文件锚点齐全`() {
        val code = masked("ui/design/HudP1.kt")
        listOf(
            "data class HudRailSpec(",
            "data class HudTopButtonSpec(",
            "data class HudReadoutSpec(",
            "object HudP1Colors",
            "object HudTopBar",
            "object HudDockSlotSpec",
            "object StarRingMotion",
            "enum class WotaToolCapsuleTheme",
            "object WotaToolCapsuleSpec",
            "WotaShape.level5",
            "WotaShape.level7",
            "WotaDock.metrics",
            "WotaStarRing.spec",
        ).forEach { anchor ->
            assertTrue("HudP1.kt 缺少锚点：$anchor", code.contains(anchor))
        }
        // 星环几何/时长必须从 P0 spec 派生，不能复制数值另立真源
        listOf(
            "WotaStarRing.spec.planetDiameter",
            "WotaStarRing.spec.ringDiameter",
            "WotaStarRing.spec.ringStroke",
            "WotaStarRing.spec.gapDegrees",
            "WotaStarRing.spec.orbitWidth",
            "WotaStarRing.spec.orbitHeight",
            "WotaStarRing.spec.haloDiameter",
            "WotaStarRing.spec.burstDurationMs",
            "WotaStarRing.spec.maxLayers",
        ).forEach { anchor ->
            assertTrue("StarRingMotion 未从 P0 spec 派生：$anchor", code.contains(anchor))
        }
    }

    @Test
    fun `HudP1 组件源码锚点齐全`() {
        val code = masked("ui/design/HudP1Widgets.kt")
        listOf(
            "fun WotaTopIconButton(",
            "fun WotaRoundToolButton(",
            "fun HudReadoutText(",
            "fun WotaStarRingButton(",
            "fun WotaToolCapsule(",
        ).forEach { anchor ->
            assertTrue("HudP1Widgets.kt 缺少组件：$anchor", code.contains(anchor))
        }
        // 按压反馈：LocalMotion.press / pressScale（不使用 tween / 颜色动画）
        assertTrue(code.contains("LocalMotion.current"))
        assertTrue(code.contains("motion.pressScale"))
        assertTrue(code.contains("animationSpec = motion.press"))
        assertTrue(code.contains("animateFloatAsState("))
        assertTrue(code.contains("indication = null"))
        assertTrue(code.contains("combinedClickable("))
        assertTrue(code.contains("onLongClick"))
        // 命中区：顶栏/圆钮 48 盒、星环 50
        assertTrue(code.contains("WotaHit.min"))
        assertTrue(code.contains("WotaHit.recordTouch"))
        assertTrue(code.contains(".size(hitSize)"))
        assertTrue(code.contains("widthIn(min = hitSize)"))
        assertTrue(code.contains("requiredSize(canvasSize)"))
        // 星环无限旋转 / 呼吸 / 一次性起录扩散
        assertTrue(code.contains("rememberInfiniteTransition("))
        assertTrue(code.contains("infiniteRepeatable("))
        assertTrue(code.contains("keyframes {"))
        assertTrue(code.contains("Animatable(0f)"))
        assertTrue(code.contains("MotionMode.PLAIN"))
        assertTrue(code.contains("motion.durationMs != 0"))
        assertTrue(code.contains("StarRingMotion.tiltDeg"))
        assertTrue(code.contains("StarRingMotion.recordingPeriodMs"))
        assertTrue(code.contains("StarRingMotion.idlePeriodMs"))
        assertTrue(code.contains("StarRingMotion.breathScale"))
        assertTrue(code.contains("StarRingMotion.innerOrbitWidth"))
        assertTrue(code.contains("StarRingMotion.satelliteDiameter"))
        assertTrue(code.contains("planetDiameter"))
        assertTrue(code.contains("haloDiameter"))
        // 工具胶囊：三主题 + wotaGlass(WotaGlass.thin, …)
        assertTrue(code.contains("WotaToolCapsuleTheme.None"))
        assertTrue(code.contains("WotaToolCapsuleTheme.Base"))
        assertTrue(code.contains("WotaToolCapsuleTheme.Quality"))
        assertTrue(code.contains("wotaGlass("))
        assertTrue(code.contains("WotaGlass.thin"))
        // 裸读数不上玻璃（HudReadoutText 内无 wotaGlass / wotaCard / background）
        val readoutStart = code.indexOf("fun HudReadoutText(")
        val readoutEnd = code.indexOf("fun WotaStarRingButton(")
        assertTrue("HudReadoutText 定位失败", readoutStart >= 0 && readoutEnd > readoutStart)
        val readout = code.substring(readoutStart, readoutEnd)
        assertFalse("HudReadoutText 必须是无底裸文字", readout.contains("wotaGlass("))
        assertFalse("HudReadoutText 必须是无底裸文字", readout.contains("wotaCard("))
        assertFalse("HudReadoutText 必须是无底裸文字", readout.contains(".background("))
        assertFalse("HudReadoutText 必须是无底裸文字", readout.contains(".border("))
    }
}
