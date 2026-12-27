@file:OptIn(ExperimentalAnimationApi::class)

package com.wotagei.cam.ui.dialog

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.wotagei.cam.R
import com.wotagei.cam.bt.BtSpeakerController
import com.wotagei.cam.record.CaptureState
import com.wotagei.cam.record.PlaybackCaptureController
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaPillPopup
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaSwitch
import com.wotagei.cam.ui.design.WotaType
import com.wotagei.cam.ui.design.wotaGlass

/**
 * 音源管理弹窗（内录体系批 2）：原「蓝牙」胶囊位换成「音频」chip 后的就近面板。
 *
 * 结构：页签行 + 内容区。**页签是数据驱动的**——内容表 [audioSourceTabs] 是
 * `List<AudioTabSpec>`（key/标题/内容 composable），加新页签 = 表里加一条配置，
 * 弹窗本体的页签行与切换动画都按表渲染，不用再碰。
 *
 * 尺寸平滑自适应：`AnimatedContent` + `SizeTransform(clip = false)`，尺寸动画规格接
 * [LocalMotion.intSize]——这是 Motion.kt 例外 #2（Dock 随内容数变化宽高）登记过的同一份
 * 「容器随内容过渡」规格，两页签内容量/文案长短不同时弹窗大小跟随动画而不是硬跳。
 * 动画通道纪律（MotionHygieneTest）：不用 animateContentSize 之外的布局动画，不直调 tween。
 *
 * 开关真源（音源双开定版 2026-10-07）：左开关（内录）的选中态派生自
 * `controller.state is Active`（状态真源是 controller，见 CameraScreen 的接线）；右开关
 * （环境音）的真源是 [ambientEnabled]（WotaParams.audioEnabled，录制成片的音源通道位）。
 * **两开关独立、可任意组合**（双轨并存，见 audioTrackPlan 桥）——旧「内录激活即环境音关」
 * 的互斥派生是批 2 单源时代的视觉遗留，已废（真机实证：面板显示环境音关、成片仍双轨）。
 * 面板只渲染状态、发意图，不自己持有会话态。
 *
 * 2026-12-21 全界面改造（画布 62/63）：弹窗壳由 `WotaPillPopup` 统一 `GlassSurface(regular, sheet32)`；
 * 页签改 r8 玻璃分段（`wotaGlass(thin)`，选中 brand 18% 洗底 + 55% 描边），说明/状态文字
 * 由 `textLo` 升 `textMid`（§0.4 第 5 条：glassRegular 上不承载 textLo 长文），行宽随 400dp 壳铺满。
 *
 * @param anchor 无默认值必传（§69 锚点纪律）：这枚弹窗锚在触发它的那颗「音频」chip 上，
 *   漏挂锚点浮层就会按 IntRect.Zero 钉在屏幕左上角。
 */
@Composable
fun AudioSourcePanel(
    anchor: IntRect,
    capture: PlaybackCaptureController,
    editable: Boolean,
    onEnableCapture: () -> Unit,
    bt: BtSpeakerController,
    ambientEnabled: Boolean,
    onToggleAmbient: () -> Unit,
    onDismiss: () -> Unit
) {
    val captureState by capture.state.observed()
    val tabs = audioSourceTabs(captureState, editable, onEnableCapture, capture, bt, ambientEnabled, onToggleAmbient)
    var selected by remember { mutableStateOf(tabs.first().key) }
    val motion = LocalMotion.current
    val rawDensity = LocalDensity.current
    val dampedDensity = remember(rawDensity) {
        Density(rawDensity.density, rawDensity.fontScale.coerceAtMost(1.05f))
    }
    // 画布 62/63：400 宽壳、内距 20（标题行 + 右上圆底 × + 分隔线由 WotaPillPopup 统一绘制；
    // showDismiss = false 去掉与右上 × 重复的底部「收起」，为蓝牙权限说明与按钮留出充裕纵高）。
    WotaPillPopup(
        anchor,
        onDismiss,
        title = stringResource(R.string.audio_panel_title),
        maxWidth = 400.dp,
        contentPadding = 18.dp,
        verticalPadding = 12.dp,
        showDismiss = false,
    ) {
        CompositionLocalProvider(LocalDensity provides dampedDensity) {
        // A4 录制中只读：弹窗可开，两个开关禁用（BT 不在可调白名单）
        if (!editable) Text(
            text = stringResource(R.string.cam_recording_readonly),
            style = WotaType.caption,
            color = WotaColor.textMid,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEach { spec ->
                AudioTabSegment(
                    label = spec.title,
                    selected = spec.key == selected,
                    onClick = { selected = spec.key },
                    // fill = false（2026-10-05 紧凑化）并保留 PopupCompactGuardTest 的锚点；
                    // 画布 62/63 的 177×27 等宽两格由 AudioTabSegment 内的 fillMaxWidth 在 weight 槽里铺满
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        // targetState 用 key 而不是 spec 对象：内容表每次重组重建，lambda 身份不_equals，
        // 按 spec 比较会每帧都触发一次假切换；按 key 比较只有真的换页签才动
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                (fadeIn(motion.float) togetherWith fadeOut(motion.float))
                    .using(SizeTransform(clip = false) { _, _ -> motion.intSize })
            },
            label = "AudioSourcePanelTabs"
        ) { key ->
            tabs.first { it.key == key }.content()
        }
        }
    }
}

/**
 * 弹窗页签分段块（画布 62/63）：r8（WotaShape.chip）+ glassThin；选中 brand 18% 洗底 +
 * 55% 描边、白字；未选白 6% + 白 12% 描边、textMid（压玻璃面 ≥ 4.5:1）。
 */
@Composable
private fun AudioTabSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 30.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (selected) Color(0xFF2563EB) else Color(0xFF161B26),
                tintAlpha = if (selected) 0.26f else 0.72f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.85f else 0.14f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = WotaType.chip,
            color = if (selected) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 一枚页签的规格：加新页签 = 在 [audioSourceTabs] 里加一条配置（用户要求的可扩展性） */
data class AudioTabSpec(
    val key: String,
    val title: String,
    val content: @Composable () -> Unit
)

/** 音源管理的内容表：批 2 = 音源选择 + 蓝牙（原面板整块迁入）；双开定版后音源行双独立开关 */
@Composable
private fun audioSourceTabs(
    captureState: CaptureState,
    editable: Boolean,
    onEnableCapture: () -> Unit,
    capture: PlaybackCaptureController,
    bt: BtSpeakerController,
    ambientEnabled: Boolean,
    onToggleAmbient: () -> Unit
): List<AudioTabSpec> {
    // 块体不是风格偏好：守卫（AudioSourceWiringGuardTest）用 bodyOf 锁这张表的表达式，
    // 表达式体让 bodyOf 失去输入、守卫假绿（KotlinSourceScanTest 钉过的坑）
    return listOf(
        AudioTabSpec(key = "source", title = stringResource(R.string.audio_tab_source)) {
            AudioSourceTab(
                captureState, editable, onEnableCapture, capture::shutdown,
                ambientEnabled, onToggleAmbient
            )
        },
        AudioTabSpec(key = "bt", title = stringResource(R.string.audio_tab_bluetooth)) {
            // A4 录制中只读同样覆盖音箱页签：扫描/连接/音量/传输键都吃 editable（审查 P1）
            BtSpeakerPanel(bt, editable)
        }
    )
}

/**
 * 音源选择：左右开关（左 = 捕获设备内音频、右 = 默认环境音）+ 开关下的状态提示小字。
 * **两开关独立**（音源双开定版 2026-10-07）：内录开关 toggle 捕获会话（开=授权、关=拆会话），
 * 环境音开关 toggle 环境音通道位（下次起录生效），互不弹回——四组合都合法（audioTrackPlan 桥）。
 * 录制中两个开关只读（A4：BT 不在可调白名单），弹窗本身照常可开、页签可切。
 */
@Composable
private fun AudioSourceTab(
    captureState: CaptureState,
    editable: Boolean,
    onEnableCapture: () -> Unit,
    onDisableCapture: () -> Unit,
    ambientEnabled: Boolean,
    onToggleAmbient: () -> Unit
) {
    val active = captureState is CaptureState.Active
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AudioSourceRow(
            label = stringResource(R.string.audio_capture_label),
            checked = active,
            enabled = editable,
            onClick = {
                when {
                    captureState is CaptureState.Authorizing -> Unit   // 系统授权框已在场
                    active -> onDisableCapture()         // 已在内录：再点=关闭（开关语义）
                    else -> onEnableCapture()            // Idle/Failed/Revoked 都可（重）授权
                }
            }
        )
        AudioSourceRow(
            label = stringResource(R.string.audio_ambient_label),
            checked = ambientEnabled,
            enabled = editable,
            onClick = {
                // 独立 toggle 环境音通道位
                onToggleAmbient()
            }
        )
        AudioStateHint(captureState)
    }
}

/**
 * 一行开关：整行可点（toggleable 挂行上），Switch 本体只显状态——与设置页同一套观感。
 * 2026-12-21：行宽随 400dp 壳铺满（原 220dp 封宽在 360 内容宽里留空），行高抬到 48vp 命中区
 * （§0.4 触控最小）；左标签主文字 textHi、禁用退 textLo，右侧仍是唯一的 [WotaSwitch]（不改几何）。
 */
@Composable
private fun AudioSourceRow(label: String, checked: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, enabled = enabled, onValueChange = { onClick() }),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) WotaColor.textHi else WotaColor.textLo
        )
        WotaSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

/**
 * 开关下的状态提示小字：授权中 / 失败原因 / 已撤销可重开（P3-3：撤销态必须给重新授权入口）。
 * 普通状态用 textMid（压 glassRegular 过 AA 正文）；失败/撤销按警示色 warn 呈现。
 */
@Composable
private fun AudioStateHint(state: CaptureState) {
    val text = when (state) {
        is CaptureState.Authorizing -> stringResource(R.string.audio_state_authorizing)
        is CaptureState.Active -> stringResource(R.string.audio_state_active)
        is CaptureState.Failed -> stringResource(R.string.audio_state_failed, state.reason)
        is CaptureState.Revoked -> stringResource(R.string.audio_state_revoked)
        is CaptureState.Idle -> stringResource(R.string.audio_state_idle)
    }
    val warn = state is CaptureState.Failed || state is CaptureState.Revoked
    Text(
        text = text,
        style = WotaType.caption,
        color = if (warn) WotaColor.warn else WotaColor.textMid,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    )
}
