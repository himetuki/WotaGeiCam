package com.wotagei.cam.record

/**
 * L5 流式合成状态机（plan36 §L5-C）。
 *
 * 解码是顺序的：合成位需要“前一真实帧 + 后一真实帧”，所以不能在后一帧还没解出来时发。
 * 本类只做顺序/持有/合成，不碰编码器、PTS 写盘、音频。
 *
 * 契约：
 * - 源帧必须从 0 开始逐帧送入（[onSource] 的 index 严格递增）；
 * - 真实输出位在对应源帧到达时立即产出；
 * - 合成输出位先挂起，等下一枚真实源帧到达时用“前一帧 + 当前帧”合成后产出；
 * - 到尾仍挂起的合成位（理论上只有异常计划）用前一帧兜底，不丢帧。
 */
class L5ConformFlow(
    private val plan: OutputConformPlan,
    private val threshold: Int = L5FrameComposer.DEFAULT_HIGHLIGHT_THRESHOLD
) {
    init {
        require(plan.applicable) { "L5 计划不可用：${plan.reason}" }
        require(threshold in 0..255) { "高光门必须 0..255：$threshold" }
    }

    private val bySource: Map<Int, List<ConformFrame>> =
        plan.frames.groupBy { it.sourceIndex }

    private var nextSource = 0
    private var prev: Yuv420Frame? = null
    private val pending = ArrayList<ConformFrame>()

    val emittedCount: Int get() = emitted
    private var emitted = 0

    /**
     * 送入第 [index] 枚真实源帧，返回此刻可以写编码器的输出帧（按目标位次顺序）。
     */
    fun onSource(index: Int, frame: Yuv420Frame): List<L5ReadyFrame> {
        require(index == nextSource) { "源帧必须顺序送入：期望 $nextSource，收到 $index" }
        val out = ArrayList<L5ReadyFrame>(2)
        // 先结清上一源帧挂起的合成位：背景/前帧都是 prev，后帧是当前
        if (pending.isNotEmpty()) {
            val before = prev ?: error("合成位缺少前一真实帧")
            for (target in pending) {
                out += L5ReadyFrame(
                    target.ptsUs,
                    L5FrameComposer.compose(before, before, frame, threshold),
                    synthetic = true
                )
            }
            pending.clear()
        }
        val targets = bySource[index].orEmpty()
        for (target in targets) {
            if (!target.synthetic) {
                out += L5ReadyFrame(target.ptsUs, frame, synthetic = false)
            } else {
                // 等下一枚真实帧；当前帧只作为“前帧”持有
                pending += target
            }
        }
        prev = if (pending.isNotEmpty()) frame.copy() else null
        nextSource++
        emitted += out.size
        return out
    }

    /**
     * 解码结束：结清仍挂起的合成位。没有后帧时只做前一帧的背景拷贝（不凭空造弧）。
     */
    fun onEos(): List<L5ReadyFrame> {
        if (pending.isEmpty()) return emptyList()
        val before = prev ?: return emptyList()
        val out = ArrayList<L5ReadyFrame>(pending.size)
        for (target in pending) {
            out += L5ReadyFrame(
                target.ptsUs,
                L5FrameComposer.compose(before, before, null, threshold),
                synthetic = true
            )
        }
        pending.clear()
        emitted += out.size
        return out
    }

    fun assertConsumed() {
        require(nextSource == plan.sourceFrames) {
            "L5 源帧数不符：计划 ${plan.sourceFrames}，实际送入 $nextSource"
        }
        require(pending.isEmpty()) { "L5 尾部仍有 ${pending.size} 枚挂起合成位" }
    }
}

data class L5ReadyFrame(
    val ptsUs: Long,
    val frame: Yuv420Frame,
    val synthetic: Boolean
)
