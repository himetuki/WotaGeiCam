package com.wotagei.cam.ui.spec

/**
 * 源码枚举镜像（设计稿与实现共用的唯一选项集）。
 *
 * 每个枚举都抄自 Android 既有实现，标签文案保持一字不改：
 * - `core/Constants.kt`：AeMode / AfMode / WbPreset / Flash / Stabilize / FrameEffect / PeakingColor / ArcConvertMode
 * - `ui/dialog/CameraDialogs.kt` 的 `*LabelRes`：即下表的 label
 *
 * 设计稿中的任何选项组都必须逐项命中这里，不得自造。
 */
object SourceEnums {

    /** AE 三档：自动 / 手动 / 锁定 AE·AF */
    enum class AeMode(val label: String) {
        AUTO("自动"),
        MANUAL("手动"),
        LOCK("锁定 AE/AF"),
    }

    /** AF 四档（不是「连续/单次」两档） */
    enum class AfMode(val label: String) {
        CONTINUOUS_VIDEO("录像连续"),
        CONTINUOUS_PICTURE("拍照连续"),
        MACRO("微距"),
        MANUAL("手动"),
    }

    /** AWB 九档（含手动色温） */
    enum class WbPreset(val label: String) {
        AUTO("自动"),
        INCANDESCENT("白炽灯"),
        FLUORESCENT("荧光灯"),
        WARM_FLUORESCENT("暖荧光"),
        DAYLIGHT("日光"),
        CLOUDY_DAYLIGHT("阴天"),
        TWILIGHT("黄昏"),
        SHADE("阴影"),
        MANUAL("手动色温"),
    }

    enum class Flash(val label: String) {
        OFF("闪光关闭"),
        ON("闪光开启"),
        AUTO("闪光自动"),
        TORCH("常亮照明"),
    }

    enum class Stabilize(val label: String) {
        OFF("防抖关闭"),
        OIS("光学防抖"),
        EIS("电子防抖"),
        OIS_EIS("光学加电子"),
    }

    enum class FrameEffect(val label: String) {
        NONE("关"),
        ZEBRA("斑马纹"),
        PEAKING("峰值"),
    }

    /** 峰值颜色五档（白/绿/蓝/橙/红），不是四色 */
    enum class PeakingColor(val label: String) {
        WHITE("白"),
        GREEN("绿"),
        BLUE("蓝"),
        ORANGE("橙"),
        RED("红"),
    }

    /** 24/25 无原生档时的录制期转换 */
    enum class ArcConvertMode(val label: String) {
        MEND("自动抽帧补弧"),
        DROP("仅抽帧"),
    }

    /** 画质档（码率） */
    val BITRATES_MBPS = listOf(5, 10, 20, 35, 50)

    /** 采样率 */
    val SAMPLE_RATES_HZ = listOf(32000, 44100, 48000)

    /** 帧率档 */
    val FPS = listOf(24, 25, 30, 50, 60, 120, 240)

    /** 比例标签（全屏档运行时按屏幕比例推导，不写死尺寸） */
    val ASPECTS = listOf("16:9", "20:9", "4:3", "1:1", "5:3", "4:3p")

    /** 参考线十档（已剔除动态水平线） */
    val REF_LINES = listOf(
        "三分法网格", "对角线", "十字准线", "广播安全框", "安全区域",
        "网格", "中心标记", "上红线", "中红线", "下红线",
    )
}
