package com.wotagei.cam

import com.wotagei.cam.record.ArcOp
import com.wotagei.cam.record.ArcRateProbe
import com.wotagei.cam.record.ArcRepairFlow
import com.wotagei.cam.record.ArcRepairPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 光弧修复 **v2 抽帧+补弧计划**的 JVM 全覆盖（用户 2026-10-03 定版口径，v1 插帧已废弃）。
 *
 * 本文件只钉纯逻辑层：保留集/帧数、流式状态机的指令序列。合并算子与不造色断言在
 * `ArcRepairMergeParityTest`；解码/编码/EGL 只能在真机验
 * （MediaCodec、EGL14 在 JVM 里都不存在），那一半的证据来自 `ArcRepairRunner`/`ArcRepairGl`
 * 的日志与成片。
 *
 * 判据里既测"公式"也测"计划→行为"的桥（AGENTS 铁律）：[ArcRepairFlow] 是行为——引擎按它的
 * 指令序列执行；它与 [ArcRepairPlan.isKept]/`dstFrameCount` 必须自洽，否则发出帧数对不上进度
 * 分母、PTS 会错位。结尾整段枚举用例把 30→24 的每一帧逐个对账，专门防"删掉某个分支仍全绿"。
 */
class ArcRepairPlanTest {

    // region 帧数（保留集大小）

    @Test
    fun `空与负数源帧数输出为零`() {
        assertEquals(0, ArcRepairPlan.dstFrameCount(0, 30, 24))
        assertEquals(0, ArcRepairPlan.dstFrameCount(-7, 30, 24))
        assertEquals(0, ArcRepairPlan.of(-7, 30, 24).dstFrames)
    }

    @Test
    fun `30到24每5抽1_45帧保留36_尾部补1共37`() {
        assertEquals(36, ArcRepairPlan.dstFrameCount(45, 30, 24))
        assertEquals(1, ArcRepairPlan.tailFrameCount(45, 30, 24))
        assertEquals(37, ArcRepairPlan.of(45, 30, 24).dstFrames)
        assertEquals(37, ArcRepairPlan.of(45, 30, 24).totalFrames)
    }

    @Test
    fun `30到25每6抽1`() {
        // ⌈45·25/30⌉ = ⌈37.5⌉ = 38：每 6 帧抽 1（丢 5,11,…），尾巴多保一枚
        assertEquals(38, ArcRepairPlan.dstFrameCount(45, 30, 25))
    }

    @Test
    fun `源不快于目标时恒等直通_没有帧可抽`() {
        assertEquals(20, ArcRepairPlan.dstFrameCount(20, 24, 24))
        assertEquals(20, ArcRepairPlan.dstFrameCount(20, 24, 25))
        assertEquals(20, ArcRepairPlan.dstFrameCount(20, 0, 24))
        for (s in 0 until 20) assertTrue(ArcRepairPlan.isKept(s, 24, 24))
    }

    @Test
    fun `输出时长与源恒等_30到24误差不足一帧`() {
        // 保留帧数/D ≈ 源帧数/S：|N·D − K·S| < S（45 帧：36·30=1080 = 45·24=1080 严格恒等）
        assertEquals(45 * 24, 36 * 30)
        for (n in 1..300) {
            val k = ArcRepairPlan.dstFrameCount(n, 30, 24)
            assertTrue("N=$n 时长账越界", kotlin.math.abs(n * 24 - k * 30) < 30)
        }
    }

    // endregion

    // region 保留集（isKept 与帧数互为正逆映射）

    @Test
    fun `30到24的抽帧点每5帧一个_不扎堆`() {
        val drops = (0 until 45).filter { !ArcRepairPlan.isKept(it, 30, 24) }
        assertEquals(listOf(4, 9, 14, 19, 24, 29, 34, 39, 44), drops)
    }

    @Test
    fun `30到25的抽帧点每6帧一个`() {
        val drops = (0 until 45).filter { !ArcRepairPlan.isKept(it, 30, 25) }
        assertEquals(listOf(5, 11, 17, 23, 29, 35, 41), drops)
    }

    @Test
    fun `60到24允许连续抽帧_留集仍与帧数自洽`() {
        val kept = (0 until 60).filter { ArcRepairPlan.isKept(it, 60, 24) }
        assertEquals(ArcRepairPlan.dstFrameCount(60, 60, 24), kept.size)
        // ⌊j·2.5⌋ 序列里有跳 2 的位次 ⇒ 必然出现连续抽帧（3,4 / 8,9 / …）
        val hasConsecutive = kept.zipWithNext().any { (a, b) -> b - a > 2 }
        assertTrue(hasConsecutive)
    }

    @Test
    fun `保留集等于输出下标的floor映射_正逆自洽`() {
        for (n in listOf(1, 2, 5, 45, 90, 301)) {
            val plan = ArcRepairPlan.of(n, 30, 24)
            val keptByMap = (0 until plan.keptFrames).map { j ->
                val s = (j.toLong() * 30 / 24).toInt()
                assertTrue("j=$j 映出的源下标越界（N=$n）", s < n)
                s
            }
            val keptByTest = (0 until n).filter { ArcRepairPlan.isKept(it, 30, 24) }
            assertEquals("N=$n 的两个保留集口径必须一致", keptByMap, keptByTest)
        }
    }

    @Test
    fun `负下标防御为不保留`() {
        assertFalse(ArcRepairPlan.isKept(-1, 30, 24))
    }

    // endregion

    // region 进度

    @Test
    fun `进度在边界与超界处被钳制`() {
        assertEquals(0f, ArcRepairPlan.progressOf(0, 36), 0f)
        assertEquals(0.5f, ArcRepairPlan.progressOf(18, 36), 1e-6f)
        assertEquals(1f, ArcRepairPlan.progressOf(36, 36), 0f)
        assertEquals(1f, ArcRepairPlan.progressOf(40, 36), 0f)
        assertEquals(0f, ArcRepairPlan.progressOf(-3, 10), 0f)
    }

    @Test
    fun `总帧数为0时进度归零而不是除零`() {
        assertEquals(0f, ArcRepairPlan.progressOf(0, 0), 0f)
        assertEquals(0f, ArcRepairPlan.progressOf(5, 0), 0f)
        assertEquals(0f, ArcRepairPlan.progressOf(5, -1), 0f)
    }

    // endregion

    // 合并算子本身（整像素选择 / 2×2 块整体性 / 不造色 / shader 源扫描）在
    // `ArcRepairMergeParityTest` 里对账；本文件只钉流式桥的指令顺序与结果。

    // region 流式状态机（计划→行为的桥）

    /** 按 30→24/N=45 完整喂一遍流，返回 (emitted pts 列表, 全部指令) */
    private fun feed30to24(): Pair<List<Long>, List<ArcOp>> {
        val flow = ArcRepairFlow(ArcRepairPlan.of(45, 30, 24))
        val ops = mutableListOf<ArcOp>()
        for (s in 0 until 45) ops += flow.onSourceFrame(s)
        ops += flow.onSourceEos()
        val pts = ops.mapNotNull {
            when (it) {
                is ArcOp.EmitPending -> it.ptsUs
                is ArcOp.EmitAcc -> it.ptsUs
                else -> null
            }
        }
        return pts to ops
    }

    @Test
    fun `桥_发出帧数等于计划总帧数_含尾部补帧`() {
        val (pts, _) = feed30to24()
        assertEquals(ArcRepairPlan.of(45, 30, 24).dstFrames, pts.size)
        assertEquals(37, pts.size)
    }

    @Test
    fun `桥_PTS为均匀目标帧率步长_严格递增`() {
        val (pts, _) = feed30to24()
        pts.forEachIndexed { j, p -> assertEquals(j.toLong() * 1_000_000L / 24, p) }
        assertTrue(pts.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `桥_滞留帧恰好发出一次_尾部补帧单独一枚`() {
        val (_, ops) = feed30to24()
        val holds = ops.filterIsInstance<ArcOp.HoldCurAsPending>().size
        val merges = ops.filterIsInstance<ArcOp.MergeCurAsPending>().size
        val emits = ops.filterIsInstance<ArcOp.EmitPending>().size
        val tails = ops.filterIsInstance<ArcOp.EmitAcc>().size
        // 首枚保留帧 Hold 一次；其后每枚保留帧经 Merge 升格；EOS 发 pending 一次 + 尾部补帧一次
        assertEquals(1, holds)
        assertEquals(35, merges)
        assertEquals(36, emits)
        assertEquals(1, tails)
        assertEquals(36, holds + merges)
        // EOS 后状态机清零：再问一次只会得到空指令
        val flow = ArcRepairFlow(ArcRepairPlan.of(45, 30, 24))
        for (s in 0 until 45) flow.onSourceFrame(s)
        flow.onSourceEos()
        assertTrue(flow.onSourceEos().isEmpty())
    }

    @Test
    fun `桥_被抽帧只并后帧_前帧不再吃弧`() {
        val (_, ops) = feed30to24()
        // 30→24 抽 9 枚：前 8 枚各夹在两保留帧之间 ⇒ 各 1 次 Accumulate(fresh)、
        // 1 次 useAcc 的 Merge（只并后帧）；最后一枚（源 44）后面没有保留帧，
        // 由 EOS 的 EmitAcc 单独发一枚尾部补帧。v3 不再有 Fold。
        val accs = ops.filterIsInstance<ArcOp.AccumulateCur>()
        assertEquals(9, accs.size)
        assertTrue(accs.all { it.fresh })
        assertEquals(1, ops.count { it is ArcOp.EmitAcc })
        assertEquals(8, ops.count { it is ArcOp.MergeCurAsPending && it.useAcc })
        assertEquals(1, ops.count { it is ArcOp.EmitAcc })
    }

    @Test
    fun `桥_连续抽帧时第二枚不fresh_不清残留也不漏累积`() {
        val flow = ArcRepairFlow(ArcRepairPlan.of(60, 60, 24))
        val accs = mutableListOf<ArcOp.AccumulateCur>()
        for (s in 0 until 60) accs += flow.onSourceFrame(s).filterIsInstance<ArcOp.AccumulateCur>()
        // 60→24 的连续抽帧对（源 3,4 等）：第一枚 fresh 清残留、第二枚接着累积
        assertTrue(accs.first().fresh)
        val consecutive = accs.zipWithNext().filter { (a, b) -> a.fresh && !b.fresh }
        assertTrue("60→24 必有连续抽帧的 fresh→非fresh 序列", consecutive.isNotEmpty())
    }

    @Test
    fun `桥_EOS尾巴上的被抽帧成为追加补帧`() {
        // 30→24/N=45：最后一枚源（44）恰是抽帧位次 ⇒ EOS = [Emit 最后一枚保留帧, EmitAcc 尾部补帧]
        val flow = ArcRepairFlow(ArcRepairPlan.of(45, 30, 24))
        for (s in 0 until 45) flow.onSourceFrame(s)
        val tail = flow.onSourceEos()
        assertEquals(
            listOf<ArcOp>(
                ArcOp.EmitPending(35 * 1_000_000L / 24),
                ArcOp.EmitAcc(36 * 1_000_000L / 24)
            ),
            tail
        )
    }

    @Test
    fun `桥_首保留帧之前的被抽帧直接弃_空流不炸`() {
        val flow = ArcRepairFlow(ArcRepairPlan.of(45, 30, 24))
        // -1 是防御位（计划里负下标不保留），此时还没有滞留帧 ⇒ 空指令
        assertTrue(flow.onSourceFrame(-1).isEmpty())
        // 空流 EOS：没有滞留帧就没有输出
        assertTrue(ArcRepairFlow(ArcRepairPlan.of(0, 30, 24)).onSourceEos().isEmpty())
    }

    /** 整段枚举：对 30→24/N=45 的每一帧逐个对账（防"删掉某个分支仍全绿"） */
    @Test
    fun `整段枚举_45帧逐帧对账`() {
        val flow = ArcRepairFlow(ArcRepairPlan.of(45, 30, 24))
        var emitted = 0
        var pending = false
        var hasAcc = false
        for (s in 0 until 45) {
            for (op in flow.onSourceFrame(s)) {
                when (op) {
                    is ArcOp.AccumulateCur -> {
                        assertTrue("Accumulate 必在滞留之后", pending)
                        assertEquals("fresh 口径：acc 空时才 fresh", !hasAcc, op.fresh)
                        hasAcc = true
                    }
                    is ArcOp.HoldCurAsPending -> {
                        assertFalse("Hold 只发生在首滞留", pending)
                        pending = true
                    }
                    is ArcOp.MergeCurAsPending -> {
                        assertTrue("Merge 只发生在已有滞留", pending)
                        assertEquals(hasAcc, op.useAcc)
                        hasAcc = false
                    }
                    is ArcOp.EmitPending -> {
                        assertTrue(pending)
                        assertEquals("PTS 与发出序号绑定", emitted.toLong() * 1_000_000L / 24, op.ptsUs)
                        emitted++
                    }
                    is ArcOp.EmitAcc -> {
                        assertTrue("尾部补帧必须有 acc", hasAcc)
                        assertEquals("尾部补帧 PTS 紧接上一输出位", emitted.toLong() * 1_000_000L / 24, op.ptsUs)
                        hasAcc = false
                        emitted++
                    }
                }
            }
        }
        val tail = flow.onSourceEos()
        assertTrue(tail.any { it is ArcOp.EmitPending })
        emitted += tail.count { it is ArcOp.EmitPending || it is ArcOp.EmitAcc }
        assertEquals(ArcRepairPlan.of(45, 30, 24).dstFrames, emitted)
    }

    // endregion

    // region 有理数源帧率（M6-01：非整数源与整数源同链不分叉）

    /** v2 旧 Int 口径的**独立参照**（逐字抄写历史公式；对拍同源委托是恒等式假证明，AGENTS 点名的坑） */
    private fun legacyDstFrameCount(n: Int, S: Int, D: Int): Int = when {
        n <= 0 -> 0
        S <= 0 || D <= 0 || S <= D -> n
        else -> ((n.toLong() * D + S - 1L) / S).toInt()
    }

    /** v2 旧 Int 口径的独立参照（isKept） */
    private fun legacyIsKept(s: Int, S: Int, D: Int): Boolean {
        if (s < 0) return false
        if (S <= 0 || D <= 0 || S <= D) return true
        val bigS = S.toLong()
        val bigD = D.toLong()
        val j = (s.toLong() * bigD + bigS - 1L) / bigS
        return j * bigS / bigD == s.toLong()
    }

    @Test
    fun `整数源逐点等于旧口径_独立oracle扫描`() {
        // S 覆盖全部整数档 + 480（钳制上限），s 扫到 20 万（远超最长修复素材）：
        // 8×2×200001×2 个断言逐点相等 ⇒ den=1 时新旧公式完全同值（整数源零变化）
        for (S in listOf(24, 25, 30, 50, 60, 120, 240, 480)) {
            for (D in listOf(24, 25)) {
                for (s in 0..200_000) {
                    assertEquals(
                        "S=$S D=$D n=$s",
                        legacyDstFrameCount(s, S, D),
                        ArcRepairPlan.dstFrameCount(s, S.toLong(), 1L, D)
                    )
                    assertEquals(
                        "S=$S D=$D s=$s",
                        legacyIsKept(s, S, D),
                        ArcRepairPlan.isKept(s, S.toLong(), 1L, D)
                    )
                }
            }
        }
    }

    @Test
    fun `NTSC源30000比1001转24_帧数721_前9保留位次漂移被钉住`() {
        // 29.97 的真值位次：抽帧点从整数口径的 {4,9,14,…} 推到 {5,10,15,…}——位次集合才是
        // 分叉的本体，只断帧数测不出（整数 30fps 的旧口径前 9 保留是 {0,1,2,3,5,6,7,8,10}）
        val plan = ArcRepairPlan.of(900, 30_000L, 1_001L, 24)
        assertEquals(721, plan.dstFrames)
        val kept = (0 until 900).filter { ArcRepairPlan.isKept(it, 30_000L, 1_001L, 24) }
        assertEquals(721, kept.size)
        assertEquals(listOf(0, 1, 2, 3, 4, 6, 7, 8, 9), kept.take(9))
        // 对照：整数 30fps 口径在这两处与真值分叉
        assertEquals(listOf(0, 1, 2, 3, 5, 6, 7, 8, 10), (0 until 900).filter {
            ArcRepairPlan.isKept(it, 30, 24)
        }.take(9))
    }

    @Test
    fun `25点4fps案_真值口径可修_整数口径误判NO_NEED`() {
        val rate = ArcRateProbe.MeasuredSrcFps(254, 10)   // 25.4fps
        // D=24：两口径都判"需修"，但帧数按真值 720（=30s×24；整数 25fps 口径会出 732）
        assertEquals(720, ArcRepairPlan.dstFrameCount(762, 254L, 10L, 24))
        assertEquals(732, ArcRepairPlan.dstFrameCount(762, 25, 24))
        assertFalse(rate.atMostInt(24))
        // D=25：整数口径 round(25.4)=25 ≤ 25 → 恒等直通（假阴性 NO_NEED）；
        // 真值 25.4 > 25 → atMostInt(25)=false，可修
        assertEquals(762, ArcRepairPlan.dstFrameCount(762, 25, 25))
        assertFalse("25.4 ≤ 25 不成立（不再误判 NO_NEED）", rate.atMostInt(25))
        assertEquals(750, ArcRepairPlan.dstFrameCount(762, 254L, 10L, 25))
    }

    @Test
    fun `桥_NTSC源整流_发出721帧末PTS对齐目标步长`() {
        val plan = ArcRepairPlan.of(900, 30_000L, 1_001L, 24)
        val flow = ArcRepairFlow(plan)
        var emitted = 0
        var lastPts = -1L
        for (s in 0 until 900) {
            for (op in flow.onSourceFrame(s)) {
                when (op) {
                    is ArcOp.EmitPending -> {
                        emitted++
                        lastPts = op.ptsUs
                    }
                    is ArcOp.EmitAcc -> {
                        emitted++
                        lastPts = op.ptsUs
                    }
                    else -> Unit
                }
            }
        }
        for (op in flow.onSourceEos()) {
            when (op) {
                is ArcOp.EmitPending -> {
                    emitted++
                    lastPts = op.ptsUs
                }
                is ArcOp.EmitAcc -> {
                    emitted++
                    lastPts = op.ptsUs
                }
                else -> Unit
            }
        }
        assertEquals(plan.dstFrames, emitted)
        assertEquals("末帧 PTS = 最后一个输出位 × 1e6/24", (plan.dstFrames - 1).toLong() * 1_000_000L / 24, lastPts)
    }

    // endregion
}
