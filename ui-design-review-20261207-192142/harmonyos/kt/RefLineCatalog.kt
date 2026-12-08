package com.wotagei.cam.core.ref

/**
 * 参考线完整选项集（与既有 RefLineType 对齐）。
 *
 * 11 档位掩码中**排除 HORIZON_LINE（动态水平线）**：
 * 该能力由「水平俯仰指示仪」承载，不再作为参考线选项。
 * 站位线不属于参考线，由顶栏独立控件承载。
 */
enum class RefLineUi(val bit: Int, val label: String) {
    GRID_3X3(1, "三分法网格"),
    DIAGONAL(2, "对角线"),
    CROSSHAIR(4, "十字准线"),
    BROADCAST_SAFE(8, "广播安全框"),
    SAFE_AREA(16, "安全区域"),
    GRID(32, "网格"),
    CENTER_MARK(64, "中心标记"),
    RED_TOP(256, "上红线"),
    RED_MID(512, "中红线"),
    RED_BOTTOM(1024, "下红线"),
    ;

    companion object {
        /** 界面展示的 10 个可选状态，顺序即画布「参考线 · 10 选项」顺序 */
        val ALL: List<RefLineUi> = entries

        /** 位掩码可组合；再点一次取消 */
        fun toggle(mask: Int, item: RefLineUi): Int =
            if (mask and item.bit != 0) mask and item.bit.inv() else mask or item.bit

        fun selected(mask: Int): List<RefLineUi> = ALL.filter { mask and it.bit != 0 }

        /** 从既有 RefLineType 位掩码过滤掉动态水平线后，可直接复用同一持久化键 */
        fun fromLegacyMask(mask: Int): Int = mask and ALL.fold(0) { acc, t -> acc or t.bit }
    }
}

/**
 * 参考线弹窗尺寸（窄弹窗，避免遮挡取景器）。
 * 与通用 PopupMetrics 同源，单独列出便于视觉验收。
 */
object RefLinePopup {
    const val WIDTH_DP = 360
    const val COLUMNS = 2
    const val ROW_HEIGHT_DP = 40
    /** 每档一个展示态：10 态，见画布「参考线 · 10 选项全态」 */
    const val STATES = 10
}
