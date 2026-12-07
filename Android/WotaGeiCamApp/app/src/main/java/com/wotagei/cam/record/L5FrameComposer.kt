package com.wotagei.cam.record

/**
 * L5 合成弧帧的像素合成核心（plan36 §L5-C，2026-12-07）。
 *
 * 口径（与 L3 同一套“不造色”纪律）：
 * - **背景整帧来自最近真实帧的拷贝**，不重算、不提亮、不参与 max；
 * - 只有前后两枚真实帧里 **亮度 ≥ threshold** 的像素才允许进入合成帧；
 * - 同一像素两边都过阈时取**亮度更高的一整颗颜色**（Y/U/V 同源），不做逐通道 max；
 * - YUV420 的 U/V 按 2×2 块取该块内“被选中且最亮”的那颗颜色，不混色；
 * - 不增删帧、不决定 PTS；帧位与合成标记由 [OutputConformPlan] 管。
 *
 * 这是纯 JVM 代码，供离线/相册导出路线调用；录制实时路径不碰它。
 */
data class Yuv420Frame(
    val width: Int,
    val height: Int,
    val y: ByteArray,
    val u: ByteArray,
    val v: ByteArray
) {
    init {
        require(width > 0 && height > 0) { "YUV 尺寸必须为正：${width}x$height" }
        require(y.size == width * height) { "Y 平面大小不符：${y.size} != ${width * height}" }
        val cw = (width + 1) / 2
        val ch = (height + 1) / 2
        require(u.size == cw * ch) { "U 平面大小不符：${u.size} != ${cw * ch}" }
        require(v.size == cw * ch) { "V 平面大小不符：${v.size} != ${cw * ch}" }
    }

    fun copy(): Yuv420Frame = Yuv420Frame(width, height, y.copyOf(), u.copyOf(), v.copyOf())

    fun sameSize(other: Yuv420Frame): Boolean =
        width == other.width && height == other.height
}

object L5FrameComposer {

    /** 高光门：低于它的像素只可能是背景，不允许被邻居搬进合成帧 */
    const val DEFAULT_HIGHLIGHT_THRESHOLD = 200

    /**
     * 合成一枚“背景 + 前后高光弧”的帧。
     *
     * @param background 背景来源（通常取时间上最近的真实帧）
     * @param before 前一枚真实帧；null = 没有前帧
     * @param after 后一枚真实帧；null = 没有后帧
     * @param threshold 高光门（0..255），默认 [DEFAULT_HIGHLIGHT_THRESHOLD]
     */
    fun compose(
        background: Yuv420Frame,
        before: Yuv420Frame?,
        after: Yuv420Frame?,
        threshold: Int = DEFAULT_HIGHLIGHT_THRESHOLD
    ): Yuv420Frame {
        require(threshold in 0..255) { "高光门必须 0..255：$threshold" }
        if (before != null) require(background.sameSize(before)) { "before 与背景尺寸不符" }
        if (after != null) require(background.sameSize(after)) { "after 与背景尺寸不符" }
        val out = background.copy()
        if (before == null && after == null) return out

        val w = background.width
        val h = background.height
        val cw = (w + 1) / 2
        for (by in 0 until h step 2) {
            for (bx in 0 until w step 2) {
                var hasBlock = false
                var bestLuma = -1
                var blockU = 0
                var blockV = 0
                for (dy in 0..1) {
                    val py = by + dy
                    if (py >= h) continue
                    for (dx in 0..1) {
                        val px = bx + dx
                        if (px >= w) continue
                        val idx = py * w + px
                        val yb = before?.y?.get(idx)?.toInt()?.and(0xFF) ?: -1
                        val ya = after?.y?.get(idx)?.toInt()?.and(0xFF) ?: -1
                        // 只允许“真的过阈”的邻居进入；背景自身再亮也不参与
                        val chosen = when {
                            yb >= threshold && ya >= threshold ->
                                if (yb >= ya) before else after
                            yb >= threshold -> before
                            ya >= threshold -> after
                            else -> null
                        } ?: continue
                        val chosenY = chosen.y[idx].toInt() and 0xFF
                        if (chosenY < threshold) continue
                        out.y[idx] = chosen.y[idx]
                        if (chosenY > bestLuma) {
                            bestLuma = chosenY
                            blockU = chosen.u[(py / 2) * cw + (px / 2)].toInt() and 0xFF
                            blockV = chosen.v[(py / 2) * cw + (px / 2)].toInt() and 0xFF
                            hasBlock = true
                        }
                    }
                }
                if (hasBlock) {
                    val ci = (by / 2) * cw + (bx / 2)
                    out.u[ci] = blockU.toByte()
                    out.v[ci] = blockV.toByte()
                }
            }
        }
        return out
    }
}

/**
 * 把 [OutputConformPlan] 的位次表落到真实像素序列上。
 *
 * 这是 L5 的纯 CPU 编排层：真实帧直接取对应源帧；合成帧取 `sourceIndex` 为背景，
 * 用该源帧（前）和下一枚真实源帧（后）走 [L5FrameComposer]。不碰编码器/PTS/音频。
 */
object L5FrameSequenceComposer {

    /**
     * @param sources 源真实帧，数量必须等于 `plan.sourceFrames`；调用方保证不被并发改
     * @return 与 `plan.frames` 一一对应的输出帧；合成帧是新对象，真实帧复用源对象
     */
    fun render(
        plan: OutputConformPlan,
        sources: List<Yuv420Frame>,
        threshold: Int = L5FrameComposer.DEFAULT_HIGHLIGHT_THRESHOLD
    ): List<Yuv420Frame> {
        require(plan.applicable) { "conform 计划不可用：${plan.reason}" }
        require(sources.size == plan.sourceFrames) {
            "源帧数 ${sources.size} 与计划 ${plan.sourceFrames} 不符"
        }
        val emits = L5EmitPlanner.of(plan)
        val out = ArrayList<Yuv420Frame>(emits.size)
        for (e in emits) {
            if (!e.synthetic) {
                out += sources[e.backgroundSource]
            } else {
                val bg = sources[e.backgroundSource]
                val before = e.beforeSource?.let { sources[it] }
                val after = e.afterSource?.let { sources[it] }
                out += L5FrameComposer.compose(bg, before, after, threshold)
            }
        }
        return out
    }
}
