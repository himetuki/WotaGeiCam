package com.wotagei.cam.ui.hud.hos

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.hos.Glass
import com.wotagei.cam.ui.design.hos.HosRadius
import com.wotagei.cam.ui.design.hos.StarRing

/**
 * 录制页底部液态玻璃 Dock：左镜头、中录制键、右相册。
 *
 * 结构（与画布 420×88 一致，数值均为可配置默认值）：
 *
 * ```
 * ┌──────────────────────────────────┐
 * │ [镜头 64×48]   (行星 88)   [相册 64×48] │
 * └──────────────────────────────────┘
 * ```
 *
 * - 三段等间距：内边距 14vp，段间距 (W - 28 - 64*2 - 88) / 2 = 88vp
 * - 横向默认 420vp（原 520vp，收窄 19%）；高度 88vp 不变
 * - 玻璃：glassThick，圆角 32vp，顶部 1vp 高光
 * - 录制键 = 行星 + 星环，环缺口表示分段剩余
 *
 * 不改动既有的录制启动 / 停止入口，只替换外观与命中区描述。
 */
@Composable
fun HudGlassDock(
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = 420.dp,
    height: androidx.compose.ui.unit.Dp = 88.dp,
    recording: Boolean = false,
    segmentRemaining: Float = 1f,
    lensLabel: String = "广角",
    lensFocal: String = "13mm",
    onLens: () -> Unit = {},
    onRecord: () -> Unit = {},
    onGallery: () -> Unit = {},
) {
    // 实现约定（由后续批次落地，不改业务接口）：
    // 1. 外层 Box：glassThick + HosRadius.sheet + 顶部高光
    // 2. Row(horizontalArrangement = Arrangement.SpaceBetween, padding = 20.dp)
    // 3. 左：DockSideSlot(lensLabel, lensFocal, onLens)
    // 4. 中：PlanetRecordButton(recording, segmentRemaining, onRecord)
    // 5. 右：DockGallerySlot(onGallery)
}

/**
 * 星环录制键。
 *
 * 三层：扩散光晕（录制时呼吸）、环（进度/分段缺口）、行星（红实心）。
 * 按压使用 WotaSpring.press；起录确认只播一次 420ms 扩散。
 */
@Composable
fun PlanetRecordButton(
    recording: Boolean,
    segmentRemaining: Float,
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 尺寸来自 StarRing.dock：
    // planetDiameter 56, ringDiameter 88, ringStroke 3, gapDegrees 24, maxRingLayers 2
    // 环颜色 WotaColor.accent，行星 WotaColor.rec
    // 命中区不小于 72vp（WotaHit.recordTouch 既有口径）
}

/** 侧槽：镜头 / 相册共用的玻璃小胶囊（圆角 24vp，高度 48vp）。 */
@Composable
fun DockSideSlot(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 72×48，glassThin，圆角 24vp，文字 11/8sp
}

/**
 * 录制页读数：纯文字浮层，不挤压取景器。
 *
 * 与画布一致：左上两列 × 三行，label 9sp、value 15sp 等宽。
 * 位置由 HudLayout 既有位置表提供，这里只描述排版。
 */
@Composable
fun HudReadoutCluster(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    // Column(spacedBy 12.dp) { Row(spacedBy 40.dp) { ReadoutCell(label, value) } }
}

/** 工具轨：左右各 7 项，玻璃胶囊 96×40，圆角 20vp。 */
@Composable
fun HudToolRail(
    side: Side,
    items: List<ToolItem>,
    modifier: Modifier = Modifier,
) {
    // Column(spacedBy 6.dp, verticalArrangement = Center)
    // 选中：accent 18% 底 + 60% 描边
}

enum class Side { LEFT, RIGHT }

data class ToolItem(val label: String, val selected: Boolean, val onClick: () -> Unit)
