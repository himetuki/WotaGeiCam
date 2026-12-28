package com.wotagei.cam.stance

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.media.ImageReader
import android.os.Build
import android.view.Surface
import com.wotagei.cam.R
import com.wotagei.cam.camera.AnalysisSessionDecision
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.HudAdaptive
import com.wotagei.cam.ui.design.LocalHudBright
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 站位功能门面（**lite 变体**：无 AI 站位，docs/plan/33 桥接 + 2026-11-07 用户裁决：
 * lite 保留站位圆钮做导流）。
 *
 * 与 src/full 的同名类构成同 FQ 名双实现：CameraScreen 只 import 本类与 [StanceUi]。
 * 行为：圆钮照常显示、点击弹**宣传浮层**（「此版本为无AI站位指示版本……」）；
 * 无检测、无叠加、无播报、引擎槽不挂（attach/detach NoOp）。
 * 本文件**不得 import 任何模型/推理符号**——lite 包不携带 tflite 依赖与模型资产。
 */
class StanceFeature private constructor(private val appContext: Context) {

    private val _state = MutableStateFlow(StanceUi())
    val state: StateFlow<StanceUi> = _state.asStateFlow()

    // lite 侧这些方法必须与 src/full 的同名门面保持相同签名（CameraScreen 只认这一份契约），
    // 但 lite 没有模型/推理可消费参数，所以按契约保留形参并显式标注未使用。
    @Suppress("UNUSED_PARAMETER")
    fun prepare(context: Context) {}          // 无模型组可装配

    @Suppress("UNUSED_PARAMETER")
    fun setEnabled(context: Context, on: Boolean) {
        _state.value = _state.value.copy(enabled = on)
    }

    @Suppress("UNUSED_PARAMETER")
    fun setRecordingActive(active: Boolean) {}   // 无录制联动诉求（功能恒关）

    @Suppress("UNUSED_PARAMETER")
    fun setRenderGpuAllowed(allowed: Boolean) {}   // B16：lite 无推理装配

    @Suppress("UNUSED_PARAMETER")
    fun setFrontLens(front: Boolean) {}

    /** 镜头切换未决（Y70）：lite 无分析管线，恒空。 */
    @Suppress("UNUSED_PARAMETER")
    fun setLensSettling(settling: Boolean) {}

    @Suppress("UNUSED_PARAMETER")
    fun setRotation(degrees: Int) {}

    @Suppress("UNUSED_PARAMETER")
    fun onAnalysisSessionDecision(decision: AnalysisSessionDecision) {}

    fun onAnalysisTargetChanged() {}

    fun onPageEnter() {}

    fun onPageExit() {}

    fun onCameraControllerCleared() {}

    fun release() {}

    var attachHook: ((Surface, ImageReader?) -> Boolean)? = null
    var detachHook: (() -> Unit)? = null
    var targetAspectProvider: (() -> Float?)? = null
    var characteristicsProvider: (() -> CameraCharacteristics?)? = null

    /** 实际生效镜头标识（Y09/B14）：lite 无 reader，恒空。 */
    var lensKeyProvider: (() -> String?)? = null

    /** 预览流实际几何（B14）：lite 无叠加，恒空。 */
    var previewGeometryProvider: (() -> PreviewStreamGeometry?)? = null

    /** 无检测输出——lite 恒空叠加。 */
    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun Overlay(modifier: Modifier) {
    }

    /**
     * 宣传浮层（用户 2026-11-07 口径原文文案）。
     *
     * [modifier] 由调用方给：CameraScreen 按实测右缘目标传入 `widthIn(max = …)`（Y55），
     * 窄窗/分屏时面板整体收缩而不是越过右 Dock 槽左缘。
     *
     * 2026-12-21 P2 视觉改造：硬编码半透明底/r18 换 wotaGlass(regular, sheet32) 玻璃壳，
     * 标题/正文/副文换 WotaType + WotaColor token；宽度锚点与文案保持不变（不加 lite 角标/×/底栏）。
     */
    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun ControlsPopup(gpuAllowed: Boolean, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
        val bright = LocalHudBright.current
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "AI 站位提示",
                        style = WotaType.title.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp,
                        ),
                        color = Color(0xFFF8FAFC),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0A0E17).copy(alpha = 0.52f))
                            .border(0.5.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lite",
                            style = WotaType.mono.copy(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                        )
                    }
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
                Text(
                    text = "此版本为无AI站位指示版本，如需使用AI站位指示功能，请前往项目仓库获取",
                    style = WotaType.chip.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 17.sp,
                    ),
                    color = Color(0xFFF1F5F9),
                )
                Text(
                    text = "（full 变体内置 YOLO 站位检测、判定模型与安全区标定，可在录制前对站位偏差给出逐号位语音与画面提示）",
                    style = WotaType.label.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 14.5.sp,
                    ),
                    color = Color(0xFF94A3B8),
                )
            }
        }
    }

    companion object {
        @Volatile
        private var instance: StanceFeature? = null

        fun get(context: Context): StanceFeature =
            instance ?: synchronized(this) {
                instance ?: StanceFeature(context.applicationContext).also { instance = it }
            }
    }
}
