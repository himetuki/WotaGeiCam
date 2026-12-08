package com.wotagei.cam.ui.dialog.hos

/**
 * 播放页弹窗规格（与 Pixso「HP弹窗」画布一一对应）。
 *
 * 播放页弹窗宽度 360–420vp，避开画面中心；圆角 32vp，玻璃 glassRegular。
 * 只描述画面与状态，不改动 PlayerEngine / 导出 / 修复的业务接口。
 */
object PlayerPopupCatalog {

    val all: List<PopupSpec> = listOf(
        PopupSpec("speed", "播放倍速", 360, { if (it == 0) "1x" else "0.5x" }, listOf(
            Block.Row("0.1x", checkIndex = intArrayOf(4, 2)),
            Block.Row("0.3x", checkIndex = intArrayOf(4, 2)),
            Block.Row("0.5x", checkIndex = intArrayOf(4, 2)),
            Block.Row("0.75x", checkIndex = intArrayOf(4, 2)),
            Block.Row("1x", checkIndex = intArrayOf(4, 2)),
            Block.Note(listOf("逐帧步进与 AB 循环共用倍速")),
        )),
        PopupSpec("track", "选择音轨", 380, { if (it == 0) "环境音" else "内录" }, listOf(
            Block.Row("环境音", { "AAC 48k" }, intArrayOf(0, 1)),
            Block.Row("内录", { "AAC 48k" }, intArrayOf(0, 1)),
            Block.Seg("同步", listOf("未同步", "自动校准", "手动"), intArrayOf(0, 1)),
            Block.Slider("手动偏移", { if (it == 0) "0 ms" else "+42 ms" }, floatArrayOf(0.5f, 0.58f)),
            Block.Note(listOf("分享原片不改写音轨", "导出/修复时才应用残差")),
        )),
        PopupSpec("clip", "剪辑导出", 400, { if (it == 0) "无损" else "后渲染" }, listOf(
            Block.Seg("导出方式", listOf("无损", "后渲染"), intArrayOf(0, 1)),
            Block.Row("入点", { "00:12.4" }),
            Block.Row("出点", { "00:38.9" }),
            Block.Row("保留", { "26.5 s" }),
            Block.Grid(3, listOf("光晕" to intArrayOf(0, 1), "降噪" to intArrayOf(0, 0), "残影" to intArrayOf(0, 1))),
            Block.Note(listOf("无损不重编码；后渲染叠加所选效果", "曲线已烘进画面，不重复渲染")),
        )),
        PopupSpec("arc", "光弧修复", 380, { if (it == 0) "GPU" else "CPU" }, listOf(
            Block.Seg("目标帧率", listOf("24 fps", "25 fps"), intArrayOf(0, 1)),
            Block.Seg("取亮方式", listOf("标准 MEND", "Max 变亮"), intArrayOf(0, 1)),
            Block.Slider("并入门槛", { "12" }, floatArrayOf(0.375f, 0.375f)),
            Block.Row("GPU 加速", { "推荐" }, intArrayOf(0, 1)),
            Block.Row("纯 CPU", { "兼容" }, intArrayOf(0, 1)),
            Block.Note(listOf("后台生成新视频，不改原片")),
        )),
        PopupSpec("tag", "分类标签", 360, { "2 个" }, listOf(
            Block.Row("生日", { "×" }),
            Block.Row("练习", { "×" }),
            Block.Note(listOf("输入新标签，回车添加")),
        )),
        PopupSpec("purge", "彻底删除", 360, { "不可恢复" }, listOf(
            Block.Row("练习-12-07 21-04", { "25.4 MB" }),
            Block.Row("收藏与标签", { "一并清除" }),
            Block.Note(listOf("彻底删除后不可恢复")),
        )),
    )
}
