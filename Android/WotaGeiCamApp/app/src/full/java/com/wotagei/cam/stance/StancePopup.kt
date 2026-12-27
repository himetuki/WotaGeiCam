package com.wotagei.cam.stance

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.ui.design.HudAdaptive
import com.wotagei.cam.ui.design.LocalHudBright
import com.wotagei.cam.ui.design.LocalHudPopupAdaptive
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaSpace
import com.wotagei.cam.ui.design.WotaSwitch
import com.wotagei.cam.ui.design.WotaType

/** 弹窗标题：15sp 粗体、主文字白（画布 20/21/94）。 */
private val stanceTitleStyle: TextStyle = WotaType.title.copy(
    fontSize = 15.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.Bold,
)

/** 说明/次级文字：11sp 常规 + textMid（画布 20/21 的说明色 #a6a6a6 映射）。 */
private val stanceNoteStyle: TextStyle = WotaType.label.copy(
    lineHeight = 16.sp,
    fontWeight = FontWeight.Normal,
)

/**
 * 站位提示浮层内容（M3b，用户十七稿弹窗要求逐项）：
 * 精确度 β 滑杆（+重置+说明）／自动·手动模式／手动人数 1~5／GPU·NPU 加速开关
 * （联动设置页"使用GPU"=KEY_DEFAULT_RENDER==GPU 才可开）／打开·扫描模型目录按钮
 * （+模型存放目录文本标注）／当前模型·判定头·安全区版本号文本／模型更新说明。
 *
 * 2026-12-21 P2 视觉改造：壳走 GlassSurface(regular, sheet32)，内部控件走 glassThin 同材质族
 * （分段/步进/文字按钮/3dp 轨道 + 12dp 旋钮滑杆），颜色全部收敛到 WotaColor / WotaType token；
 * 文案、控件、回调与数据流保持原样（不加底栏/×，不改 ControlsPopup 签名与宽度上限）。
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
) {
    // 2026-12-22：录制页无背景弹窗（去 GlassSurface/霜板/大内距），内容直接浮在预览上；
    // 文字与控件按锚点背景局部明暗即时切换。
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.86f)
        .coerceAtLeast(180f).dp
    Column(
        modifier = modifier.widthIn(max = 320.dp)
            .heightIn(max = maxContentHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp, vertical = 1.dp),
        verticalArrangement = Arrangement.spacedBy(WotaSpace.xs),
    ) {
            // ① 总开关 + 标题/副标题
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WotaSpace.xxs),
                ) {
                    Text("站位提示", style = stanceTitleStyle, color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi))
                    Text(
                        "预览态专属 · 仅后置镜头 · 录制中自动暂停，停录恢复",
                        style = stanceNoteStyle,
                        color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                    )
                }
                WotaSwitch(checked = state.enabled, onCheckedChange = onEnabled)
            }
            HorizontalDivider(color = WotaColor.divider.copy(alpha = 0.6f))

            if (state.enabled) {
                // ② 精确度 β（D3：大=宽松/小=严格）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(WotaSpace.s),
                ) {
                    Text(
                        "精确度",
                        style = WotaType.chip,
                        color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        String.format("β=%.2f", state.beta),
                        style = WotaType.mono.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = WotaColor.warn,
                        maxLines = 1,
                    )
                    StanceTextButton("重置", onClick = onBetaReset)
                }
                StanceSlider(
                    value = state.beta,
                    onValueChange = onBeta,
                    valueRange = StanceSpec.BETA_MIN..StanceSpec.BETA_MAX,
                )
                Text(
                    "精确度说明：β 越小判定越严格（人微微偏移就报歪），越大越宽松（大幅偏移也不报）。" +
                        "改完立即生效；默认 0.30。",
                    style = stanceNoteStyle,
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )

                // ③ 人数模式：自动 / 手动 1~5
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(WotaSpace.s),
                ) {
                    Text(
                        "人数",
                        style = WotaType.chip,
                        color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
                        modifier = Modifier.weight(1f),
                    )
                    ModeChip("自动", state.mode == JudgementEngine.MODE_AUTO) {
                        onMode(JudgementEngine.MODE_AUTO, state.nManual)
                    }
                    ModeChip("手动", state.mode == JudgementEngine.MODE_MANUAL) {
                        onMode(JudgementEngine.MODE_MANUAL, state.nManual)
                    }
                    if (state.mode == JudgementEngine.MODE_MANUAL) {
                        // 手动人数 1~5（步进器；自动模式隐藏）
                        StepButton("−") { onMode(JudgementEngine.MODE_MANUAL, state.nManual - 1) }
                        Text(
                            "${state.nManual}",
                            style = WotaType.mono.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
                        )
                        StepButton("+") { onMode(JudgementEngine.MODE_MANUAL, state.nManual + 1) }
                    }
                }

                // ③b 轮询节奏双间隔（用户 r06 口径：轮内每号位间隔 / 两轮之间静默）
                IntervalSlider("轮询内间隔", "流程内每号位播报的间隔", state.lineIntervalMs, onLineInterval)
                IntervalSlider("轮询间间隔", "两轮全流程播报之间的静默", state.pollIntervalMs, onPollInterval)

                // ④ GPU/NPU 加速三态（r03：自动=白名单裁决 / 强制=跳白名单实验（Maleoon 等
                //    新 GPU 白名单未收录但有 GLES compute 能力，运行期验证失败自动回退） / 关）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(WotaSpace.xs),
                ) {
                    Text(
                        "GPU/NPU 加速",
                        style = WotaType.chip,
                        color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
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
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )
                Text(
                    "自动=按兼容性白名单裁决；强制=跳过白名单实验（白名单未收录的新 GPU 如 " +
                        "Maleoon 可能可用，推理验证失败会自动回退并提示）。",
                    style = stanceNoteStyle,
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )

                // ⑤ 预处理提亮（夜间识别，§6 默认关）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(WotaSpace.xxs),
                    ) {
                        Text("预处理提亮", style = WotaType.chip, color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi))
                        Text("夜间识别用；只进检测输入", style = stanceNoteStyle, color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid))
                    }
                    WotaSwitch(checked = state.brighten, onCheckedChange = onBrighten)
                }

                // ⑥ 模型目录 + 扫描导入（用户十七稿：无法直接跳转 → 文本标注 + 扫描按钮）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(WotaSpace.s),
                ) {
                    Text(
                        "模型目录",
                        style = WotaType.chip,
                        color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
                        modifier = Modifier.weight(1f),
                    )
                    StanceTextButton("扫描目录导入", onClick = onImportFromDir, accent = true)
                }
                Text(
                    modelDirText,
                    style = stanceNoteStyle,
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )

                // ⑦ 版本号 + 模型更新说明
                Text(
                    state.versionText,
                    style = stanceNoteStyle,
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )
                Text(
                    "模型更新：把 PC 试验台打出的 model_pack.zip 放进上面的模型目录，点「扫描目录导入」；" +
                        "或直接更新应用。仅导入自己训练或确认可信的模型；包内 SHA 只校验一致性，不证明来源。" +
                        "单模型上限 64MiB、整包 128MiB；导入失败保留原模型组。",
                    style = stanceNoteStyle,
                    color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
                )

                state.fallbackTip?.let {
                    Text(it, style = stanceNoteStyle, color = WotaColor.warn)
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
    Column(verticalArrangement = Arrangement.spacedBy(WotaSpace.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = WotaType.chip,
                color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
                modifier = Modifier.weight(1f),
            )
            Text(
                "${valueMs / 1000.0}s",
                style = WotaType.mono.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = WotaColor.warn,
                maxLines = 1,
            )
        }
        StanceSlider(
            value = valueMs.toFloat(),
            onValueChange = { onChange((it.toLong() / 500L) * 500L) },   // 0.5s 步进
            valueRange = 500f..10000f,
        )
        Text(note, style = stanceNoteStyle, color = HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid))
    }
}

/** 分段/模式 chip：glassThin + r8；选中 brand 18% 底 + 55% 边，未选白 6% 底 + 12% 边。 */
@Composable
private fun ModeChip(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(WotaShape.chip)
    val adaptive = LocalHudPopupAdaptive.current
    val bright = LocalHudBright.current
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (selected) Color(0xFF2563EB) else if (adaptive) HudAdaptive.fillColor(bright) else Color.White,
                tintAlpha = if (selected) 0.26f else if (adaptive) HudAdaptive.fillAlpha(bright, 0.12f) else 0.06f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.85f else if (adaptive) HudAdaptive.borderAlpha(bright, 0.12f) else 0.12f,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = WotaType.chip,
            color = if (enabled) HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi) else WotaColor.textLo,
            maxLines = 1,
        )
    }
}

/** 步进按钮：glassThin + r8 紧凑方形，保留原有点击语义。 */
@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(WotaShape.chip)
    val adaptive = LocalHudPopupAdaptive.current
    val bright = LocalHudBright.current
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (adaptive) HudAdaptive.fillColor(bright) else Color.White,
                tintAlpha = if (adaptive) HudAdaptive.fillAlpha(bright, 0.12f) else 0.06f,
                borderColor = Color.White,
                borderAlpha = if (adaptive) HudAdaptive.borderAlpha(bright, 0.12f) else 0.12f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = WotaType.chip,
            color = HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi),
            maxLines = 1,
        )
    }
}

/** 文字按钮：次按钮白 6% + 16% 边（textMid）；accent 态 brand 18% + 55% 边（textHi）。 */
@Composable
private fun StanceTextButton(text: String, onClick: () -> Unit, accent: Boolean = false) {
    val shape = RoundedCornerShape(WotaShape.chip)
    val adaptive = LocalHudPopupAdaptive.current
    val bright = LocalHudBright.current
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (accent) Color(0xFF2563EB) else if (adaptive) HudAdaptive.fillColor(bright) else Color.White,
                tintAlpha = if (accent) 0.26f else if (adaptive) HudAdaptive.fillAlpha(bright, 0.12f) else 0.06f,
                borderColor = if (accent) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (accent) 0.85f else if (adaptive) HudAdaptive.borderAlpha(bright, 0.16f) else 0.16f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = WotaType.label,
            color = if (accent) HudAdaptive.bareText(LocalHudBright.current, WotaColor.textHi)
            else HudAdaptive.bareSubText(LocalHudBright.current, WotaColor.textMid),
            maxLines = 1,
        )
    }
}

/**
 * 弹窗滑杆（画布 20/21：3dp 轨道 r2、激活 brand、12dp 白旋钮；禁用退 divider/textMid）。
 * 保留 Material3 Slider 的拖动/无障碍/范围语义，只替换 thumb 与 track 的绘制。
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
    val bright = LocalHudBright.current
    val adaptive = LocalHudPopupAdaptive.current
    val idleTrack = if (adaptive) {
        if (bright) Color(0xFF1A1D20).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.36f)
    } else WotaColor.surfaceHigh
    val colors = SliderDefaults.colors(
        thumbColor = HudAdaptive.bareText(bright, WotaColor.textHi),
        activeTrackColor = WotaColor.accent,
        inactiveTrackColor = idleTrack,
        disabledThumbColor = WotaColor.textMid,
        disabledActiveTrackColor = WotaColor.divider,
        disabledInactiveTrackColor = idleTrack,
    )
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        modifier = modifier,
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
            val activeColor = if (enabled) WotaColor.accent else WotaColor.divider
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
