package com.wotagei.cam.ui.dialog.hos

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.design.hos.Glass
import com.wotagei.cam.ui.design.hos.HosInk
import com.wotagei.cam.ui.design.hos.HosRadius
import com.wotagei.cam.ui.design.hos.PopupMetrics
import com.wotagei.cam.ui.dialog.hos.PopupMotion

/**
 * 弹窗骨架：标题 + 状态 + 关闭 / 内容 / 取消 · 确定。
 *
 * 与画布「HO弹窗 / HP弹窗」一一对应：
 * - 宽度取 [PopupMetrics.width]（录制页 340、播放页 380、极窄 320）
 * - 圆角 32vp，玻璃 glassRegular
 * - 内边距 20vp，分区 24vp，行高 48vp（紧凑 40vp）
 * - 内容错峰 20ms/行
 *
 * 只描述结构，不改变任何面板既有参数总线。
 */
@Composable
fun HosPopup(
    metrics: PopupMetrics,
    title: String,
    status: String? = null,
    onClose: () -> Unit,
    onReset: (() -> Unit)? = null,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Column(width = metrics.width)
    //   Header(title, status, onClose)          // 高 46vp，底部 1vp 分隔线
    //   Column(padding 20vp, spacedBy 24vp) { content() }
    //   Footer(onReset, onConfirm)              // 高 48vp，按钮 84×30，圆角 16vp
}

/** 分区标题：9sp，字距 1.8，颜色 textDim。 */
@Composable
fun PopupSection(label: String) { }

/** 行：左标签 11sp、右值 9sp 等宽、可选勾选。 */
@Composable
fun PopupRow(label: String, value: String? = null, checked: Boolean = false) { }

/** 分段：圆角 8vp，选中 accent 18% 底 + 60% 描边，底 120ms 淡入。 */
@Composable
fun PopupSegmented(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) { }

/** 开关：轨道 40×22，圆角 11，旋钮 180ms 位移。 */
@Composable
fun PopupSwitch(label: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) { }

/** 滑杆：轨道 3vp，旋钮 12vp，拖动跟手、松手 160ms 回弹。 */
@Composable
fun PopupSlider(
    label: String,
    value: String,
    fraction: Float,
    onChange: (Float) -> Unit,
) { }

/** 复选网格：13×13，圆角 3，勾 140ms 缩放。 */
@Composable
fun PopupCheckGrid(items: List<Pair<String, Boolean>>, columns: Int, onToggle: (Int) -> Unit) { }

/** 说明文字：9sp，行高 1.55×，颜色 textDim。 */
@Composable
fun PopupNote(vararg lines: String) { }
