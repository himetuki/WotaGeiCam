package com.wotagei.cam.stance

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.R
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.HudAdaptive
import com.wotagei.cam.ui.design.LocalHudBright
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaSpace
import com.wotagei.cam.ui.design.WotaSwitch
import com.wotagei.cam.ui.design.WotaType

/** 弹窗标题：与录制页主屏高透光学玻璃弹窗统一（12.5sp SemiBold、高对比主白）。 */
private val stanceTitleStyle: TextStyle = WotaType.title.copy(
    fontSize = 12.5.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.3.sp,
)

/** 说明/次级文字：暗黑光学玻璃底上恒定高可读柔灰。 */
private val stanceNoteStyle: TextStyle = WotaType.label.copy(
    fontSize = 10.sp,
    lineHeight = 14.sp,
    fontWeight = FontWeight.Normal,
)

private val StanceInkHi = Color(0xFFF8FAFC)
private val StanceInkMid = Color(0xFF94A3B8)

/**
 * 站位提示浮层内容（M3b）：统一为录制页高透光学暗黑玻璃弹窗体系（GlassSurface + 18dp 圆角 +
 * 精密标题行 + 渐隐发丝分隔线 + 满宽滑块 + 电影蓝选中芯片）。
 */
@Composable
fun StancePopupContent(
    state: StanceController.UiState,
    gpuAllowed: Boolean,
    modelDirText: String,
    onEnabled: (Boolean) -> Unit,
    onBeta: (Float) -> Unit,
    onBetaReset: () -> Unit,
    onMode: (String, Int) -> Unit,
    onGpuMode: (String) -> Unit,
    onLineInterval: (Long) -> Unit,
    onPollInterval: (Long) -> Unit,
    onBrighten: (Boolean) -> Unit,
    onImportFromDir: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val bright = LocalHudBright.current
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.64f)
        .coerceAtLeast(150f).dp
    GlassSurface(
        modifier = modifier.widthIn(min = 248.dp, max = 304.dp),
        tier = WotaGlass.regular,
        corner = WotaShape.sheet,
        cornerOverride = 18.dp,
        tint = if (bright) Color(0xFF070A0F) else Color(0xFF0A0D14),
        alphaOverride = HudAdaptive.popupGlassAlpha(bright, Build.VERSION.SDK_INT < Build.VERSION_CODES.S),
        borderAlphaOverride = HudAdaptive.popupBorderAlpha(bright),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // ① 标题行 + 总开关 + 关闭圆钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text("AI 站位提示", style = stanceTitleStyle, color = StanceInkHi)
                    Text(
                        "仅预览态 · 后置镜头 · 录制中自动暂停",
                        style = stanceNoteStyle,
                        color = StanceInkMid,
                    )
                }
                WotaSwitch(checked = state.enabled, onCheckedChange = onEnabled)
                if (onDismiss != null) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            // 光学发丝渐隐分隔线
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.12f to Color.White.copy(alpha = 0.16f),
                            0.88f to Color.White.copy(alpha = 0.16f),
                            1.0f to Color.Transparent,
                        )
                    )
            )

            if (!state.enabled) {
                Text(
                    "开启后在预览态自动识别站位偏差，给出逐号位画面与语音引导；录制成片不包含叠加提示。",
                    style = stanceNoteStyle,
                    color = StanceInkMid,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxContentHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // ② 精确度 β（D3：大=宽松/小=严格）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WotaSpace.s),
                    ) {
                        Text(
                            "精确度",
                            style = WotaType.chip,
                            color = StanceInkHi,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            String.format("β=%.2f", state.beta),
                            style = WotaType.mono.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                        )
                        StanceTextButton("重置", onClick = onBetaReset)
                    }
                    StanceSlider(
                        value = state.beta,
                        onValueChange = onBeta,
                        valueRange = StanceSpec.BETA_MIN..StanceSpec.BETA_MAX,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "β 越小判定越严格，越大越宽松；默认 0.30，修改立即生效。",
                        style = stanceNoteStyle,
                        color = StanceInkMid,
                    )

                    // ③ 人数模式：自动 / 手动 1~5
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WotaSpace.xs),
                    ) {
                        Text(
                            "人数",
                            style = WotaType.chip,
                            color = StanceInkHi,
                            modifier = Modifier.weight(1f),
                        )
                        ModeChip("自动", state.mode == JudgementEngine.MODE_AUTO) {
                            onMode(JudgementEngine.MODE_AUTO, state.nManual)
                        }
                        ModeChip("手动", state.mode == JudgementEngine.MODE_MANUAL) {
                            onMode(JudgementEngine.MODE_MANUAL, state.nManual)
                        }
                        if (state.mode == JudgementEngine.MODE_MANUAL) {
                            StepButton("−") { onMode(JudgementEngine.MODE_MANUAL, state.nManual - 1) }
                            Text(
                                "${state.nManual}",
                                style = WotaType.mono.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                                color = StanceInkHi,
                            )
                            StepButton("+") { onMode(JudgementEngine.MODE_MANUAL, state.nManual + 1) }
                        }
                    }

                    // ③b 轮询节奏双间隔
                    IntervalSlider("轮询内间隔", "流程内每号位播报的间隔", state.lineIntervalMs, onLineInterval)
                    IntervalSlider("轮询间间隔", "两轮全流程播报之间的静默", state.pollIntervalMs, onPollInterval)

                    // ④ GPU/NPU 加速三态
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WotaSpace.xs),
                    ) {
                        Text(
                            "GPU/NPU 加速",
                            style = WotaType.chip,
                            color = StanceInkHi,
                            modifier = Modifier.weight(1f),
                        )
                        ModeChip("自动", gpuAllowed && state.gpuMode == StanceDetector.MODE_AUTO, gpuAllowed) {
                            onGpuMode(StanceDetector.MODE_AUTO)
                        }
                        ModeChip("强制", gpuAllowed && state.gpuMode == StanceDetector.MODE_FORCE, gpuAllowed) {
                            onGpuMode(StanceDetector.MODE_FORCE)
                        }
                        ModeChip("关", !gpuAllowed || state.gpuMode == StanceDetector.MODE_OFF) {
                            onGpuMode(StanceDetector.MODE_OFF)
                        }
                    }
                    Text(
                        "当前：${state.backendName.ifEmpty { "CPU" }}" +
                            if (gpuAllowed) "" else "（设置页渲染模式为 DIRECT，不可用）",
                        style = stanceNoteStyle,
                        color = StanceInkMid,
                    )
                    Text(
                        "自动=按兼容性白名单裁决；强制=跳过白名单实验（验证失败会自动回退）。",
                        style = stanceNoteStyle,
                        color = StanceInkMid,
                    )

                    // ⑤ 预处理提亮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(WotaSpace.xxs),
                        ) {
                            Text("预处理提亮", style = WotaType.chip, color = StanceInkHi)
                            Text("夜间识别用；只进检测输入", style = stanceNoteStyle, color = StanceInkMid)
                        }
                        WotaSwitch(checked = state.brighten, onCheckedChange = onBrighten)
                    }

                    // ⑥ 模型目录 + 扫描导入
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WotaSpace.s),
                    ) {
                        Text(
                            "模型目录",
                            style = WotaType.chip,
                            color = StanceInkHi,
                            modifier = Modifier.weight(1f),
                        )
                        StanceTextButton("扫描目录导入", onClick = onImportFromDir, accent = true)
                    }
                    Text(modelDirText, style = stanceNoteStyle, color = StanceInkMid)

                    // ⑦ 版本号 + 模型更新说明
                    Text(state.versionText, style = stanceNoteStyle, color = StanceInkMid)
                    Text(
                        "模型更新：把 model_pack.zip 放进模型目录后点「扫描目录导入」或直接更新应用。" +
                            "单模型上限 64MiB、整包 128MiB；导入失败保留原模型组。",
                        style = stanceNoteStyle,
                        color = StanceInkMid,
                    )

                    state.fallbackTip?.let {
                        Text(it, style = stanceNoteStyle, color = WotaColor.warn)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntervalSlider(
    label: String,
    note: String,
    valueMs: Long,
    onChange: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = WotaType.chip,
                color = StanceInkHi,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${valueMs / 1000.0}s",
                style = WotaType.mono.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                color = Color(0xFF93C5FD),
                maxLines = 1,
            )
        }
        StanceSlider(
            value = valueMs.toFloat(),
            onValueChange = { onChange((it.toLong() / 500L) * 500L) },
            valueRange = 500f..10000f,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(note, style = stanceNoteStyle, color = StanceInkMid)
    }
}

/** 分段/模式 chip：光学玻璃 r8；选中电影蓝微光，未选极通透暗凹槽。 */
@Composable
private fun ModeChip(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (selected) Color(0xFF2563EB) else Color(0xFF0A0D14),
                tintAlpha = if (selected) 0.40f else 0.30f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.92f else 0.14f,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = WotaType.chip.copy(fontSize = 11.sp),
            color = if (enabled) StanceInkHi else Color(0xFF64748B),
            maxLines = 1,
        )
    }
}

/** 步进按钮：glassThin + r8 紧凑方形。 */
@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = Color(0xFF0A0D14),
                tintAlpha = 0.34f,
                borderColor = Color.White,
                borderAlpha = 0.16f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = WotaType.chip,
            color = StanceInkHi,
            maxLines = 1,
        )
    }
}

/** 文字按钮：次按钮白 10% + 18% 边；accent 态电影蓝。 */
@Composable
private fun StanceTextButton(text: String, onClick: () -> Unit, accent: Boolean = false) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (accent) Color(0xFF2563EB) else Color.White,
                tintAlpha = if (accent) 0.38f else 0.10f,
                borderColor = if (accent) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (accent) 0.90f else 0.18f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = WotaType.label.copy(fontSize = 10.5.sp),
            color = if (accent) StanceInkHi else Color(0xFFCBD5E1),
            maxLines = 1,
        )
    }
}

/**
 * 弹窗滑杆：满宽对齐弹窗内容宽度，3dp 光学轨道 + 电影蓝进度 + 12dp 白旋钮。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StanceSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val idleTrack = Color.White.copy(alpha = 0.24f)
    val colors = SliderDefaults.colors(
        thumbColor = StanceInkHi,
        activeTrackColor = Color(0xFF3B82F6),
        inactiveTrackColor = idleTrack,
        disabledThumbColor = StanceInkMid,
        disabledActiveTrackColor = WotaColor.divider,
        disabledInactiveTrackColor = idleTrack,
    )
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        modifier = modifier.height(28.dp),
        enabled = enabled,
        valueRange = valueRange,
        colors = colors,
        interactionSource = interactionSource,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = colors,
                enabled = enabled,
                thumbSize = DpSize(12.dp, 12.dp),
            )
        },
        track = { sliderState ->
            val span = valueRange.endInclusive - valueRange.start
            val fraction = if (span > 0f) {
                ((sliderState.value - valueRange.start) / span).coerceIn(0f, 1f)
            } else {
                0f
            }
            val activeColor = if (enabled) Color(0xFF3B82F6) else WotaColor.divider
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                val cy = size.height / 2f
                drawLine(
                    color = idleTrack,
                    start = Offset(0f, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = activeColor,
                    start = Offset(0f, cy),
                    end = Offset(size.width * fraction, cy),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
            }
        },
    )
}
