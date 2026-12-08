package com.wotagei.cam.ui.hud.hint

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 录制页「提示类」控件规范。
 *
 * 语义基准：Android 既有实现
 * - 站位提示：`stance/StancePopup.kt`、`stance/StanceOverlay.kt`、`stance/StanceTypes.kt`（Verdict）
 * - Toast：`CamPill`/`params.lowFpsHint` 等既有提示出口
 *
 * 本文件只描述画面与参数，不改变判定、播报与录制逻辑。
 * 未在源码中给出的数值，一律以可配置默认值标注。
 */
@Immutable
data class ToastSpec(
    val maxWidth: Dp = 420.dp,
    val height: Dp = 40.dp,
    val horizontalPadding: Dp = 14.dp,
    val corner: Dp = 16.dp,
    val iconSize: Dp = 8.dp,
    val textSize: Int = 11,
    val topInset: Dp = 12.dp,
    val maxStack: Int = 2,
    val gap: Dp = 8.dp,
    val durationMs: Int = 2600,
    val enterMs: Int = 180,
    val exitMs: Int = 160,
    val enterRiseDp: Dp = 8.dp,
)

object HudToast {
    val default = ToastSpec()
    enum class Kind { INFO, WARN, ERROR, OK }
}

/**
 * 号位叠加（站位提示的判定输出）。
 *
 * 语义来自 `StanceOverlay`：
 * - 每号位一个圆角外框 + 标签「N号 往左 / 往右 / 完成 / ✓」
 * - 完成 = 绿 `#22CC66`；往左/往右 = 红 `#FF5555`；其余 = 蓝 `#55AAFF`
 * - 缺人 = 淡灰人形外廓 `#66CCCCCC` + 「N号缺」
 * - 叠加层与站位线同通道，**不进成片**；几何缺失时不绘制
 */
@Immutable
data class StanceOverlaySpec(
    val strokeWidth: Dp = 3.dp,
    val cornerRadius: Dp = 12.dp,
    val labelSize: Int = 14,
    val ghostLabelSize: Int = 13,
    val doneColor: Long = 0xFF22CC66,
    val offColor: Long = 0xFFFF5555,
    val neutralColor: Long = 0xFF55AAFF,
    val ghostColor: Long = 0x66CCCCCC,
)

object StanceOverlay {
    val default = StanceOverlaySpec()

    /** 与 `StanceTypes.Verdict` 一一对应，文案不得改写。 */
    enum class Verdict(val speak: String) {
        OK("完成"),
        LEFT("往左"),
        RIGHT("往右"),
        MISSING("缺人"),
    }
}

/**
 * 站位提示弹窗规范。
 *
 * 语义按 `StancePopup.kt` 逐项照搬：
 * 总开关（预览态专属 · 仅后置镜头 · 录制中自动暂停，停录恢复）
 * → 精确度 β（越小越严格，默认 0.30，可重置）
 * → 人数（自动 / 手动 1~5）
 * → 轮询内间隔 / 轮询间间隔（0.5s 步进）
 * → GPU/NPU 加速（自动 / 强制 / 关，强制为跳过白名单实验，失败自动回退）
 * → 预处理提亮（夜间识别，只进检测输入）
 * → 模型目录 + 扫描目录导入
 * → 版本号 + 模型更新说明（单模型 ≤64MiB、整包 ≤128MiB，失败保留原模型组）
 * → fallbackTip（橙色）
 */
@Immutable
data class StancePopupSpec(
    val width: Dp = 360.dp,
    val minWidthLegacy: Dp = 264.dp,
    val maxWidthLegacy: Dp = 320.dp,
    val corner: Dp = 32.dp,
    val padding: Dp = 18.dp,
    val betaDefault: Float = 0.30f,
    /** 源码 `StanceSpec.BETA_MIN..BETA_MAX` = 0.05..0.95 */
    val betaRange: ClosedFloatingPointRange<Float> = 0.05f..0.95f,
    val manualCountRange: IntRange = 1..5,
    val intervalRangeMs: LongRange = 500L..10000L,
    val intervalStepMs: Long = 500L,
    val lineIntervalDefaultMs: Long = 2000L,
    val pollIntervalDefaultMs: Long = 4000L,
    val modelPackLimitMiB: Int = 64,
    val modelPackTotalLimitMiB: Int = 128,
)

object StancePopup {
    val default = StancePopupSpec()

    enum class Mode { AUTO, MANUAL }
    enum class GpuMode { AUTO, FORCE, OFF }
}

/**
 * 水平俯仰指示仪：两种呈现共用同一读数。
 *
 * 图形态 = 圆形气泡 + 俯仰刻度带；数值态 = 等宽数值两行。
 * 动态水平线已从参考线选项中移除，该能力只由本控件承载。
 */
@Immutable
data class LevelSpec(
    val graphicSize: Dp = 96.dp,
    val compactWidth: Dp = 148.dp,
    val compactHeight: Dp = 96.dp,
    val numericValueSize: Int = 30,
    val numericLabelSize: Int = 10,
    val valueFadeMs: Int = 160,
    val bubbleSpringMs: Int = 120,
    val settleMs: Int = 420,
    val zeroThresholdDeg: Float = 0.5f,
    val warnThresholdDeg: Float = 15f,
)

object LevelIndicator {
    val default = LevelSpec()
    enum class Presentation { GRAPHIC, NUMERIC }
}
