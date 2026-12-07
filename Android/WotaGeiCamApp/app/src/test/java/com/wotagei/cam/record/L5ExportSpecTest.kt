package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class L5ExportSpecTest {

    @Test
    fun `默认二十四与可选二十三九七六`() {
        val a = L5ExportSpec.at24("/sdcard/Movies/WotaGeiCam/Camera/VID_1.mp4")
        assertEquals(24, a.target.num)
        assertEquals(1, a.target.den)
        assertTrue(a.outputName.contains(L5ExportSpec.MARKER))
        assertTrue(a.outputName.contains("24.000"))
        assertEquals("含合成弧帧_24.000_VID_1.mp4", a.outputName)

        val b = L5ExportSpec.at23976("VID_1.mp4")
        assertEquals(24_000, b.target.num)
        assertEquals(1_001, b.target.den)
        assertTrue(b.outputName.contains("23.976"))
        assertTrue(b.outputName.endsWith(".mp4"))
    }

    @Test
    fun `文件名不重复叠加标记`() {
        val s = L5ExportSpec.at24("含合成弧帧_旧.mp4")
        assertEquals("含合成弧帧_旧.mp4", s.outputName)
        assertFalse(s.outputName.contains("含合成弧帧_24.000_含合成弧帧"))
    }

    @Test
    fun `发射表把合成位指向前后真实帧`() {
        val plan = OutputConformPlan.at24(238, 2377, 100)
        assertEquals(2, plan.syntheticFrames)
        val emits = L5EmitPlanner.of(plan)
        assertEquals(plan.targetFrames, emits.size)
        assertEquals(plan.frames.map { it.ptsUs }, emits.map { it.ptsUs })
        emits.forEachIndexed { i, e ->
            val f = plan.frames[i]
            assertEquals(f.index, e.outputIndex)
            assertEquals(f.synthetic, e.synthetic)
            assertEquals(f.sourceIndex, e.backgroundSource)
            if (!e.synthetic) {
                assertNull(e.beforeSource)
                assertNull(e.afterSource)
            } else {
                assertEquals(e.backgroundSource, e.beforeSource)
                assertTrue("合成位必须有后真实帧", e.afterSource != null)
                assertTrue(e.afterSource!! > e.backgroundSource)
            }
        }
    }

    @Test
    fun `不可用计划不产生发射表`() {
        assertTrue(L5EmitPlanner.of(OutputConformPlan.at24(300, 30, 1)).isEmpty())
        assertTrue(L5EmitPlanner.of(OutputConformPlan.none("x")).isEmpty())
    }
}
