package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L5 离线导出的接线守卫：目标帧率/合成流程/文件名/CPU-only/播放器入口必须同时存在。
 * 这里不证明真机编码成功（那要真机任务），只防“模型在、链路没接”。
 */
class L5RunnerWiringTest {

    private fun main(rel: String): String = KotlinSourceScan.mainSourceText(rel)

    @Test
    fun `修复执行器接上L5目标与合成状态机`() {
        val runner = main("record/ArcRepairRunner.kt")
        listOf(
            "l5Target: L5ExportTarget?",
            "l5Flow = L5ConformFlow(p)",
            "L5ExportSpec.of(src.lastPathSegment",
            "execL5(l5.onSource(",
            "execL5(l5.onEos())",
            "l5SyntheticEmitted++",
            "实际输出：真实",
            "useGpu = useGpu && l5Target == null"
        ).forEach { assertTrue("L5 runner 缺：$it", runner.contains(it)) }
        assertTrue("L5 目标必须走精确有理数规划", runner.contains("OutputConformPlan.of("))
        assertTrue("成功结果必须带实际合成帧数", runner.contains("syntheticFrames = l5SyntheticEmitted"))
        val player = main("player/PlayerScreen.kt")
        assertTrue("结果横幅必须显示合成帧数", player.contains("player_arc_synthetic_suffix"))
    }

    @Test
    fun `任务账本与播放器把L5目标传到底`() {
        val tasks = main("record/ArcRepairTasks.kt")
        assertTrue("请求必须带 L5 目标", tasks.contains("val l5Target: L5ExportTarget? = null"))
        val host = main("player/ArcRepairHost.kt")
        assertTrue("宿主必须转发 L5", host.contains("l5Target = l5Target"))
        val player = main("player/PlayerScreen.kt")
        assertTrue("播放器必须有 L5 入口", player.contains("onPickL5 ="))
        assertTrue("播放器必须列出 24/23.976", player.contains("L5ExportTarget.ALL"))
        assertTrue("播放器必须把目标传给宿主", player.contains("l5Target = target"))
        assertTrue("L5 导出必须含标记文案", player.contains("player_l5_export"))
    }
}
