package com.wotagei.cam.ui.dialog.hos

/**
 * 录制页 20 个控件弹窗的规格表（与 Pixso「HO弹窗」画布一一对应）。
 *
 * 每个条目描述：宽度、状态数量、每个状态下各控件的取值。
 * 只描述画面与状态映射，不改变既有参数总线（WotaParams）与 GL 侧算法。
 */
data class PopupSpec(
    val key: String,
    val title: String,
    val widthDp: Int,
    val statusOf: (Int) -> String,
    val blocks: List<Block>,
)

sealed interface Block {
    data class Section(val label: String) : Block
    data class Row(val label: String, val value: (Int) -> String? = { null }, val checkIndex: IntArray? = null) : Block
    data class Seg(val label: String, val options: List<String>, val sel: IntArray) : Block
    data class Switch(val label: String, val sub: String? = null, val on: BooleanArray) : Block
    data class Slider(val label: String, val value: (Int) -> String, val pct: FloatArray) : Block
    data class Grid(val cols: Int, val items: List<Pair<String, IntArray?>>) : Block
    data class Note(val lines: List<String>) : Block
    data class Wheel(val hue: FloatArray, val hint: String) : Block
    data class Curve(val points: List<FloatArray>) : Block
}

object RecordingPopupCatalog {

    /** 状态数：2 表示画布上的「状态0 / 状态1」两列。 */
    const val STATES = 2

    val all: List<PopupSpec> = listOf(
        PopupSpec("size", "分辨率 & 帧率", 340, { if (it == 0) "1080p · 25p" else "4K · 24p" }, listOf(
            Block.Section("分辨率"),
            Block.Row("3840×2160", checkIndex = intArrayOf(1, 0)),
            Block.Row("1920×1080", checkIndex = intArrayOf(1, 0)),
            Block.Row("1280×720", checkIndex = intArrayOf(1, 0)),
            Block.Section("帧率"),
            Block.Grid(4, listOf("24" to intArrayOf(1, 1), "25" to intArrayOf(1, 1), "30" to intArrayOf(1, 1), "60" to intArrayOf(1, 0))),
            Block.Note(listOf("※ 近似档自动抽帧", "本机 640×480 – 3840×2160")),
        )),
        PopupSpec("shutter", "快门速度", 340, { "1/24" }, listOf(
            Block.Seg("曝光模式", listOf("自动", "程序", "手动"), intArrayOf(0, 2)),
            Block.Grid(3, listOf("1/24" to intArrayOf(1, 1), "1/25" to intArrayOf(0, 0), "1/30" to intArrayOf(0, 0),
                "1/50" to intArrayOf(0, 1), "1/60" to intArrayOf(0, 0), "1/100" to intArrayOf(0, 0))),
            Block.Switch("自动微调曝光", "自动微调以稳帧", booleanArrayOf(true, false)),
            Block.Slider("手动微调", { if (it == 0) "+0 ms" else "+3 ms" }, floatArrayOf(0f, 0.38f)),
            Block.Note(listOf("1/24 · 1/25 满窗长曝光保光弧")),
        )),
        PopupSpec("iso", "感光度", 320, { "400" }, listOf(
            Block.Row("自动", checkIndex = intArrayOf(0, 3)),
            Block.Row("100", checkIndex = intArrayOf(0, 3)),
            Block.Row("200", checkIndex = intArrayOf(0, 3)),
            Block.Row("400", checkIndex = intArrayOf(0, 3)),
            Block.Row("800", checkIndex = intArrayOf(0, 3)),
            Block.Row("1600", checkIndex = intArrayOf(0, 3)),
            Block.Note(listOf("手动档需先切手动曝光", "录制中 ISO 可调")),
        )),
        PopupSpec("ev", "曝光补偿", 320, { "+0.3" }, listOf(
            Block.Slider("曝光补偿", { if (it == 0) "0.0 EV" else "+0.3 EV" }, floatArrayOf(0.5f, 0.575f)),
            Block.Grid(4, listOf("-1.0" to null, "-0.7" to null, "-0.3" to null, "0" to intArrayOf(1, 0),
                "+0.3" to intArrayOf(0, 1), "+0.7" to null, "+1.0" to null, "+1.3" to null)),
            Block.Note(listOf("1/3 档步进")),
        )),
        PopupSpec("wb", "白平衡", 340, { if (it == 0) "自动" else "手动" }, listOf(
            Block.Seg("模式", listOf("自动", "预设", "手动"), intArrayOf(0, 2)),
            Block.Grid(3, listOf("白炽灯" to null, "荧光灯" to null, "暖荧光" to null,
                "日光" to intArrayOf(0, 1), "阴天" to null, "阴影" to null)),
            Block.Slider("色温", { if (it == 0) "—" else "5600 K" }, floatArrayOf(0.52f, 0.52f)),
            Block.Note(listOf("不接受手动增益时改画面算法")),
        )),
        PopupSpec("zoom", "变焦", 320, { "1.0×" }, listOf(
            Block.Slider("变焦", { if (it == 0) "1.0×" else "2.0×" }, floatArrayOf(0.08f, 0.35f)),
            Block.Grid(4, listOf("0.5×" to null, "1.0×" to intArrayOf(1, 0), "2.0×" to intArrayOf(0, 1), "5.0×" to null)),
            Block.Note(listOf("双指捏合也可变焦")),
        )),
        PopupSpec("focus", "对焦", 340, { if (it == 0) "自动" else "手动" }, listOf(
            Block.Seg("对焦模式", listOf("自动", "手动"), intArrayOf(0, 1)),
            Block.Slider("手动对焦", { "0.62" }, floatArrayOf(0.62f, 0.62f)),
            Block.Switch("锁定对焦", "轻触画面不重新对焦", booleanArrayOf(false, true)),
            Block.Note(listOf("双击锁定 · 长按解锁")),
        )),
        PopupSpec("bitrate", "码率", 340, { "25 Mbps" }, listOf(
            Block.Row("5 Mbps", { "7h" }, intArrayOf(2, 4)),
            Block.Row("10 Mbps", { "3h30m" }, intArrayOf(2, 4)),
            Block.Row("20 Mbps", { "1h45m" }, intArrayOf(2, 4)),
            Block.Row("35 Mbps", { "1h" }, intArrayOf(2, 4)),
            Block.Row("50 Mbps", { "42m" }, intArrayOf(2, 4)),
            Block.Note(listOf("单段 3.5 GiB 自动换段")),
        )),
        PopupSpec("lens", "镜头", 340, { "广角 26mm" }, listOf(
            Block.Row("超广角", { "13mm" }, intArrayOf(1, 2)),
            Block.Row("广角", { "26mm" }, intArrayOf(1, 2)),
            Block.Row("长焦", { "52mm" }, intArrayOf(1, 2)),
            Block.Row("前置", { "26mm" }, intArrayOf(1, 2)),
            Block.Note(listOf("录制中不可切换")),
        )),
        PopupSpec("refline", "参考线", 340, { "已选 3" }, listOf(
            Block.Grid(2, listOf("三分法" to intArrayOf(1, 1), "对角线" to intArrayOf(0, 1), "安全框" to intArrayOf(1, 0),
                "网格" to intArrayOf(1, 1), "中心十字" to intArrayOf(0, 0), "广播安全框" to intArrayOf(0, 1))),
            Block.Note(listOf("仅冷启动默认；录制页改动会被记住")),
        )),
        PopupSpec("monitor", "屏幕监看", 360, { if (it == 0) "斑马纹" else "峰值" }, listOf(
            Block.Seg("效果", listOf("关", "斑马纹", "峰值"), intArrayOf(0, 2)),
            Block.Slider("斑马纹阈值", { "90%" }, floatArrayOf(0.9f, 0.9f)),
            Block.Seg("条纹密度", listOf("稀疏", "适中", "稠密"), intArrayOf(1, 1)),
            Block.Slider("峰值强度", { "70%" }, floatArrayOf(0.7f, 0.7f)),
            Block.Note(listOf("只上屏，不进成片", "需 GPU 渲染")),
        )),
        PopupSpec("flash", "闪光灯", 320, { "常亮" }, listOf(
            Block.Row("关闭", checkIndex = intArrayOf(0, 3)),
            Block.Row("开启", checkIndex = intArrayOf(0, 3)),
            Block.Row("自动", checkIndex = intArrayOf(0, 3)),
            Block.Row("常亮照明", checkIndex = intArrayOf(0, 3)),
        )),
        PopupSpec("stab", "防抖", 340, { "OIS+EIS" }, listOf(
            Block.Row("关闭", checkIndex = intArrayOf(1, 3)),
            Block.Row("光学防抖", checkIndex = intArrayOf(1, 3)),
            Block.Row("电子防抖", checkIndex = intArrayOf(1, 3)),
            Block.Row("光学加电子", checkIndex = intArrayOf(1, 3)),
            Block.Note(listOf("高帧率下部分机型关 EIS")),
        )),
        PopupSpec("storage", "存储空间", 340, { "42.6 GB" }, listOf(
            Block.Row("可用空间", { "42.6 GB" }),
            Block.Row("当前码率可录", { "3h48m" }),
            Block.Row("单段上限", { "3.5 GiB" }),
            Block.Note(listOf("估算未计分段开销")),
        )),
        PopupSpec("audio", "音频", 360, { if (it == 0) "环境音" else "内录" }, listOf(
            Block.Seg("音源", listOf("环境音", "内录"), intArrayOf(0, 1)),
            Block.Switch("内录系统音频", "需通知权限", booleanArrayOf(false, true)),
            Block.Slider("蓝牙音量", { "40%" }, floatArrayOf(0.4f, 0.4f)),
            Block.Note(listOf("内录采集系统正在播放的音频")),
        )),
        PopupSpec("denoise", "降噪", 360, { if (it == 0) "GPU 双边" else "HAL 高" }, listOf(
            Block.Seg("画面降噪", listOf("关", "HAL快", "HAL高", "GPU"), intArrayOf(0, 2)),
            Block.Seg("音频降噪", listOf("关", "系统"), intArrayOf(1, 1)),
            Block.Note(listOf("HAL 零额外功耗", "GPU 双边仅 GPU 可用")),
        )),
        PopupSpec("glow", "光晕", 360, { if (it == 0) "像素色" else "色盘色" }, listOf(
            Block.Switch("光晕", "进成片，下一真帧生效", booleanArrayOf(false, true)),
            Block.Seg("颜色", listOf("像素色", "色盘色"), intArrayOf(0, 1)),
            Block.Wheel(floatArrayOf(20f, 24f), "双击归零 · 点圆心回中性"),
            Block.Slider("亮度阈值", { "62%" }, floatArrayOf(0.62f, 0.62f)),
            Block.Slider("增益", { "1.4×" }, floatArrayOf(0.4f, 0.4f)),
        )),
        PopupSpec("tone", "色调", 340, { "4 项已调" }, listOf(
            Block.Slider("黑点", { "-0.06" }, floatArrayOf(0.44f, 0.44f)),
            Block.Slider("白点", { "+0.04" }, floatArrayOf(0.54f, 0.54f)),
            Block.Slider("阴影", { "+0.12" }, floatArrayOf(0.6f, 0.6f)),
            Block.Slider("高光", { "-0.08" }, floatArrayOf(0.42f, 0.42f)),
            Block.Note(listOf("进成片，与曲线共用 LUT")),
        )),
        PopupSpec("echo", "残影", 380, { if (it == 0) "保持亮度" else "提亮拖尾" }, listOf(
            Block.Seg("合成模式", listOf("保持亮度", "提亮拖尾"), intArrayOf(0, 1)),
            Block.Slider("光弧倍数", { if (it == 0) "×4" else "×6" }, floatArrayOf(0.3f, 0.5f)),
            Block.Seg("拖尾颜色", listOf("关", "加色", "减色", "择色", "除色"), intArrayOf(0, 1)),
            Block.Wheel(floatArrayOf(18f, 20f), "双击回归默认"),
            Block.Slider("容差", { "35%" }, floatArrayOf(0.35f, 0.35f)),
        )),
        PopupSpec("curve", "RGB 曲线", 360, { if (it == 0) "白" else "绿" }, listOf(
            Block.Seg("通道", listOf("白", "红", "绿", "蓝"), intArrayOf(0, 2)),
            Block.Curve(listOf(floatArrayOf(0.2f, 0.8f), floatArrayOf(0.5f, 0.5f), floatArrayOf(0.8f, 0.2f))),
            Block.Note(listOf("拖节点调色 · 全部复位")),
        )),
    )
}
