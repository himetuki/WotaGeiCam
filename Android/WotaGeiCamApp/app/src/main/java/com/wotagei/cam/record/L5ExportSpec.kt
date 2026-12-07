package com.wotagei.cam.record

/**
 * L5 导出目标：24.000 或 23.976（24000/1001）。
 *
 * 两者都保持真实速度；24.000 是默认档，23.976 是可选档。目标帧率只影响输出位次/PTS，
 * 不改源素材、不改音频。
 */
data class L5ExportTarget(
    val num: Int,
    val den: Int,
    val label: String
) {
    init {
        require(num > 0 && den > 0) { "目标帧率必须为正有理数：$num/$den" }
    }

    companion object {
        val AT_24 = L5ExportTarget(24, 1, "24.000")
        val AT_23_976 = L5ExportTarget(24_000, 1_001, "23.976")
        val ALL = listOf(AT_24, AT_23_976)
    }
}

/**
 * L5 导出规格：目标帧率 + 输出文件名。
 *
 * 用户口径（2026-12-07）：文件名必须能一眼看出“含合成弧帧”；24.000 默认、23.976 可选。
 */
data class L5ExportSpec(
    val target: L5ExportTarget,
    val outputName: String
) {
    companion object {
        const val MARKER = "含合成弧帧"

        /**
         * @param sourceName 源文件名（可带路径/扩展名；只取最后一段的文件名主干）
         * @param target 目标帧率
         */
        fun of(sourceName: String, target: L5ExportTarget): L5ExportSpec {
            val leaf = sourceName.substringAfterLast('/').substringAfterLast('\\')
            val stem = leaf.substringBeforeLast('.').ifBlank { "L5" }
            // 防重复前缀：源名已经带过标记就不再叠一层
            val body = if (stem.contains(MARKER)) stem else "${MARKER}_${target.label}_$stem"
            return L5ExportSpec(target, "$body.mp4")
        }

        /** 24.000 默认 */
        fun at24(sourceName: String): L5ExportSpec = of(sourceName, L5ExportTarget.AT_24)

        /** 23.976 可选 */
        fun at23976(sourceName: String): L5ExportSpec = of(sourceName, L5ExportTarget.AT_23_976)
    }
}

/**
 * L5 的逐输出位发射表：把 [OutputConformPlan] 的位次翻译成流式合成器能直接消费的
 * “背景源 / 前真实帧 / 后真实帧”三元组。
 *
 * 真实位：background = 源帧，before/after = null；
 * 合成位：background = 前真实帧，before = 前真实帧，after = 下一枚真实帧（没有则 null）。
 */
data class L5EmitFrame(
    val outputIndex: Int,
    val ptsUs: Long,
    val backgroundSource: Int,
    val beforeSource: Int?,
    val afterSource: Int?,
    val synthetic: Boolean
)

object L5EmitPlanner {

    fun of(plan: OutputConformPlan): List<L5EmitFrame> {
        if (!plan.applicable) return emptyList()
        val n = plan.frames.size
        val nextReal = IntArray(n) { -1 }
        var next = -1
        for (i in n - 1 downTo 0) {
            nextReal[i] = next
            val f = plan.frames[i]
            if (!f.synthetic) next = f.sourceIndex
        }
        return plan.frames.mapIndexed { i, f ->
            if (f.synthetic) {
                L5EmitFrame(
                    outputIndex = f.index,
                    ptsUs = f.ptsUs,
                    backgroundSource = f.sourceIndex,
                    beforeSource = f.sourceIndex,
                    afterSource = nextReal[i].takeIf { it >= 0 },
                    synthetic = true
                )
            } else {
                L5EmitFrame(
                    outputIndex = f.index,
                    ptsUs = f.ptsUs,
                    backgroundSource = f.sourceIndex,
                    beforeSource = null,
                    afterSource = null,
                    synthetic = false
                )
            }
        }
    }
}
