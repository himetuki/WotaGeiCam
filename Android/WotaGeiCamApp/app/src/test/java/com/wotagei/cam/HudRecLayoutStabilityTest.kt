package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import com.wotagei.cam.ui.GridCell
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudGridPlan
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudZone
import com.wotagei.cam.ui.ZonePlacement
import com.wotagei.cam.ui.gridSpanOf
import com.wotagei.cam.ui.isP1DefaultRailsAndReadout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 录制页 HUD 结构稳定守卫（r116 回归防线）：
 * 1. 仅动底栏 BOTTOM 纵坐标（如长按换栏）不得连坐破坏左右轨与右下 3×2 读数块的画布 05 默认排版；
 * 2. 真正改过左右轨/读数条目顺序或网格后仍正确回到自定义布局；
 * 3. 右轨未摆自定义格子时不得带着预计算 row=3..6 进网格造成顶部大片空洞；
 * 4. HudDockZone 走网格时行距须保底 railSpec.pitch，避免圆钮叠压；
 * 5. 底栏长按松手落回下栏时必须恢复 DEFAULT 哨兵（贴底居中），不钉死绝对坐标。
 */
class HudRecLayoutStabilityTest {

    @Test
    fun `底栏换栏不连坐破坏左右轨与读数默认排版`() {
        val def = HudLayoutTable.default()
        assertTrue("默认表必须命中默认排版", isP1DefaultRailsAndReadout(def))

        // 模拟底栏被写进 B,-1,266（典型长按底栏落盘形态）
        val bottomMoved = def.withZonePos(HudZone.BOTTOM, ZonePlacement.DEFAULT.xDp, 266)
        assertTrue(
            "仅改 BOTTOM 纵坐标不得把左右轨与右下 3×2 读数块踢回旧排版",
            isP1DefaultRailsAndReadout(bottomMoved)
        )

        // 用户真正拖动过右轨位置或重排条目时，必须退出默认排版尊重自定义
        val rightMoved = def.withZonePos(HudZone.RIGHT, 620, 88)
        assertFalse("移动右轨容器后应按自定义布局渲染", isP1DefaultRailsAndReadout(rightMoved))

        val plan = HudGridPlan(
            visible = HudEntry.ALL.toSet(),
            readoutPerRow = 3,
            rowPitchOf = { 68 },
            cellHeightOf = { 0 },
            spanOf = { gridSpanOf(it) }
        )
        val reordered = def.moveEntryTo(HudEntry.of(CamPill.GLOW), HudZone.RIGHT, 0, plan)
        assertFalse("重排条目后应按自定义布局渲染", isP1DefaultRailsAndReadout(reordered))

        val pinned = def.placeEntryAt(HudEntry.of(CamPill.BT), HudZone.RIGHT, 2, GridCell(0, 4), plan)
        assertFalse("自定义网格后应按自定义布局渲染", isP1DefaultRailsAndReadout(pinned))
    }

    @Test
    fun `录制页右轨防空洞防叠压与底栏下栏复原源码守卫`() {
        val camSrc = codeOnly(mainSourceText("ui/CameraScreen.kt"))
        val layerSrc = codeOnly(mainSourceText("ui/HudLayer.kt"))

        assertTrue(
            "CameraScreen 必须经 isP1DefaultRailsAndReadout 判定默认排版",
            camSrc.contains("isP1DefaultRailsAndReadout(hudLayout)")
        )
        assertTrue(
            "CameraScreen 右轨未自定义格子时必须用 visibleOrderOf + GridCell.DEFAULT 防顶部空洞",
            camSrc.contains("hudLayout.cellsOf(HudZone.RIGHT).isEmpty()")
        )
        assertTrue(
            "底栏松手落回下栏时必须写回 ZonePlacement.DEFAULT.yDp",
            camSrc.contains("if (snappedY == lower) ZonePlacement.DEFAULT.yDp else snappedY")
        )
        assertTrue(
            "HudDockZone 网格行距必须保底 railSpec.pitch 防圆钮叠压",
            layerSrc.contains("maxOf(hudGridRowPitchPx(zone, density), minRailPitchPx)")
        )
    }
}
