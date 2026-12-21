package com.wotagei.cam

import com.wotagei.cam.ui.SettingsBlock
import com.wotagei.cam.ui.blocksOf
import com.wotagei.cam.ui.columnOfBlock
import com.wotagei.cam.ui.layoutPlanOf
import com.wotagei.cam.ui.settingsColumnCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设置页分区真源（`ui/SettingsLayout.kt`）的 JVM 单测。
 *
 * 期望值**全部手写字面量**（不调被测实现反推）：这样把枚举声明顺序、左右栏归属、宽度门限
 * 任何一处改坏，这里都会红。桥函数 [layoutPlanOf] 另配「并集 / 无重复 / 相对顺序」三条真断言——
 * 由定义直接推出的恒等式测不出实现退化，必须拿"计划 → 行为"的桥来判。
 */
class SettingsLayoutTest {

    /** 改造前单列自上而下的视觉顺序（手写，作为独立真源） */
    private val expectedOrder = listOf(
        SettingsBlock.DEFAULT,
        SettingsBlock.ORIENTATION,
        SettingsBlock.MOTION,
        // 2026-10-28 新增：亮度（取景器跟随系统 + 启动亮屏/起播渐亮），紧跟动效
        SettingsBlock.BRIGHTNESS,
        SettingsBlock.HUD,
        // 2026-10-21 新增：滑杆吸附（逐参数在刻度吸附 / 连续值之间切换），紧挨取景器显示
        SettingsBlock.SLIDER,
        SettingsBlock.STORAGE,
        SettingsBlock.REFLINE,
        SettingsBlock.LEVEL,
        SettingsBlock.COMPARE,
        SettingsBlock.TEXT,
        SettingsBlock.PERM,
        SettingsBlock.ABOUT,
        // 2026-11-23 新增：问题反馈（「WotaGeiCam issues」腾讯文档收集表入口），插在关于与诊断日志之间
        SettingsBlock.FEEDBACK,
        // 2026-10-09 新增：诊断日志（详细档开关 + 一键导出），排在最后 = 仍是"改造前单列顺序"的追加
        SettingsBlock.DIAG,
    )

    @Test
    fun `blocksOf恰好15项且顺序与改造前单列视觉顺序一致`() {
        assertEquals(expectedOrder, blocksOf())
        assertEquals(15, blocksOf().size)
    }

    @Test
    fun `columnOfBlock逐项点名_按画布03新分组`() {
        assertEquals(0, columnOfBlock(SettingsBlock.DEFAULT))
        assertEquals(0, columnOfBlock(SettingsBlock.ORIENTATION))
        assertEquals(0, columnOfBlock(SettingsBlock.MOTION))
        assertEquals(0, columnOfBlock(SettingsBlock.BRIGHTNESS))
        assertEquals(0, columnOfBlock(SettingsBlock.TEXT))
        assertEquals(0, columnOfBlock(SettingsBlock.PERM))
        assertEquals(0, columnOfBlock(SettingsBlock.STORAGE))
        assertEquals(0, columnOfBlock(SettingsBlock.FEEDBACK))
        assertEquals(1, columnOfBlock(SettingsBlock.HUD))
        assertEquals(1, columnOfBlock(SettingsBlock.REFLINE))
        assertEquals(1, columnOfBlock(SettingsBlock.LEVEL))
        assertEquals(1, columnOfBlock(SettingsBlock.COMPARE))
        assertEquals(1, columnOfBlock(SettingsBlock.DIAG))
        assertEquals(1, columnOfBlock(SettingsBlock.ABOUT))
        assertEquals(1, columnOfBlock(SettingsBlock.SLIDER))
    }

    @Test
    fun `settingsColumnCount在门限两侧与两个真机宽度上取值`() {
        // 门限 600：599 单栏、600 两栏
        assertEquals(1, settingsColumnCount(599))
        assertEquals(2, settingsColumnCount(600))
        // 本机真实可用宽度（竖屏 360dp / 横屏 766dp）
        assertEquals(1, settingsColumnCount(360))
        assertEquals(2, settingsColumnCount(766))
    }

    @Test
    fun `单栏计划left为全表且right为空`() {
        val plan = layoutPlanOf(360)
        assertEquals(1, plan.columns)
        assertEquals(expectedOrder, plan.left)
        assertTrue("单栏时右栏必须为空", plan.right.isEmpty())
    }

    @Test
    fun `两栏计划并集等于全部区块且无重复`() {
        val plan = layoutPlanOf(766)
        assertEquals(2, plan.columns)
        val union = plan.left + plan.right
        // 无重复：并集条数必须正好是全部区块数（重一项会变 16）
        assertEquals(15, union.size)
        // 并集真断言：不只大小相同，元素集合也必须等于全表（漏一项会变 14 且集合不等）
        assertEquals(expectedOrder.toSet(), union.toSet())
    }

    @Test
    fun `两栏各自保持画布03的视觉顺序`() {
        val plan = layoutPlanOf(766)
        // 画布 03：左 8 组（开机初始值→…→问题反馈）；右 6 组 + 滑杆吸附（画布未列）排最末
        assertEquals(
            listOf(
                SettingsBlock.DEFAULT,
                SettingsBlock.ORIENTATION,
                SettingsBlock.MOTION,
                SettingsBlock.BRIGHTNESS,
                SettingsBlock.TEXT,
                SettingsBlock.PERM,
                SettingsBlock.STORAGE,
                SettingsBlock.FEEDBACK,
            ),
            plan.left,
        )
        assertEquals(
            listOf(
                SettingsBlock.HUD,
                SettingsBlock.REFLINE,
                SettingsBlock.LEVEL,
                SettingsBlock.COMPARE,
                SettingsBlock.DIAG,
                SettingsBlock.ABOUT,
                SettingsBlock.SLIDER,
            ),
            plan.right,
        )
    }

    @Test
    fun `两栏分栏内容点名`() {
        val plan = layoutPlanOf(766)
        assertEquals(
            listOf(
                SettingsBlock.DEFAULT,
                SettingsBlock.ORIENTATION,
                SettingsBlock.MOTION,
                SettingsBlock.BRIGHTNESS,
                SettingsBlock.TEXT,
                SettingsBlock.PERM,
                SettingsBlock.STORAGE,
                SettingsBlock.FEEDBACK,
            ),
            plan.left,
        )
        assertEquals(
            listOf(
                SettingsBlock.HUD,
                SettingsBlock.REFLINE,
                SettingsBlock.LEVEL,
                SettingsBlock.COMPARE,
                SettingsBlock.DIAG,
                SettingsBlock.ABOUT,
                SettingsBlock.SLIDER,
            ),
            plan.right,
        )
    }
}
