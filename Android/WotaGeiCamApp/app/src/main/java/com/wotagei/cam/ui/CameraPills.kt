package com.wotagei.cam.ui

import android.content.Context
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.R
import com.wotagei.cam.core.ArcConvertMode
import com.wotagei.cam.core.ArcMergeDeadband
import com.wotagei.cam.core.AeMode
import com.wotagei.cam.core.AfMode
import com.wotagei.cam.core.CameraAbility
import com.wotagei.cam.core.DisplayScale
import com.wotagei.cam.core.ExposureCorrection
import com.wotagei.cam.core.Flash
import com.wotagei.cam.core.FrameEffect
import com.wotagei.cam.core.GlowParams
import com.wotagei.cam.core.GlowStatus
import com.wotagei.cam.core.glowStatusNote
import com.wotagei.cam.core.LensSlot
import com.wotagei.cam.core.LensType
import com.wotagei.cam.core.onlyThirtyFpsAvailable
import com.wotagei.cam.core.PeakingColor
import com.wotagei.cam.core.RefLineType
import com.wotagei.cam.core.RenderMode
import com.wotagei.cam.core.Size
import com.wotagei.cam.core.Stabilize
import com.wotagei.cam.core.WbPreset
import com.wotagei.cam.core.WotaParams
import com.wotagei.cam.core.WotaTiers
import com.wotagei.cam.core.buildVideoSizeTable
import com.wotagei.cam.core.screenAspectOf
import com.wotagei.cam.core.enumerateLenses
import com.wotagei.cam.core.hFovOf
import com.wotagei.cam.core.resolveDisplayRtOrNull
import com.wotagei.cam.core.ParamState
import com.wotagei.cam.core.sizeCloseTo
import com.wotagei.cam.record.ArcMergeMode
import com.wotagei.cam.record.StorageEstimate
import com.wotagei.cam.ui.design.PillChoices
import com.wotagei.cam.ui.design.PillOption
import com.wotagei.cam.ui.design.PillRow
import com.wotagei.cam.ui.design.PillRowList
import com.wotagei.cam.ui.design.PillSlider
import com.wotagei.cam.ui.design.PillToggles
import com.wotagei.cam.ui.design.WotaChip
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaSwitch
import com.wotagei.cam.ui.design.WotaPillPopup
import com.wotagei.cam.ui.design.WotaType
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.widget.SliderKey
import com.wotagei.cam.ui.widget.deadbandLadder
import com.wotagei.cam.ui.widget.diopterLadder
import com.wotagei.cam.ui.widget.evLadder
import com.wotagei.cam.ui.widget.isoLadder
import com.wotagei.cam.ui.widget.kelvinLadder
import com.wotagei.cam.ui.widget.percentLadder
import com.wotagei.cam.ui.widget.shutterLadder
import com.wotagei.cam.ui.widget.tintLadder
import com.wotagei.cam.ui.widget.zoomLadder
import com.wotagei.cam.ui.dialog.afLabelRes
import com.wotagei.cam.ui.dialog.aeLabelRes
import com.wotagei.cam.ui.dialog.bitrateText
import com.wotagei.cam.ui.dialog.effectLabelRes
import com.wotagei.cam.ui.dialog.evText
import com.wotagei.cam.ui.dialog.flashLabelRes
import com.wotagei.cam.ui.dialog.freeSpaceText
import com.wotagei.cam.ui.dialog.lensLabelRes
import com.wotagei.cam.ui.dialog.observed
import com.wotagei.cam.ui.dialog.peakingColorLabelRes
import com.wotagei.cam.ui.dialog.shutterItems
import com.wotagei.cam.ui.dialog.shutterText
import com.wotagei.cam.ui.dialog.sizeText
import com.wotagei.cam.ui.dialog.stabLabelRes
import com.wotagei.cam.ui.dialog.wbLabelRes
import com.wotagei.cam.ui.dialog.zebraThresholdOfUi
import com.wotagei.cam.ui.dialog.zebraUiOfThreshold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 录制页就近胶囊的类别（一个 key 只管一件事）。
 *
 * 没扩 [com.wotagei.cam.core.HudItem] 是因为那一位掩码要写进 `hud_items` 持久化键，
 * 加值就等于改存量配置语义；右竖 Dock 的「对焦」本来也不属于可自定义读数。
 * 每个 key 的锚点写入方登记在 [pillAnchorWriters]，新增 key 必须同步那一行。
 */
enum class PillKey { SIZE, FPS, SHUTTER, ISO, EV, WB, ZOOM, FOCUS, BITRATE, LENS, REFLINE, MONITOR, FLASH, STAB, STORAGE, BT, DENOISE, GLOW, TONE, ECHO }

/**
 * 录制中仍可调参的白名单（A4，2026-10-17 拍板）：其余胶囊录制中可开窗但控件只读。
 * 单点定义——弹窗控件闸与守卫测试都读这一张表，别在别处再写一份。
 *
 * 2026-10-27（25 号计划 B4）：`MONITOR` **整组**进白名单（效果档 + 斑马阈值/密度 + 峰值强度/颜色）。
 * 依据是双槽模型：这些只改 DISPLAY 槽（判读工具只上屏），成片一个字节都不变；引擎的
 * state-only 护栏（`skip = !hasFrame`）保证切监看不往成片塞重复帧。
 *
 * 2026-10-27（24 号计划 B7）：`GLOW` 进白名单，但语义与 MONITOR **相反**——Glow 是 scene layer，
 * 录制中改它**会改接下来几帧的成片**（烘焙进像素，已录的不受影响）。允许调是因为：
 * ① `GlowProvider.setGlowParams` 不触发重画 ⇒ 不产生重复帧、不推进 PTS 网格；
 * ② 光晕是"现场可判断"的观感参数——练习时单条 1~4 分钟、一个动作常反复重录，需要边看边调（与监看同一个使用场景）。
 * 面板常驻一句"进成片"的说明（`cam_glow_note`），不许静默。
 *
 * 2026-10-28（29 §4.4-5 / §九-2）：`TONE` 按 Glow 同一先例进白名单——scene layer，录制中改
 * 会改成片（已录的不变）；四条滑杆每拍写总线（tone 烘焙在调用线程，微秒级），不触发重画。
 * 面板常驻一句"进成片"的说明（`cam_tone_note`），不许静默。
 *
 * 2026-11-05（R2 残影）：`ECHO` 按 Glow/TONE 同一先例进白名单——scene layer，录制中改会改
 * 接下来几帧的成片；`EchoProvider.setEchoParams` 不触发重画 ⇒ 不产生重复帧、也不重复累积
 * （同一张 OES 帧被累积两次 = 拖影凭空多叠一层）。面板常驻"进成片"说明，不许静默。
 */
internal val RECORDING_EDITABLE_PILLS =
    setOf(
        PillKey.ISO, PillKey.EV, PillKey.WB, PillKey.ZOOM, PillKey.FOCUS,
        PillKey.MONITOR, PillKey.GLOW, PillKey.TONE, PillKey.ECHO
    )

/** 录制中该弹窗是否可调（非录制态一律可调，含调用方尚未拿到能力时的初始化阶段） */
internal fun pillEditableDuringRecording(key: PillKey): Boolean = key in RECORDING_EDITABLE_PILLS

/**
 * `PillKey` → 锚点写入方 登记表（审查 S2-2：把 §69「浮层甩到屏幕原点」这一族从结构上封死）。
 *
 * 每颗就近浮层都必须锚在**触发它的那颗控件**上。B4 之后这条只有一处落点：
 * [com.wotagei.cam.ui.HudEntryItem] 统一给每颗条目挂 `ctx.anchorOf(entry)`，而 `CameraScreen` 造
 * 那份 ctx 时把 [pillAnchorReport] 贴上去，在布局期把窗口矩形回报进 `CameraScreen` 的 `pillAnchors`；
 * [PillHost] 取到的矩形为空时只能按 `IntRect.Zero` 弹到左上角。B1 之前的「蓝牙」就是这一族的原型：
 * 全工程只有读取方（这里）与触发点（`onBtClick`），没有写入方，面板于是永久钉在左上角而入口在右缘
 * ——这类洞 lint 不报、编译不报，只有真机点得到。
 *
 * **新增 PillKey 的同轮义务**（与 AGENTS「新增控件的同轮义务」同一条）：
 * ① 下面这张表加一行；② [HudEntry.pillKey] 补一条条目 → key 的映射（[com.wotagei.cam.ui.HudEntryItem]
 * 只认这张表，漏了就等于那颗控件永远不报锚点）；③ [PillHost] 的 when 补内容宿主（穷尽性已强制）。
 * 忘了 ① 或 ② 都由 `PillAnchorRegistryTest` 判失败：表必须逐个 key 覆盖 [PillKey.values()]、
 * 写入方不许空串，且每个 key 都必须能在 [com.wotagei.cam.core.CamPill] / [com.wotagei.cam.core.HudItem]
 * 的条目里找到归属。
 *
 * 「编辑控件」页不在这张表里：那页不弹就近浮层，`ctx.anchorOf` 那一路被改写成**条目矩形回报**
 * （落点格位与 ghost 半径用它），页里 ghost 那份显式传空链，避免同一个 key 被 ghost 覆写。
 *
 * 表里 `→ design.WotaChip(...)` 那几行说的是"由哪件控件画"，**档位在 [com.wotagei.cam.ui.chipTierFor]
 * 一处裁决**（#70 B）：只有两枚竖 Dock 里的"控件胶囊"改走 `design.WotaDockChip` 紧凑档，
 * 底栏那颗镜头、顶栏两段、右下读数块一律还是 `design.WotaChip` 全局档——后两处的宽度账分别
 * 是 `DockSlotSpace` 与 `hudPerRowFor` 的输入，收窄会连带改掉 #71 的算式起点。
 */
val pillAnchorWriters: Map<PillKey, String> = mapOf(
    PillKey.SIZE to "HudLayer.HudEntryItem(SIZE) ← CameraScreen.ctx.anchorOf，宿主是可拖动的顶栏胶囊组",
    PillKey.STORAGE to "HudLayer.HudEntryItem(STORAGE) ← CameraScreen.ctx.anchorOf，宿主是顶栏胶囊组容量段",
    PillKey.LENS to "HudLayer.HudEntryItem(LENS) ← CameraScreen.ctx.anchorOf，宿主是底栏 Dock 那颗（六项第 7 条从顶栏搬来）",
    PillKey.ZOOM to "HudLayer.HudEntryItem(ZOOM)：右竖 Dock 那颗为主，HudReadoutZone 里的变焦读数在那颗被关掉或被挪出可见集时顶上（裁决在 CameraScreen 的 anchorOf）",
    PillKey.FOCUS to "HudLayer.HudEntryItem(FOCUS) ← 任意竖 Dock / 顶栏 / 底栏，条目被挪到哪枚就锚在哪枚",
    PillKey.STAB to "HudLayer.HudEntryItem(STAB) ← 同上，位置由 hud_layout 的条目归属决定",
    PillKey.BT to "HudLayer.HudEntryItem(BT) → widget.AudioChip(modifier)，批 2 起这颗是「音频」chip（键名 BT 沿用：原蓝牙位，位掩码按 bit 持久化不许改名）",
    PillKey.REFLINE to "HudLayer.HudEntryItem(REFLINE) → design.WotaIconButton(modifier)",
    PillKey.DENOISE to "HudLayer.HudEntryItem(DENOISE) → design.TierChip(modifier)，默认落底栏 Dock 左侧",
    PillKey.GLOW to "HudLayer.HudEntryItem(GLOW) → design.TierChip(modifier)，默认落左竖 Dock 第 5 组",
    PillKey.TONE to "HudLayer.HudEntryItem(TONE) → design.TierChip(modifier)，默认落左竖 Dock 第 6 组（显隐位默认关）",
    PillKey.ECHO to "HudLayer.HudEntryItem(ECHO) → HudBottomBandEntry → design.TierChip(modifier)，默认落底栏 Dock 左侧伴随条目（Row 最左，显隐位默认关）",
    PillKey.MONITOR to "HudLayer.HudEntryItem(MONITOR) → design.WotaChip(modifier)",
    PillKey.FLASH to "HudLayer.HudEntryItem(FLASH) → design.WotaIconButton(modifier)",
    PillKey.SHUTTER to "HudLayer.HudEntryItem(HudItem.SHUTTER) → design.WotaChip(modifier)",
    PillKey.ISO to "HudLayer.HudEntryItem(HudItem.ISO) → design.WotaChip(modifier)",
    PillKey.EV to "HudLayer.HudEntryItem(HudItem.EV) → design.WotaChip(modifier)",
    PillKey.WB to "HudLayer.HudEntryItem(HudItem.WB) → design.WotaChip(modifier)",
    PillKey.FPS to "HudLayer.HudEntryItem(HudItem.FPS) → design.WotaChip(modifier)",
    PillKey.BITRATE to "CameraScreen.BOTTOM 带 BITRATE chip（HudZoneBox 之后的 WotaChip + pillAnchorReport）→ 10-01 布局批：码率移出 READOUT 网格、Dock 左侧固定读数"
)

/**
 * 就近胶囊的内容宿主。
 *
 * 档位、范围、能力开关一律现取自 [LensSlot.ability]，并复用参数抽屉那批构造工具
 * （`shutterItems` / `buildVideoSizeTable` / `pickFpsRange`），这样不会出现
 * 「抽屉里能选、胶囊里选不到」的分裂。
 */
@Composable
@Suppress("LongParameterList")
fun PillHost(
    key: PillKey,
    anchor: IntRect,
    params: WotaParams,
    slot: LensSlot?,
    recording: Boolean,
    gpuMode: Boolean,
    onClose: () -> Unit,
    /**
     * 滑杆「松手回执」（R4/用户反馈第 1 条）：拖动中每拍只写总线，松手这一刻让调用方落盘。
     * 无默认值必传（与锚点同一条纪律）：漏挂 = 有滑杆拖完被 force-stop 丢值，编译期就该挡。
     */
    onPersist: () -> Unit,
    onUnsupported: () -> Unit,
    onFocusCenter: () -> Unit,
    /**
     * 对焦锁定态与切换回执（用户反馈第 2 条，副控制入口）。两个都无默认值必传——
     * 与锚点同一条纪律：漏挂 = 胶囊里的「锁定对焦」变假开关，编译期就该挡。
     */
    focusLocked: Boolean,
    onToggleFocusLock: () -> Unit,
    onPickLens: (LensSlot) -> Unit,
    freeMb: Long,
    bt: com.wotagei.cam.bt.BtSpeakerController,
    capture: com.wotagei.cam.record.PlaybackCaptureController,
    onEnableCapture: () -> Unit,
    /**
     * 本机 HAL **声明的 NOISE_REDUCTION 模式集合**（画面降噪 HAL 两档的可用性判据）。
     *
     * 传集合而不是布尔：两档要**逐档**判——只声明了 HIGH_QUALITY 的机型上，"HAL 快速"能点但
     * 下发时会被 `RequestApplier` 拦掉（未声明的模式不发），界面就成了"点了、亮着、什么也没发生"
     * （2026-10-26 修正，判据与下发门从同一个集合来）。
     */
    halNoiseReductionModes: Set<Int>,
    /** 监看叠加（斑马纹 / 峰值对焦）当前是否开着：开着时 GPU 双边不生效，面板要如实说明 */
    monitorEffectOn: Boolean,
    /**
     * 取景器**等比区**的实测尺寸（px，= 上屏 RT 的分母）。
     *
     * 与 [anchor] / [glowStatusProvider] 同一条纪律：**无默认值必传**。给默认值的话，画幅弹窗里
     * 「预览分辨率」那一段会永远拿不到分母 ⇒ 每档都被判不可用（或更糟：静默按窗口尺寸算）。
     * 返回 null = 还没量到（首帧前），此时非原片档灰显。
     */
    previewContentSize: () -> Pair<Int, Int>?,
    /**
     * Glow 运行期状态（Glow 胶囊的状态行：分档/停用/夹取/DIRECT）。
     *
     * **无默认值必传**（与锚点同一条纪律）：漏挂 = 状态行静默消失，而"自动变化必须可见"是
     * 24 §〇.1-4 的验收口径。DIRECT 下同样要传（`DirectSink` 也实现 [com.wotagei.cam.camera.GlowProvider]，
     * 回答 available=false，状态行照旧能打出"需切到使用 GPU"）。
     */
    glowStatusProvider: () -> GlowStatus?,
    /**
     * 残影运行期状态（R2，2026-11-05）。**无默认值必传**（与 [glowStatusProvider] 同一条纪律）：
     * 漏挂 = 停用/DIRECT 的状态行静默消失。DIRECT 下同样要传（`DirectSink` 也实现
     * [com.wotagei.cam.camera.EchoProvider]，回答 available=false）。
     */
    echoStatusProvider: () -> com.wotagei.cam.core.EchoStatus?
) {
    val ability = slot?.ability
    // A4 录制中矩阵：所有弹窗都能开，只有白名单内的可调；其余控件禁用 + 顶部只读提示。
    val editable = !recording || pillEditableDuringRecording(key)
    when (key) {
        PillKey.SIZE -> SizePill(
            anchor, params, ability, editable, gpuMode, previewContentSize,
            onClose, onUnsupported, onPersist
        )
        PillKey.FPS -> FpsPill(anchor, params, ability, editable, onClose, onUnsupported, onPersist)
        PillKey.SHUTTER -> ShutterPill(anchor, params, ability, editable, onClose, onPersist)
        PillKey.ISO -> IsoPill(anchor, params, ability, editable, onClose, onPersist)
        PillKey.EV -> EvPill(anchor, params, ability, editable, onClose, onPersist)
        PillKey.WB -> WbPill(anchor, params, ability, editable, onClose, onUnsupported, onPersist)
        PillKey.ZOOM -> ZoomPill(anchor, params, editable, onClose, onPersist)
        PillKey.FOCUS -> FocusPill(
            anchor = anchor,
            params = params,
            ability = ability,
            editable = editable,
            recording = recording,
            focusLocked = focusLocked,
            onToggleFocusLock = onToggleFocusLock,
            onClose = onClose,
            onUnsupported = onUnsupported,
            onFocusCenter = onFocusCenter,
            onPersist = onPersist
        )
        PillKey.BITRATE -> BitratePill(anchor, params, editable, onClose)
        PillKey.LENS -> LensPill(anchor, slot, editable, onClose, onPickLens)
        PillKey.REFLINE -> RefLinePill(anchor, params, editable, onClose)
        PillKey.MONITOR -> MonitorPill(anchor, params, gpuMode, editable, onClose, onPersist)
        PillKey.FLASH -> FlashPill(anchor, params, ability, editable, onClose, onUnsupported)
        PillKey.STAB -> StabPill(anchor, params, ability, editable, onClose, onUnsupported)
        PillKey.STORAGE -> StoragePill(anchor, params, freeMb, editable, onClose)
        PillKey.DENOISE -> DenoisePill(
            anchor, params, editable, gpuMode, halNoiseReductionModes, monitorEffectOn,
            onClose, onPersist
        )
        PillKey.GLOW -> GlowPill(
            anchor, params, editable, gpuMode, glowStatusProvider, onClose, onPersist
        )
        PillKey.TONE -> TonePill(anchor, params, editable, gpuMode, onClose, onPersist)
        PillKey.ECHO -> EchoPill(
            anchor, params, editable, gpuMode, echoStatusProvider, onClose, onPersist
        )
        PillKey.BT -> {
            // 音源双开定版（2026-10-07）：环境音开关的真源是 params.audioEnabled（会话内生效，
            // 下次起录按它落音轨），与内录开关（controller 态）互相独立
            val ambientEnabled by params.audioEnabled.observed()
            AudioPill(
                anchor, capture, editable, onEnableCapture, bt, onClose,
                ambientEnabled = ambientEnabled,
                onToggleAmbient = { params.audioEnabled.value = !params.audioEnabled.value }
            )
        }
    }
}

/** AE 模式行：曝光三件套共用，手动档只在真的能手动时才给选；[enabled] 供录制中只读弹窗整行禁用 */
@Composable
private fun AeModeRow(params: WotaParams, ability: CameraAbility?, enabled: Boolean = true) {
    val aeMode by params.aeMode.observed()
    val fps by params.fps.observed()
    val names = AeMode.values().map { stringResource(aeLabelRes(it)) }
    // 画布 58/32/34：曝光模式三档 = 三列等宽玻璃按钮（自动/手动/锁定 AE/AF），
    // 手动档准入仍按帧率动态判可用（manualExposurePossibleAt）；点击仍只写 aeMode。
    Text(
        text = stringResource(R.string.cam_p_ae),
        style = WotaType.label,
        color = WotaColor.textMid,
        maxLines = 1
    )
    val options = AeMode.values().mapIndexed { i, m ->
        // Y04：手动档准入是**帧率相关**的——设备最短曝光长于一帧周期（如 20ms @60fps）时
        // 这个手动组合没有合法解（clampShutterNs 与曝光纠偏会夹出越界请求），必须灰显。
        // 判据与 applyModeGates 同源（manualExposurePossibleAt），不在这里另写一份帧周期算式。
        PillOption(m.ordinal, names[i], m != AeMode.MANUAL || ability?.manualExposurePossibleAt(fps.value) == true)
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { opt ->
            WideChoiceButton(
                label = opt.label,
                selected = opt.value == aeMode.ordinal,
                enabled = enabled && opt.enabled,
                onClick = { params.aeMode.value = AeMode.values()[opt.value] },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SizePill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    gpuMode: Boolean,
    previewContentSize: () -> Pair<Int, Int>?,
    onClose: () -> Unit,
    onUnsupported: () -> Unit,
    onPersist: () -> Unit
) {
    val size by params.size.observed()
    val fps by params.fps.observed()
    // 全屏档（10-01 指令）的机型无关推导依据：当前窗口的屏幕比例（运行时读，不写死任何机型）；
    // 比例变了（转屏）要重建表——键里带上这两个 dp 值
    val cfg = LocalConfiguration.current
    val screenAspect = remember(cfg.screenWidthDp, cfg.screenHeightDp) {
        screenAspectOf(cfg.screenWidthDp, cfg.screenHeightDp)
    }
    val table = remember(ability, screenAspect) { ability?.let { buildVideoSizeTable(it, screenAspect = screenAspect) } }
    val options = table?.options.orEmpty()
    val selected = options.indexOfFirst { sizeCloseTo(it.size, size) }
    val bounds = ability?.videoBounds()
    val rangeNote = if (bounds?.first != null && bounds.second != null) {
        stringResource(R.string.cam_size_range, sizeText(bounds.first!!), sizeText(bounds.second!!))
    } else {
        null
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_size),
        valueText = sizeText(size),
        maxWidth = 304.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        if (options.isEmpty()) Note(R.string.unsupported_by_device, WotaColor.warn)
        // 画布 79/80：分辨率 2 列等宽玻璃按钮（长名 4160x3120 4:3 也按两列等分，不再参差）
        Text(
            text = stringResource(R.string.cam_p_size),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val sizeOptions = options.mapIndexed { i, o -> PillOption(i, sizeText(o.size), o.supported) }
        sizeOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == selected,
                        enabled = editable && opt.enabled,
                        onClick = {
                            val target = options.getOrNull(opt.value)
                            when {
                                target == null || !target.supported -> onUnsupported()
                                else -> {
                                    params.requestSize(target.size)
                                    onClose()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // 分辨率与帧率是同一件事的两半（换分辨率后帧率档可能失效），放一个弹窗里免得来回点
        FpsChoices(
            ability = ability,
            size = size,
            selected = fps.value,
            enabled = editable,
            label = stringResource(R.string.cam_p_fps),
            onPick = { opt ->
                if (!opt.enabled) onUnsupported()
                else {
                    // 换档必须**按目标档重查**精确性（与 FpsPill 同一支口径）：裸 copy(value=)
                    // 会沿用旧档的 exact——"有原生 [25,25] 但无 [24,24]"的机型从 ※24 切到 25
                    // 会把 exact=false 带过去，arcConvertNow() 误把原生 25 当 ※ 档抽帧
                    //（白抽帧 + HUD 假 ※）
                    // 口径与 fpsOptions / 引擎下发同源（decideFps）：50/60 在只进高速表的机型上
                    // 仍是可用档（标 ※），而"下发哪个区间"由那一支统一决定，不再各猜一次
                    val pick = ability?.decideFps(size, opt.value)?.pick
                    params.setFps(
                        pick
                            ?.let { ParamState(opt.value, it.lo..it.hi, enabled = true, exact = it.exact) }
                            ?: fps.copy(value = opt.value, enabled = false, exact = false)
                    )
                }
            }
        )
        rangeNote?.let { NoteText(it) }

        // ---- 预览分辨率（上屏档，2026-10-27；24 §2.4）：只改窗口 pass 的离屏 RT 尺寸。
        // DIRECT 没有 GL 上屏 pass ⇒ 整段不显示（不摆灰选项骗点）。
        if (gpuMode) {
            val displayScale by params.displayScale.observed()
            val content = previewContentSize()
            val previewOptions = DisplayScale.ALL.map { s ->
                // 「原片」永远可用（它就是回退档）；其余档要等比区 ÷ divisor 两维都 ≥128px。
                // 判定与引擎共用 resolveDisplayRtOrNull —— 灰显的档引擎也判不可用，
                // 两处不会一个说能点、一个悄悄按原片跑
                val ok = s == DisplayScale.ORIG ||
                    (content != null &&
                        resolveDisplayRtOrNull(content.first, content.second, s.divisor) != null)
                PillOption(
                    s.divisor,
                    if (s == DisplayScale.ORIG) stringResource(R.string.cam_display_scale_orig)
                    else s.divisor.toString(),
                    ok
                )
            }
            Text(
                text = stringResource(R.string.cam_display_scale),
                style = WotaType.label,
                color = WotaColor.textMid,
                maxLines = 1
            )
            // 画布 79/80：预览档 5 列等宽按钮（原片/2/4/8/16）
            previewOptions.chunked(5).forEach { rowOptions ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowOptions.forEach { opt ->
                        WideChoiceButton(
                            label = opt.label,
                            selected = opt.value == displayScale.divisor,
                            enabled = editable && opt.enabled,
                            onClick = {
                                params.displayScale.value = DisplayScale.fromDivisor(opt.value)
                                onPersist()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(5 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            // 状态行：原片 / 「当前：4（上屏 W×H）」/ 窗口太小不可用
            val rt = content?.let { resolveDisplayRtOrNull(it.first, it.second, displayScale.divisor) }
            if (displayScale == DisplayScale.ORIG) {
                NoteText(stringResource(R.string.cam_display_scale_current))
            } else if (rt != null) {
                NoteText(
                    stringResource(
                        R.string.cam_display_scale_current_rt,
                        displayScale.divisor, rt.first, rt.second
                    )
                )
            } else {
                NoteText(stringResource(R.string.cam_display_scale_too_small))
            }
            NoteText(stringResource(R.string.cam_display_scale_note))
        }
    }
}

@Composable
private fun FpsPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onUnsupported: () -> Unit,
    onPersist: () -> Unit
) {
    val app = LocalContext.current
    val settingsPrefs = remember(app) { WotaSettings.of(app) }
    val size by params.size.observed()
    val fps by params.fps.observed()
    val deadband by params.arcMergeDeadband.observed()
    // 强制 24/25fps 在无原生精确档（※ 档）设备上的录制期转换模式（2026-10-03 定版）：
    // MEND=抽帧+取大补弧（弧连续）/ DROP=仅抽帧（弧在抽帧点断，用户自选）。有精确档时不显示。
    val convertActive = fps.value in WotaTiers.REQUIRED_FPS && !fps.exact
    var convertMode by remember(settingsPrefs) {
        mutableStateOf(WotaSettings.arcConvertMode(settingsPrefs))
    }
    var mergeMode by remember(settingsPrefs) {
        mutableStateOf(WotaSettings.arcMergeMode(settingsPrefs))
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_fps),
        valueText = fps.value.toString(),
        maxWidth = 296.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        FpsChoices(
            ability = ability,
            size = size,
            selected = fps.value,
            enabled = editable,
            onPick = { opt ->
                if (!opt.enabled) {
                    onUnsupported()
                } else {
                    // 换档必须**按目标档重查**精确性：copy(value=) 会沿用旧档的 exact——
                    // "有原生 [25,25] 但无 [24,24]"的机型从 ※24 切到 25 会把 exact=false 带过去，
                    // 转换误激活（白抽帧）+ 假 ※。口径与 fpsOptions / 引擎下发同源（decideFps）
                    val pick = ability?.decideFps(size, opt.value)?.pick
                    params.setFps(
                        pick
                            ?.let { ParamState(opt.value, it.lo..it.hi, enabled = true, exact = it.exact) }
                            ?: fps.copy(value = opt.value, enabled = false, exact = false)
                    )
                    // 选定 ※ 档（24/25 无精确档）即预告转换：DIRECT 渲染没有 GL 编码支路、
                    // 无法拒帧，当场切 GPU（会话重建立即可见），录制按下时的守卫只作后备
                    if (opt.value in WotaTiers.REQUIRED_FPS && params.fps.value.exact == false &&
                        params.renderMode.value == RenderMode.DIRECT
                    ) {
                        params.renderMode.value = RenderMode.GPU
                    }
                    onClose()
                }
            }
        )
        if (convertActive) {
            Text(
                stringResource(R.string.cam_fps_convert_title),
                style = MaterialTheme.typography.labelSmall,
                color = WotaColor.textMid,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArcConvertMode.entries.forEach { mode ->
                    WotaChip(
                        label = stringResource(
                            if (mode == ArcConvertMode.MEND) R.string.cam_fps_convert_mend
                            else R.string.cam_fps_convert_drop
                        ),
                        selected = convertMode == mode,
                        // 录制中只读（与档位选择同一把总闸）
                        enabled = editable,
                        onClick = {
                            convertMode = mode
                            WotaSettings.setArcConvertMode(settingsPrefs, mode)
                        },
                        // fill = false：与 PillChoices 同一条紧凑化裁决，不把弹窗撑到最大宽
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Text(
                stringResource(
                    if (convertMode == ArcConvertMode.MEND) R.string.cam_fps_convert_mend_note
                    else R.string.cam_fps_convert_drop_note
                ),
                style = MaterialTheme.typography.labelSmall,
                color = WotaColor.textMid,
                // 与 NoteText 同一条封宽账：说明句在 220dp 内折行，不顶宽弹窗
                modifier = Modifier.padding(top = 4.dp).widthIn(max = 220.dp)
            )
            if (convertMode == ArcConvertMode.MEND) {
                Text(
                    stringResource(R.string.cam_fps_merge_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = WotaColor.textMid,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArcMergeMode.entries.forEach { mode ->
                        WotaChip(
                            label = stringResource(
                                when (mode) {
                                    ArcMergeMode.SELECT -> R.string.cam_fps_merge_select
                                    ArcMergeMode.MAX -> R.string.cam_fps_merge_max
                                }
                            ),
                            selected = mergeMode == mode,
                            enabled = editable,
                            onClick = {
                                mergeMode = mode
                                WotaSettings.setArcMergeMode(settingsPrefs, mode)
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                Text(
                    stringResource(R.string.cam_fps_merge_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = WotaColor.textMid,
                    modifier = Modifier.padding(top = 4.dp).widthIn(max = 220.dp)
                )
            }
            // 并入门槛（补弧差分死区 D，0..32，默认 12）：只在抽帧补弧真正生效时有意义，所以挂这一栏下面。
            // 写入必须走 params.setArcMergeDeadband——直接改 `.value` 不同步发布 ArcMergeDeadband 快照，
            // 引擎/离线修复读到的还是旧值（本条的守卫见 ArcMergeDeadbandUiWiringTest）。
            PillSlider(
                value = deadband.toFloat(),
                lo = ArcMergeDeadband.MIN.toFloat(),
                hi = ArcMergeDeadband.MAX.toFloat(),
                step = 1f,
                // 录制中与档位/转换模式同一把总闸（FPS 不在录制可调白名单里）；Max 死区恒 0
                enabled = editable && mergeMode == ArcMergeMode.SELECT,
                label = stringResource(R.string.cam_fps_deadband),
                onValueChange = { params.setArcMergeDeadband(it.roundToInt()) },
                format = { "${it.roundToInt()}" },
                onValueChangeFinished = onPersist,
                // 整数域（0..32 逐格），没有可关的吸附
                snapKey = null,
                ladder = deadbandLadder()
            )
            NoteText(
                stringResource(
                    if (mergeMode == ArcMergeMode.MAX) R.string.cam_fps_merge_note
                    else R.string.cam_fps_deadband_note
                )
            )
        }
    }
}

/** 帧率档：与抽屉同一套求交逻辑，`※` 表示本机只能给近似值 */
@Composable
private fun fpsOptions(ability: CameraAbility?, size: Size): List<PillOption> {
    // 可用性与「※」都走 [CameraAbility.decideFps]——与引擎下发、总线落档同一个出口。
    // （2026-10-26：判据曾散成"当前会话模态 / 并集 / 按 fps 阈值猜表"三份，结果界面说可选、
    //  请求里发的却是机器没声明过的 [50,50]）
    val approx = stringResource(R.string.approx_mark)
    return WotaTiers.FPS.map { tier ->
        val d = ability?.decideFps(size, tier)
        PillOption(tier, "$tier" + if (d != null && !d.pick.exact) approx else "", d != null)
    }
}

/**
 * 本机只有 30fps 可用的判据（2026-12-07 plan36）：24/25 都没有任何范围覆盖、30 可用。
 * 这种设备不再展示 `24※/25※` 采集档，改为明确提示走 1/30s+30fps 后用播放器抽帧。
 */
private fun onlyThirtyFps(ability: CameraAbility?, size: Size): Boolean {
    val a = ability ?: return false
    return onlyThirtyFpsAvailable(
        has30 = a.decideFps(size, 30) != null,
        has24 = a.decideFps(size, 24) != null,
        has25 = a.decideFps(size, 25) != null
    )
}

@Composable
private fun FpsChoices(
    ability: CameraAbility?,
    size: Size,
    selected: Int,
    enabled: Boolean,
    onPick: (PillOption) -> Unit,
    label: String? = null
) {
    val only30 = onlyThirtyFps(ability, size)
    val options = fpsOptions(ability, size).filter {
        !(only30 && it.value in WotaTiers.REQUIRED_FPS)
    }
    if (label != null) {
        Text(
            text = label,
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
    }
    // 画布 79/80：帧率档等宽 3 列玻璃按钮（保持 options 可用性与 onPick 原回调）
    options.chunked(3).forEach { rowOptions ->
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rowOptions.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == selected,
                    enabled = enabled && opt.enabled,
                    onClick = { onPick(opt) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (only30) NoteText(stringResource(R.string.cam_fps_only30_note))
}

@Composable
private fun ShutterPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val aeMode by params.aeMode.observed()
    val shutter by params.shutter.observed()
    val size by params.size.observed()
    val fps by params.fps.observed()
    val currentText = if (aeMode == AeMode.MANUAL) {
        shutterText(shutter.value.toLong())
    } else {
        stringResource(aeLabelRes(aeMode))
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_shutter),
        valueText = currentText,
        maxWidth = 272.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        // 快门不在录制中可调白名单（A4）：能开窗看档位，但控件全部禁用
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // Y04：设备最短曝光长于一帧周期时「曝光范围 ∩ 帧周期」交集为空（如 20ms @60fps）——
        // 手动档已由 WotaParams.applyModeGates 回弹 AUTO、档位梯整排不可选。回弹必须可见：
        // 把原因写在这个弹窗里，别让用户对着整排灰档猜。
        if (!shutter.enabled) Note(R.string.cam_shutter_manual_no_room, WotaColor.warn)
        AeModeRow(params, ability, enabled = editable)
        if (aeMode == AeMode.MANUAL) {
            // 档位可选性吃**帧率档位**（2026-10-04 r11/r10 口径）：下发帧周期与快门钳制都按档位
            // （可变范围 [24,30] 选 24 时 41.67ms 在合法域内、HAL 放到 24fps），选档域与下发同源；
            // 旧口径用 pick.hi=30 会把 1/24 灰显——那是 r10 之前"帧周期按 hi 钳"语义的产物。
            // 取不到（该档 fps 不可用）时退回用户档位，与 WotaParams.applyExposure 的退回一致。
            // 帧周期上界 = **目标档位**（与引擎钳制/曝光计划同一条线）：可变高速档的下界
            // （[30,120] 的 30）低于目标 50，用它会把 1/30 放进梯子里——那是 50fps 装不下的死档
            val fpsHi = ability?.decideFps(size, fps.value)
                ?.let { maxOf(it.pick.lo, fps.value) } ?: fps.value
            // 2026-10-17 需求：快门 7 档快捷 chip 删除，档位改由刻度滑杆承担。
            // 梯只收 supported 档（被设备否决的档消失而不是灰 chip）；标签仍来自 shutterItems，
            // 所以强制档 1/24、1/25 的 ※ 保留。
            val items = shutterItems(ability?.exposureNs, fpsHi, stringResource(R.string.approx_mark))
                .filter { it.supported }
            val lo = shutter.range?.start?.toLong()
            val hi = shutter.range?.endInclusive?.toLong()
            if (lo != null && hi != null && hi > lo) {
                val ladder = shutterLadder(items.map { it.value.toFloat() }, lo.toFloat(), hi.toFloat())
                // ns 值经 Float 往返会丢低位精度（41,666,666 → 41,666,664），写回/查标签都用
                // 梯值反查原始档，避免强制档判据（isRequiredShutterNs）与 ※ 标签一起失效。
                val byTierFloat = items.associateBy { it.value.toFloat() }
                PillSlider(
                    value = shutter.value.toFloat(),
                    lo = lo.toFloat(),
                    hi = hi.toFloat(),
                    step = 1000f,
                    onValueChange = { tick ->
                        val exactNs = byTierFloat[tick]?.value?.toLong() ?: tick.toLong()
                        params.shutter.value = shutter.copy(value = exactNs)
                    },
                    format = { tick -> byTierFloat[tick]?.label ?: shutterText(tick.toLong()) },
                    enabled = editable,
                    onValueChangeFinished = onPersist,
                    snapKey = SliderKey.SHUTTER,
                    ladder = ladder
                )
            }
            // 等号档曝光纠偏（2026-11-01 用户定版，docs/plan/31）：只在强制档 1/24、1/25 露出。
            // 自动 = 实测 Δ 超过 5% 死区才按 Δ+安全系数纠偏，否则保持满窗（默认开）；关 = 手动滑杆。微调只动发送侧
            // SENSOR_EXPOSURE_TIME：AE 档（上方 AeModeRow）与帧周期都不受影响。
            if (WotaTiers.isRequiredShutterNs(shutter.value)) {
                val corrAuto by params.exposureCorrectionAuto.observed()
                val corrManualNs by params.exposureCorrectionManualNs.observed()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = editable) {
                            params.exposureCorrectionAuto.value = !corrAuto
                            onPersist()
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.cam_shutter_correction_auto),
                        style = WotaType.caption,
                        color = WotaColor.textMid
                    )
                    WotaSwitch(
                        checked = corrAuto,
                        // Y03：与同一弹窗的滑杆/AE 行共用 editable 门禁——只读态（录制中）下
                        // 该开关既不能点（enabled），回执也不许写总线/落盘（走 null 不接线）。
                        onCheckedChange = if (editable) {
                            { on: Boolean ->
                                params.exposureCorrectionAuto.value = on
                                onPersist()
                            }
                        } else null,
                        enabled = editable
                    )
                }
                NoteText(stringResource(R.string.cam_shutter_correction_auto_hint))
                if (!corrAuto) {
                    Text(
                        text = stringResource(R.string.cam_shutter_correction_manual),
                        style = WotaType.caption,
                        color = WotaColor.textMid
                    )
                    // 半毫秒步进是产品语义（恒定刻度梯，不进吸附设置页）：snapKey=null ⇒ 恒走刻度；
                    // 0.5 的整倍数在 Float 里精确表示，ns 值经 /1e6 往返不丢刻度。
                    PillSlider(
                        value = corrManualNs / 1_000_000f,
                        lo = ExposureCorrection.MANUAL_MIN_NS / 1_000_000f,
                        hi = ExposureCorrection.MANUAL_MAX_NS / 1_000_000f,
                        onValueChange = { ms ->
                            params.exposureCorrectionManualNs.value =
                                (ms * 2).roundToInt() * ExposureCorrection.MANUAL_STEP_NS
                        },
                        snapKey = null,
                        ladder = (0..16).map { it * 0.5f },
                        format = { ms -> "%.1f ms".format(ms) },
                        enabled = editable,
                        onValueChangeFinished = onPersist
                    )
                }
            }
        } else {
            Note(R.string.cam_manual_exposure_only, WotaColor.warn)
        }
    }
}

@Composable
private fun IsoPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val aeMode by params.aeMode.observed()
    val iso by params.iso.observed()
    val lo = iso.range?.start ?: 0
    val hi = iso.range?.endInclusive ?: 0
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_iso),
        valueText = iso.value.toString(),
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        AeModeRow(params, ability, enabled = editable)
        if (hi > lo) {
            PillSlider(
                value = iso.value.toFloat(),
                lo = lo.toFloat(),
                hi = hi.toFloat(),
                step = 1f,
                enabled = editable && aeMode == AeMode.MANUAL,
                onValueChange = { params.iso.value = iso.copy(value = it.roundToInt()) },
                format = { "${it.roundToInt()}" },
                onValueChangeFinished = onPersist,
                snapKey = SliderKey.ISO,
                ladder = isoLadder(lo, hi)
            )
        } else {
            Note(R.string.unsupported_by_device, WotaColor.warn)
        }
    }
}

@Composable
private fun EvPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val aeMode by params.aeMode.observed()
    val ev by params.ev.observed()
    val evStep = ability?.evStep ?: 1f
    val lo = ev.range?.start ?: 0
    val hi = ev.range?.endInclusive ?: 0
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_ev),
        valueText = evText(ev.value, evStep),
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        AeModeRow(params, ability, enabled = editable)
        if (hi <= lo) {
            Note(R.string.unsupported_by_device, WotaColor.warn)
        } else if (aeMode == AeMode.MANUAL) {
            Note(R.string.cam_auto_exposure_only, WotaColor.warn)
        } else {
            PillSlider(
                value = ev.value.toFloat(),
                lo = lo.toFloat(),
                hi = hi.toFloat(),
                step = 1f,
                enabled = editable && aeMode != AeMode.MANUAL,
                onValueChange = { params.ev.value = ev.copy(value = it.roundToInt()) },
                format = { evText(it.roundToInt(), evStep) },
                onValueChangeFinished = onPersist,
                // EV 是整数域（每个整数一档），连续模式与梯等价，不提供开关
                snapKey = null,
                ladder = evLadder(lo, hi)
            )
        }
    }
}

@Composable
private fun WbPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onUnsupported: () -> Unit,
    onPersist: () -> Unit
) {
    val wbMode by params.wbMode.observed()
    val renderMode by params.renderMode.observed()
    val kelvin by params.kelvin.observed()
    val tint by params.tint.observed()
    val names = WbPreset.values().map { stringResource(wbLabelRes(it)) }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_wb),
        valueText = names.getOrElse(wbMode.ordinal) { "" },
        maxWidth = 280.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        // 白平衡属录制中可调白名单（A4）：预设行保持可选，否则手动组（色温/色调）不可达
        // 画布 36/37：9 档 3 列等宽玻璃按钮（自动/白炽灯/荧光灯…手动色温），保留 XML 门控与写入逻辑。
        val wbOptions = WbPreset.values().mapIndexed { i, p ->
            // 手动档的门控（2026-10-26 反馈 #6）：增益生效的契约前提是 HAL 声明了
            // TRANSFORM_MATRIX（见 CameraAbility.colorCorrectionModes）。没声明时手动档
            // 按"选了也不生效"处理——在场但禁用，点了给解释（与对焦/闪光胶囊同一手法）。
            // 预设档不受影响（走 AWB_MODE，另有 awbModes 门控）。
            val ok = when {
                p != WbPreset.MANUAL -> ability?.awbModes?.contains(p.awbMode) != false
                // ability 为 null（编辑器/枚举前）放行：门控真源在 WotaParams.applyWhiteBalance 的回弹。
                // 2026-10-28：HAL 不采纳增益、但 GPU 管线在 ⇒ 由画面算法兜底，手动档**可用**
                // （DIRECT 没有场景层，仍按不可用出）
                else -> ability == null ||
                    ability.manualWhiteBalancePossible() ||
                    renderMode == RenderMode.GPU
            }
            PillOption(p.ordinal, names[i], ok)
        }
        wbOptions.chunked(3).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == wbMode.ordinal,
                        enabled = editable && opt.enabled,
                        onClick = {
                            if (opt.enabled) params.wbMode.value = WbPreset.values()[opt.value]
                            else onUnsupported()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (wbMode == WbPreset.MANUAL) {
            // 运行时提示（2026-10-28 用户需求）：本机没声明手动白平衡增益支持时，手动档是靠
            // 画面算法落地的——必须讲在明处，否则用户会以为滑杆在改 HAL 的绝对色温。
            if (ability != null && !ability.manualWhiteBalancePossible() &&
                renderMode == RenderMode.GPU
            ) {
                Note(R.string.cam_wb_gl_fallback)
            }
            val kelvinLo = (kelvin.range?.start ?: WotaTiers.KELVIN_MIN)
            val kelvinHi = (kelvin.range?.endInclusive ?: WotaTiers.KELVIN_MAX)
            PillSlider(
                value = kelvin.value.toFloat(),
                lo = kelvinLo.toFloat(),
                hi = kelvinHi.toFloat(),
                step = 50f,
                enabled = editable,
                label = stringResource(R.string.cam_p_kelvin),
                onValueChange = { params.kelvin.value = kelvin.copy(value = it.roundToInt()) },
                format = { "${it.roundToInt()}K" },
                onValueChangeFinished = onPersist,
                snapKey = SliderKey.KELVIN,
                ladder = kelvinLadder(kelvinLo, kelvinHi)
            )
            val tintLo = (tint.range?.start ?: 0)
            val tintHi = (tint.range?.endInclusive ?: 0)
            PillSlider(
                value = tint.value.toFloat(),
                lo = tintLo.toFloat(),
                hi = tintHi.toFloat(),
                step = 1f,
                enabled = editable,
                label = stringResource(R.string.cam_p_tint),
                onValueChange = { params.tint.value = tint.copy(value = it.roundToInt()) },
                format = { String.format(Locale.US, "%+d", it.roundToInt()) },
                onValueChangeFinished = onPersist,
                snapKey = SliderKey.TINT,
                ladder = tintLadder(tintLo, tintHi)
            )
        }
    }
}

@Composable
private fun ZoomPill(
    anchor: IntRect,
    params: WotaParams,
    editable: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val zoom by params.zoom.observed()
    val lo = zoom.range?.start ?: 1f
    val hi = zoom.range?.endInclusive ?: 1f
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_zoom),
        valueText = fmtX(zoom.value),
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        // 2026-10-17 需求：变焦快捷倍率 chip 删除，档位全部由刻度滑杆承担
        if (hi > lo) {
            PillSlider(
                value = zoom.value,
                lo = lo,
                hi = hi,
                step = 0.1f,
                enabled = editable,
                onValueChange = { params.zoom.value = zoom.copy(value = it) },
                format = { fmtX(it) },
                onValueChangeFinished = onPersist,
                snapKey = SliderKey.ZOOM,
                ladder = zoomLadder(lo, hi)
            )
        } else {
            Note(R.string.unsupported_by_device, WotaColor.warn)
        }
    }
}

/** 画布 46/47 对焦与 50/51 闪光灯的 2 列等宽玻璃按钮（r8；由调用方 weight(1f) 填充整行）。 */
@Composable
private fun WideChoiceButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(WotaShape.chip)
    val adaptive = com.wotagei.cam.ui.design.LocalHudPopupAdaptive.current
    val bright = com.wotagei.cam.ui.design.LocalHudBright.current
    Box(
        modifier
            .heightIn(min = 34.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (selected) Color(0xFF2563EB) else if (adaptive) com.wotagei.cam.ui.design.HudAdaptive.fillColor(bright) else Color.White,
                tintAlpha = if (selected) 0.24f else if (adaptive) com.wotagei.cam.ui.design.HudAdaptive.fillAlpha(bright, 0.12f) else 0.05f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.85f else if (adaptive) com.wotagei.cam.ui.design.HudAdaptive.borderAlpha(bright, 0.11f) else 0.11f,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = WotaType.chip.copy(
                fontSize = if (label.length >= 6) 11.sp else 11.5.sp,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Medium else androidx.compose.ui.text.font.FontWeight.Normal,
            ),
            color = if (!enabled) WotaColor.textLo else Color.White.copy(alpha = if (selected) 0.96f else 0.84f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FocusPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    recording: Boolean,
    /** 对焦锁定态与切换回执（无默认值必传，见 [PillHost]） */
    focusLocked: Boolean,
    onToggleFocusLock: () -> Unit,
    onClose: () -> Unit,
    onUnsupported: () -> Unit,
    onFocusCenter: () -> Unit,
    onPersist: () -> Unit
) {
    val afMode by params.afMode.observed()
    val mf by params.manualFocusDiopter.observed()
    val names = AfMode.values().map { stringResource(afLabelRes(it)) }
    val lo = mf.range?.start ?: 0f
    val hi = mf.range?.endInclusive ?: 0f
    // 锁定以「单次自动对焦」（AF_MODE_AUTO）为载体：能力不含它的镜头锁不了——条目灰显 + 说明，
    // 不做假开关（R3a；引擎 engageFocusLock 侧还有第二道守卫）。ability 未就绪时按既有惯例
    // 给可用（与上面 AF 模式条的 `!= false` 同口径）。
    val autoFocusSupported = ability?.afModes?.contains(CaptureRequest.CONTROL_AF_MODE_AUTO) != false
    val lockUsable = afMode != AfMode.MANUAL && autoFocusSupported
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.pill_focus),
        valueText = names.getOrElse(afMode.ordinal) { "" },
        maxWidth = 272.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        // 画布 46/47：对焦模式分组标签 + 2×2 等宽玻璃按钮（不再内容宽小胶囊）
        Text(
            text = stringResource(R.string.cam_p_af),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val modeOptions = AfMode.values().mapIndexed { i, m ->
            PillOption(m.ordinal, names[i], ability?.afModes?.contains(m.cam2Mode) != false)
        }
        modeOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == afMode.ordinal,
                        enabled = editable && opt.enabled,
                        onClick = {
                            when {
                                !opt.enabled -> onUnsupported()
                                else -> {
                                    // 切换 AF 模式 = 隐式解锁（用户明确要求换策略，锁必须先让位；解除路径之三）
                                    if (params.focusLocked.value) params.focusLocked.value = false
                                    params.afMode.value = AfMode.values()[opt.value]
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (afMode == AfMode.MANUAL) {
            if (hi > lo) {
                PillSlider(
                    value = mf.value,
                    lo = lo,
                    hi = hi,
                    label = stringResource(R.string.cam_focus_diopter),
                    enabled = editable,
                    onValueChange = { params.manualFocusDiopter.value = mf.copy(value = it) },
                    format = { String.format(Locale.US, "%.2fD", it) },
                    onValueChangeFinished = onPersist,
                    snapKey = SliderKey.DIOPTER,
                    ladder = diopterLadder(lo, hi)
                )
            } else {
                // 定焦镜头（前摄常见）落到手动档是核心的兜底；说清楚"没有可调对焦距离"，
                // 而不是泛泛一句「本机不支持」——用户分不清是在说 AF 模式还是滑杆（真机前摄截图核对）
                Note(R.string.cam_af_fixed_focus)
            }
        }
        // 画布 46/47：快捷分组标签 + 两枚等宽玻璃按钮（中心点按对焦 / 锁定对焦）。
        // 底部行两枚（用户反馈第 2 条）：中心点按对焦（合同不变）+ 锁定对焦/解除锁定（副控制，
        // 以最近点按处/中心对焦一次并保持；selected 反映锁态）。
        // A4：录制中未锁时锁定条目禁用（已锁则可点解除），其余对焦控件照常可用。
        Text(
            text = stringResource(R.string.cam_focus_quick),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val quickOptions = listOf(
            PillOption(0, stringResource(R.string.cam_tap_center)),
            PillOption(
                1,
                stringResource(if (focusLocked) R.string.cam_focus_unlock else R.string.cam_focus_lock),
                enabled = lockUsable && (!recording || focusLocked)
            )
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickOptions.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == 1 && focusLocked,
                    enabled = editable && opt.enabled,
                    onClick = {
                        when {
                            opt.value == 0 -> onFocusCenter()
                            !lockUsable -> onUnsupported()
                            else -> onToggleFocusLock()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        when {
            afMode == AfMode.MANUAL -> Note(R.string.cam_focus_manual_locked)
            !autoFocusSupported -> Note(R.string.cam_focus_lock_unsupported)
        }
        // 只在"本来锁得上、只是录制中被拦"时给这条；手动档/能力不支持已有更准确的说明（审查 P3）
        if (recording && !focusLocked && lockUsable) Note(R.string.cam_focus_lock_recording)
        Note(R.string.cam_tap_hint)
    }
}

@Composable
private fun BitratePill(anchor: IntRect, params: WotaParams, editable: Boolean, onClose: () -> Unit) {
    val bitrate by params.bitrate.observed()
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_bitrate),
        valueText = "${bitrate / 1_000_000} Mbps",
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 画布 40/41：码率标签 + 5 档 3 列等宽玻璃按钮（5/10/20/35/50 Mbps），20 档示例选中；
        // 点击仍写 params.bitrate 并关闭，只读走 editable 总闸。
        Text(
            text = stringResource(R.string.cam_p_bitrate),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val bitrateOptions = WotaTiers.BITRATES.map {
            PillOption(it / 1_000_000, "${it / 1_000_000} Mbps")
        }
        bitrateOptions.chunked(3).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == bitrate / 1_000_000,
                        enabled = editable,
                        onClick = {
                            params.bitrate.value = opt.value * 1_000_000
                            onClose()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 闪光灯：底栏那颗就是它的锚点，四种模式一次摊开，不再靠连点循环 */
@Composable
private fun FlashPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onUnsupported: () -> Unit
) {
    val flash by params.flash.observed()
    val names = Flash.values().map { stringResource(flashLabelRes(it)) }
    val available = ability?.flashAvailable == true
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_flash),
        valueText = names.getOrElse(flash.ordinal) { "" },
        maxWidth = 264.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        if (!available) Note(R.string.unsupported_by_device, WotaColor.warn)
        // 画布 50/51：四档 2×2 等宽玻璃按钮；点击仍写 flash 并关闭，能力/只读门禁原样。
        val flashOptions = Flash.values().mapIndexed { i, f -> PillOption(f.ordinal, names[i], available) }
        flashOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == flash.ordinal,
                        enabled = editable && opt.enabled,
                        onClick = {
                            if (!opt.enabled) {
                                onUnsupported()
                            } else {
                                params.flash.value = Flash.values()[opt.value]
                                onClose()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 参考线：11 种线型多选，位掩码即时写回总线，取景器跟着变；258dp 严丝合缝双段动作条 + 3×4 等宽矩阵 */
@Composable
private fun RefLinePill(anchor: IntRect, params: WotaParams, editable: Boolean, onClose: () -> Unit) {
    val mask by params.refLines.observed()
    val types = RefLineType.ALL
    val allSelected = mask == RefLineType.FULL_MASK
    val noneSelected = mask == 0
    val gridWidth = 258.dp
    val cellShape = RoundedCornerShape(8.dp)
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_refline_title),
        valueText = stringResource(R.string.cam_refline_count, RefLineType.typesOf(mask).size),
        maxWidth = 286.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 等宽双段快捷栏：左右外缘与标题行及下方 3 列矩阵 100% 视觉齐平，彻底消除偏左毛坯感
        Row(
            Modifier.width(gridWidth),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(stringResource(R.string.cam_refline_all), allSelected, RefLineType.FULL_MASK),
                Triple(stringResource(R.string.cam_refline_clear), false, 0)
            ).forEachIndexed { idx, (label, active, targetMask) ->
                val actionEnabled = editable && !(idx == 1 && noneSelected)
                Box(
                    Modifier
                        .weight(1f)
                        .height(30.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = cellShape,
                            tint = if (active) Color(0xFF2563EB) else Color(0xFF0A0D14),
                            tintAlpha = if (active) 0.36f else 0.34f,
                            borderColor = if (active) Color(0xFF60A5FA) else Color.White,
                            borderAlpha = if (active) 0.88f else if (actionEnabled) 0.16f else 0.08f
                        )
                        .clickable(enabled = actionEnabled) { params.refLines.value = targetMask },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = WotaType.chip.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        ),
                        color = if (!actionEnabled) Color(0xFF64748B)
                        else if (active) Color(0xFFDBEAFE)
                        else Color.White.copy(alpha = 0.88f),
                        maxLines = 1
                    )
                }
            }
        }
        // 3×4 等宽精密光学开关矩阵：与白平衡弹窗同一套视觉语言，四边严格对齐
        Column(
            Modifier.width(gridWidth),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            types.chunked(3).forEach { row ->
                Row(
                    Modifier.width(gridWidth),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { t ->
                        val checked = RefLineType.isOn(mask, t)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .wotaGlass(
                                    tier = WotaGlass.thin,
                                    shape = cellShape,
                                    tint = if (checked) Color(0xFF2563EB) else Color(0xFF0A0D14),
                                    tintAlpha = if (checked) 0.36f else 0.26f,
                                    borderColor = if (checked) Color(0xFF60A5FA) else Color.White,
                                    borderAlpha = if (checked) 0.90f else 0.13f
                                )
                                .clickable(enabled = editable) {
                                    params.refLines.value = RefLineType.toggle(mask, t)
                                }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (checked) Color(0xFF2563EB) else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (checked) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.25f),
                                        RoundedCornerShape(3.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (checked) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(9.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = t.label,
                                style = WotaType.chip.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (!editable) Color(0xFF64748B)
                                else if (checked) Color.White.copy(alpha = 0.98f)
                                else Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** 屏幕监看：效果互斥 + 斑马纹阈值/密度 + 峰值强度/颜色。DIRECT 下效果本来不生效，整组禁用要说得清 */
@Composable
private fun MonitorPill(
    anchor: IntRect,
    params: WotaParams,
    gpuMode: Boolean,
    editable: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val effect by params.frameEffect.observed()
    val zebraThreshold by params.zebraThreshold.observed()
    val zebraDensity by params.zebraDensity.observed()
    val peakingStrength by params.peakingStrength.observed()
    val peakingColor by params.peakingColor.observed()
    val effectNames = FrameEffect.values().map { stringResource(effectLabelRes(it)) }
    val colorNames = PeakingColor.values().map { stringResource(peakingColorLabelRes(it)) }
    val densityNames = listOf(
        stringResource(R.string.cam_zebra_d1),
        stringResource(R.string.cam_zebra_d2),
        stringResource(R.string.cam_zebra_d3)
    )
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_monitor_title),
        valueText = if (!gpuMode) stringResource(R.string.cam_monitor_direct_meta)
        else effectNames.getOrElse(effect.ordinal) { "" },
        maxWidth = 296.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        // 常驻口径（25 号计划 B4）：监看叠加是判读工具，只上屏——录制中可调，但改了不动成片。
        // 放在效果档之上，用户切档前就看得到；与"录制中不可调"的只读提示是两件事（后者对
        // MONITOR 已不再触发，保留是因为这个闸对其它状态的弹窗仍是唯一总闸）
        Note(R.string.cam_monitor_preview_only)
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 画布 78：DIRECT 提示放在效果组之上，先讲清再展示整组灰控件。
        if (!gpuMode) {
            Note(R.string.cam_direct_no_effect, WotaColor.warn)
        }
        // 画布 60/61：效果分组标签 + 三档两列等宽按钮；两组参数始终展示，
        // 非当前效果的组以禁用/「—」呈现（与画布一致），参数写回仍只走各自回调。
        Text(
            text = stringResource(R.string.cam_monitor_effect),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val effectOptions = FrameEffect.values().mapIndexed { i, e -> PillOption(e.ordinal, effectNames[i]) }
        effectOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == effect.ordinal,
                        enabled = editable && gpuMode,
                        onClick = { params.frameEffect.value = FrameEffect.values()[opt.value] },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // 斑马纹组（始终可见；仅「斑马纹」选中且可编辑/GPU 时可拖）
        val zebraActive = editable && gpuMode && effect == FrameEffect.ZEBRA
        PillSlider(
            value = zebraUiOfThreshold(zebraThreshold).toFloat(),
            lo = 80f,
            hi = 100f,
            step = 1f,
            enabled = zebraActive,
            label = stringResource(R.string.cam_zebra_threshold),
            onValueChange = { params.zebraThreshold.value = zebraThresholdOfUi(it.roundToInt()) },
            format = { if (effect == FrameEffect.ZEBRA) "${it.roundToInt()}%" else "—" },
            onValueChangeFinished = onPersist,
            // 斑马阈值是整数百分比（80..100 逐格），连续模式与梯等价
            snapKey = null,
            ladder = percentLadder(80, 100, 1)
        )
        Text(
            text = stringResource(R.string.cam_zebra_density),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (1..3).forEach { density ->
                WideChoiceButton(
                    label = densityNames.getOrElse(density - 1) { "" },
                    selected = density == zebraDensity,
                    enabled = editable && gpuMode && effect == FrameEffect.ZEBRA,
                    onClick = { params.zebraDensity.value = density },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // 峰值组（始终可见；仅「峰值」选中且可编辑/GPU 时可拖）
        val peakingActive = editable && gpuMode && effect == FrameEffect.PEAKING
        PillSlider(
            value = peakingStrength * 100f,
            lo = 5f,
            hi = 95f,
            step = 1f,
            enabled = peakingActive,
            label = stringResource(R.string.cam_peaking_strength),
            onValueChange = { params.peakingStrength.value = (it / 100f).coerceIn(0f, 1f) },
            format = { if (effect == FrameEffect.PEAKING) "${it.roundToInt()}%" else "—" },
            onValueChangeFinished = onPersist,
            snapKey = SliderKey.PEAKING,
            ladder = percentLadder(5, 95, 5)
        )
        Text(
            text = stringResource(R.string.cam_peaking_color),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val colorOptions = PeakingColor.values().mapIndexed { i, c -> PillOption(c.ordinal, colorNames[i]) }
        colorOptions.chunked(3).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == peakingColor.ordinal,
                        enabled = editable && gpuMode,
                        onClick = { params.peakingColor.value = PeakingColor.values()[opt.value] },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Glow 光晕（2026-10-27 用户需求；docs/plan/24 R3 §1.5/§1.6）。
 *
 * 与监看面板（[MonitorPill]）正好相反：**Glow 是 scene layer，改了会进成片**——所以常驻一句
 * 口径说明（`cam_glow_note`），状态行如实报分档/停用/夹取（"自动变化必须可见"，24 §〇.1-4）。
 *
 * 七条滑杆全部走「整数刻度梯 + `snapKey = null`」：非空梯 + null 键 = **恒吸附**
 * （`PillSlider` 的 `ladderOnly`），既不新增 `SliderKey`（那是持久化契约，加一个就要在设置页
 * 长一行），也不让拖动写出梯外值。显示域 = 参数域 × [GlowSlider.scale]（0..1 的参数用百分比格），
 * 于是写回总线的恒是两位小数的干净值。
 */
@Composable
@Suppress("LongParameterList")
private fun GlowPill(
    anchor: IntRect,
    params: WotaParams,
    editable: Boolean,
    gpuMode: Boolean,
    glowStatusProvider: () -> GlowStatus?,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val glow by params.glowParams.observed()
    val status = glowStatusProvider()
    fun write(next: GlowParams) {
        params.glowParams.value = next
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_pill_glow),
        valueText = stringResource(
            if (glow.colorOnly) R.string.cam_glow_color_wheel else R.string.cam_glow_color_pixel
        ),
        maxWidth = 296.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 常驻口径：进成片（与监看面板的"只上屏"相反，两处各说各的，不许含糊）
        Note(R.string.cam_glow_note)

        // ---- 开关（离散完成点，当场落盘）；画布 68/69：关/开两列等宽
        val glowToggle = listOf(
            PillOption(0, stringResource(R.string.cam_glow_off)),
            PillOption(1, stringResource(R.string.cam_glow_on))
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            glowToggle.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == if (glow.enabled) 1 else 0,
                    enabled = editable,
                    onClick = {
                        write(glow.copy(enabled = opt.value == 1))
                        onPersist()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ---- 七条滑杆（阈值/软边/宽度/增益/叠加/频率/混合）
        // 24 §1.6 的定版：**不新增 SliderKey**（那是持久化契约，加一个就要在设置页长一行）——
        // 一律「整数刻度梯 + snapKey = null」⇒ PillSlider 的 ladderOnly 分支：恒吸附、写回必落刻度。
        // 显示域 = 参数域 × 缩放（0..1 的参数用 0..100 的百分比格），于是落盘恒是两位小数。
        // 阈值域 80..100（2026-11-08 用户口径：由 60..100 收窄——60~80 段只出整屏薄雾，
        // 步长 5→1 细化；高端 100 = 只给画面里最亮的像素加光晕，软边在拷贝趟里朝 1.0 收敛）。
        // 端点真源 GLOW_THRESHOLD_MIN/MAX，别在这里另写一份
        PillSlider(
            value = glow.threshold * 100f, lo = 80f, hi = 100f, step = 1f,
            enabled = editable, label = stringResource(R.string.cam_glow_threshold),
            snapKey = null, ladder = percentLadder(80, 100, 1), format = glowFmt(2),
            onValueChange = { write(glow.copy(threshold = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        Note(R.string.cam_glow_threshold_hint)
        PillSlider(
            value = glow.soft * 100f, lo = 0f, hi = 50f, step = 5f,
            enabled = editable, label = stringResource(R.string.cam_glow_soft),
            snapKey = null, ladder = percentLadder(0, 50, 5), format = glowFmt(2),
            onValueChange = { write(glow.copy(soft = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        // 宽度域 0..8（2026-11-08 用户口径：由 0..20 收窄，步长 2→0.5 半档细化）；
        // 端点真源 GLOW_WIDTH_MAX。半档梯 percentLadder 铺不出（整数步），这里显式铺 0..16 × 0.5
        PillSlider(
            value = glow.width * 100f, lo = 0f, hi = 8f, step = 0.5f,
            enabled = editable, label = stringResource(R.string.cam_glow_width),
            snapKey = null, ladder = (0..16).map { it * 0.5f }, format = glowFmt(2),
            onValueChange = { write(glow.copy(width = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = glow.gain * 100f, lo = 0f, hi = 400f, step = 25f,
            enabled = editable, label = stringResource(R.string.cam_glow_gain),
            snapKey = null, ladder = percentLadder(0, 400, 25), format = glowFmt(2),
            onValueChange = { write(glow.copy(gain = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = glow.add * 100f, lo = 0f, hi = 100f, step = 10f,
            enabled = editable, label = stringResource(R.string.cam_glow_add),
            snapKey = null, ladder = percentLadder(0, 100, 10), format = glowFmt(2),
            onValueChange = { write(glow.copy(add = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = glow.freq, lo = 0f, hi = 64f, step = 4f,
            enabled = editable, label = stringResource(R.string.cam_glow_freq),
            snapKey = null, ladder = percentLadder(0, 64, 4), format = glowFmt(0),
            onValueChange = { write(glow.copy(freq = it)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = glow.blend * 100f, lo = 0f, hi = 100f, step = 5f,
            enabled = editable, label = stringResource(R.string.cam_glow_blend),
            snapKey = null, ladder = percentLadder(0, 100, 5), format = glowFmt(2),
            onValueChange = { write(glow.copy(blend = it / 100f)) },
            onValueChangeFinished = onPersist
        )

        // 颜色模式（2026-10-29 用户口径）：关闭 = 亮部发**像素自身颜色**；开启 = **仅色盘颜色**。
        // 色盘只在开启时参与（关闭时写不写色都不影响画面），双击色盘 = 归零（白）/ 点圆心同理。
        // 画布 68/69：两种颜色模式两列等宽。
        val colorModeOptions = listOf(
            PillOption(0, stringResource(R.string.cam_glow_color_pixel)),
            PillOption(1, stringResource(R.string.cam_glow_color_wheel))
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            colorModeOptions.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == if (glow.colorOnly) 1 else 0,
                    enabled = editable,
                    onClick = {
                        write(glow.copy(colorOnly = opt.value == 1))
                        onPersist()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // 2026-10-28 用户口径（第二步）：删掉预设后**开放色盘自选单色**。
        // 2026-10-29：色盘 + 上面那枚模式开关配合；双击色盘归零（白）。
        WotaColorWheel(current = glow.color, editable = editable) {
            write(glow.copy(color = it))
            onPersist()
        }
        Note(R.string.cam_glow_same_color)

        // ---- 状态行（分档 / 停用 / 夹取 / DIRECT）——空状态不占位
        GlowStatusLine(status, glow.enabled, gpuMode)
    }
}

/** Glow 滑杆读数格式（显示域小数位可配；与全工程 `String.format(Locale.US, …)` 同口径） */
private fun glowFmt(decimals: Int): (Float) -> String =
    { String.format(Locale.US, "%.${decimals}f", it) }

/**
 * 通用色盘（2026-10-28 用户口径：预设删除后允许自选单色；plan/35 泛化给残影拖尾复用，
 * 色盘几何与色相环两盘同一套 core 纯函数）。
 *
 * 几何全部收在 core 的纯函数里（[com.wotagei.cam.core.glowHueSatOf] /
 * [com.wotagei.cam.core.glowArgbFromWheel] / [com.wotagei.cam.core.glowWheelMarkerOf]），
 * 这里只负责画与拖：
 * - 外层 = 色相（角度，0° 在右、顺时针）；内层 = 饱和度（圆心 0 = 白）；
 * - **点圆心 = 白 = 中性色**（Glow 出厂值 = 跟随光棒原色）；明度恒 1，光强归各面板的滑杆管；
 * - 选中点按参数色反算落点画环（白无彩 ⇒ 圆心）。
 *
 * [labelRes] 小标题随调用方给（Glow=光晕颜色 / Echo=拖尾颜色）；[onDoubleTap] 是 plan/35
 * 的「双击回归默认」通道：非 null 时双击改调它（Echo：模式回 OFF + 色回白，见 EchoPill），
 * 缺省 null 维持 Glow 口径——双击归零（白）。
 */
@Composable
internal fun WotaColorWheel(
    current: Long,
    editable: Boolean,
    labelRes: Int = R.string.cam_glow_color,
    onDoubleTap: (() -> Unit)? = null,
    onPick: (Long) -> Unit
) {
    // 手势协程不随颜色重启，但每次事件都须读取本次组合的回调（导出面板持有参数副本）。
    val latestOnPick by rememberUpdatedState(onPick)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val context = LocalContext.current
    val hueColors = listOf(
        Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
        Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
    )
    val marker = remember(current) { com.wotagei.cam.core.glowWheelMarkerOf(current) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(labelRes),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        Canvas(
            Modifier
                .size(132.dp)
                .clip(CircleShape)
                .border(1.dp, WotaColor.acrylicBorder, CircleShape)
                .pointerInput(editable) {
                    if (!editable) return@pointerInput
                    // 双击判定（2026-10-29 用户口径）：两次按下间隔 < 350ms 且落点相距
                    // < 40px 视为双击 ⇒ 走「回归默认」通道。
                    // 双击的第一下照常取色、第二下回归默认：Glow 归零（白，净结果 = 白），
                    // Echo 回 OFF+白（plan/35，见组件 KDoc 的 onDoubleTap 说明）。
                    var lastTapAtMs = 0L
                    var lastTapPos = Offset.Zero
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture
                        down.consume()
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = minOf(size.width, size.height) / 2f
                        fun pick(pos: Offset) {
                            latestOnPick(
                                com.wotagei.cam.core.glowArgbFromWheel(
                                    pos.x - c.x, pos.y - c.y, r
                                )
                            )
                        }
                        val nowMs = System.currentTimeMillis()
                        val isDoubleTap = nowMs - lastTapAtMs < 350L &&
                            (down.position - lastTapPos).getDistance() < 40f
                        if (isDoubleTap) {
                            // 双击：给了 onDoubleTap 就走调用方的「回归默认」通道（plan/35 Echo：
                            // 模式回 OFF + 色回白），没给则维持 Glow 口径——归零（白 = 中性，跟随像素颜色）
                            latestOnDoubleTap?.invoke()
                                ?: latestOnPick(com.wotagei.cam.core.GLOW_COLOR_DEFAULT)
                            lastTapAtMs = 0L
                        } else {
                            pick(down.position)
                            lastTapAtMs = nowMs
                            lastTapPos = down.position
                        }
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.pressed) {
                                // 双击复位后仍吃掉本次按压，但移动不能再把白色覆盖。
                                if (!isDoubleTap) pick(change.position)
                                change.consume()
                            } else {
                                break
                            }
                        }
                    }
                }
                .semantics { contentDescription = context.getString(labelRes) }
        ) {
            val radius = size.minDimension / 2f
            // 色相扫掠 + 白色径向（圆心饱和 0）
            drawCircle(brush = Brush.sweepGradient(hueColors), radius = radius)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                    center = center,
                    radius = radius
                ),
                radius = radius
            )
            // 选中环：参数色 → 单位圆落点
            val px = center.x + marker[0] * radius
            val py = center.y + marker[1] * radius
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 9.dp.toPx(),
                center = Offset(px, py),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = WotaColor.textHi,
                radius = 6.dp.toPx(),
                center = Offset(px, py),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}


/**
 * TONE 色调面板（29 §4.4-4，2026-10-28）：高光/阴影/黑点/白点四条滑杆。
 *
 * - 与曲线同级是 **scene layer：进成片**（烘进 LUT，预览+成片同一层），面板常驻说明不许静默
 *   （§九-2 按 Glow 先例允许录制中调，改的是接下来几帧的成片，已录的不变）；
 * - DIRECT 无 GL 片元链，四条整体灰化 + 一句提示（与曲线面板口径一致，不自动切 GPU）；
 * - 复位语义（§九-1 推荐口径）：曲线归曲线、色调归色调——本面板内「归零」只清 tone。
 */
/**
 * 残影面板（R2 高光拖影，2026-11-05；docs/research/R2 §四.2 双模式）：
 * 开关 → 合成模式（保持亮度 / 提亮拖尾）→ 光弧倍数预设（封顶 10，B 站 100× 翻车口径）→
 * 拖尾专属：颜色补丁（plan/35 加/减/择/除 四模式 + 色盘 + 择色容差）→ 阈值/强度两滑杆 →
 * 状态行（停用/DIRECT）。
 *
 * 滑杆不新增 SliderKey（与 Glow 面板同一条持久化契约纪律）：整数刻度梯 + snapKey=null。
 */
@Composable
private fun EchoPill(
    anchor: IntRect,
    params: WotaParams,
    editable: Boolean,
    gpuMode: Boolean,
    echoStatusProvider: () -> com.wotagei.cam.core.EchoStatus?,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val echo by params.echoParams.observed()
    val status = echoStatusProvider()
    val trail = echo.mode == com.wotagei.cam.core.EchoMode.TRAIL
    fun write(next: com.wotagei.cam.core.EchoParams) {
        params.echoParams.value = next.sanitize()
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_pill_echo),
        valueText = stringResource(
            if (trail) R.string.cam_echo_mode_trail else R.string.cam_echo_mode_keep
        ),
        maxWidth = 296.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 常驻口径：进成片（与监看面板的"只上屏"相反；与 Glow/TONE 同一套说明纪律）
        Note(R.string.cam_echo_note)

        // ---- 开关（离散完成点，当场落盘）；画布 70/71：关/开两列等宽
        val echoToggle = listOf(
            PillOption(0, stringResource(R.string.cam_glow_off)),
            PillOption(1, stringResource(R.string.cam_glow_on))
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            echoToggle.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == if (echo.enabled) 1 else 0,
                    enabled = editable,
                    onClick = {
                        write(echo.copy(enabled = opt.value == 1))
                        onPersist()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ---- 合成模式（R2 §四.2 双模式；措辞沿用 B 站脚本勾选框原文）
        Text(
            text = stringResource(R.string.cam_echo_mode_title),
            style = WotaType.label,
            color = WotaColor.textMid,
            maxLines = 1
        )
        val echoModeOptions = listOf(
            PillOption(0, stringResource(R.string.cam_echo_mode_keep)),
            PillOption(1, stringResource(R.string.cam_echo_mode_trail))
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            echoModeOptions.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == if (trail) 1 else 0,
                    enabled = editable,
                    onClick = {
                        write(
                            echo.copy(
                                mode = if (opt.value == 1) com.wotagei.cam.core.EchoMode.TRAIL
                                else com.wotagei.cam.core.EchoMode.KEEP_BRIGHTNESS
                            )
                        )
                        onPersist()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Note(R.string.cam_echo_mode_hint)

        // ---- 光弧倍数（2..10 预设；倍数→衰减换算在 core.echoDecayOf，面板只管档位）
        // 画布 70/71：6 档 3 列等宽
        val multiplierOptions = listOf(2, 3, 4, 6, 8, com.wotagei.cam.core.ECHO_MULTIPLIER_MAX).map {
            PillOption(it, "${it}×")
        }
        multiplierOptions.chunked(3).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == echo.multiplier,
                        enabled = editable,
                        onClick = {
                            write(echo.copy(multiplier = opt.value))
                            onPersist()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Note(R.string.cam_echo_multiplier_hint)

        // ---- 拖尾颜色补丁（plan/35，2026-11-09）：加/减/择/除 四模式，只在提亮拖尾档参与
        //（U1：保持亮度档完全不参与；灰显口径与同段阈值/强度滑杆一致）
        // 画布 70/71：5 档 3 列等宽（末行两枚占左两列）
        val trailColorOptions = listOf(
            com.wotagei.cam.core.EchoTrailColorMode.OFF to R.string.cam_echo_tcm_off,
            com.wotagei.cam.core.EchoTrailColorMode.ADD to R.string.cam_echo_tcm_add,
            com.wotagei.cam.core.EchoTrailColorMode.SUBTRACT to R.string.cam_echo_tcm_sub,
            com.wotagei.cam.core.EchoTrailColorMode.ONLY to R.string.cam_echo_tcm_only,
            com.wotagei.cam.core.EchoTrailColorMode.EXCEPT to R.string.cam_echo_tcm_except
        ).map { PillOption(it.first.ordinal, stringResource(it.second)) }
        trailColorOptions.chunked(3).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == echo.trailColorMode.ordinal,
                        enabled = editable && trail,
                        onClick = {
                            write(
                                echo.copy(
                                    trailColorMode = com.wotagei.cam.core.EchoTrailColorMode.values()[opt.value]
                                )
                            )
                            onPersist()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // 色盘拾色只写 trailColor（择/除的拖尾携带像素自身色，不加染，E5）；双击 = 回归默认
        //（E2/U6：模式回 OFF + 色回白——不落「减色+白」这类危险组合，也不动用户其他参数）
        WotaColorWheel(
            current = echo.trailColor,
            editable = editable && trail,
            labelRes = R.string.cam_echo_trail_color,
            onPick = {
                write(echo.copy(trailColor = it))
                onPersist()
            },
            onDoubleTap = {
                write(
                    echo.copy(
                        trailColorMode = com.wotagei.cam.core.EchoTrailColorMode.OFF,
                        trailColor = com.wotagei.cam.core.ECHO_TRAIL_COLOR_DEFAULT
                    )
                )
                onPersist()
            }
        )
        Note(R.string.cam_echo_tcm_note)
        // 择色容差：只对择/除参与（加/减不筛源像素，E6 灰显）；显示域 %（梯 5..80 步 5），写回 /100
        PillSlider(
            value = echo.trailTol * 100f,
            lo = com.wotagei.cam.core.ECHO_TRAIL_TOL_MIN * 100f,
            hi = com.wotagei.cam.core.ECHO_TRAIL_TOL_MAX * 100f, step = 5f,
            enabled = editable && trail && (echo.trailColorMode == com.wotagei.cam.core.EchoTrailColorMode.ONLY ||
                echo.trailColorMode == com.wotagei.cam.core.EchoTrailColorMode.EXCEPT),
            label = stringResource(R.string.cam_echo_trail_tol),
            snapKey = null, ladder = percentLadder(5, 80, 5), format = glowFmt(2),
            onValueChange = { write(echo.copy(trailTol = it / 100f)) },
            onValueChangeFinished = onPersist
        )

        // ---- 拖尾模式专属（保持亮度档没有阈值/强度：max 不吃这两颗 uniform）
        PillSlider(
            value = echo.threshold * 100f, lo = 60f, hi = 100f, step = 5f,
            enabled = editable && trail, label = stringResource(R.string.cam_echo_threshold),
            snapKey = null, ladder = percentLadder(60, 100, 5), format = glowFmt(2),
            onValueChange = { write(echo.copy(threshold = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        Note(R.string.cam_echo_threshold_hint)
        PillSlider(
            value = echo.gain * 100f, lo = 0f, hi = 200f, step = 10f,
            enabled = editable && trail, label = stringResource(R.string.cam_echo_gain),
            snapKey = null, ladder = percentLadder(0, 200, 10), format = glowFmt(2),
            onValueChange = { write(echo.copy(gain = it / 100f)) },
            onValueChangeFinished = onPersist
        )

        // ---- 状态行（停用 / DIRECT）——空状态不占位
        EchoStatusLine(status, echo.enabled, gpuMode)
    }
}

@Composable
private fun EchoStatusLine(
    status: com.wotagei.cam.core.EchoStatus?,
    enabled: Boolean,
    gpuMode: Boolean
) {
    val noteRes = com.wotagei.cam.core.echoStatusNote(status, enabled, gpuMode) ?: return
    NoteText(stringResource(noteRes), WotaColor.warn)
}

@Composable
private fun TonePill(
    anchor: IntRect,
    params: WotaParams,
    editable: Boolean,
    gpuMode: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val tone by params.tone.observed()
    fun write(next: com.wotagei.cam.core.ToneParams) {
        params.tone.value = next.sanitize()
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_tone_title),
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 常驻口径：进成片（与监看面板的"只上屏"相反；与 Glow 同一套说明纪律）
        Note(R.string.cam_tone_note)
        if (!gpuMode) Note(R.string.cam_tone_direct, WotaColor.warn)

        PillSlider(
            value = tone.black, lo = 0f, hi = com.wotagei.cam.core.ToneParams.BLACK_MAX, step = 0.01f,
            enabled = editable && gpuMode, label = stringResource(R.string.cam_tone_black),
            snapKey = null, ladder = com.wotagei.cam.ui.widget.toneLevelLadder(com.wotagei.cam.core.ToneParams.BLACK_MAX), format = toneFmt,
            onValueChange = { write(tone.copy(black = it)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = tone.white, lo = 0f, hi = com.wotagei.cam.core.ToneParams.WHITE_MAX, step = 0.01f,
            enabled = editable && gpuMode, label = stringResource(R.string.cam_tone_white),
            snapKey = null, ladder = com.wotagei.cam.ui.widget.toneLevelLadder(com.wotagei.cam.core.ToneParams.WHITE_MAX), format = toneFmt,
            onValueChange = { write(tone.copy(white = it)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = tone.shadows * 100f, lo = -100f, hi = 100f, step = 5f,
            enabled = editable && gpuMode, label = stringResource(R.string.cam_tone_shadows),
            snapKey = null, ladder = com.wotagei.cam.ui.widget.percentLadder(-100, 100, 5), format = tonePercentFmt,
            onValueChange = { write(tone.copy(shadows = it / 100f)) },
            onValueChangeFinished = onPersist
        )
        PillSlider(
            value = tone.highlights * 100f, lo = -100f, hi = 100f, step = 5f,
            enabled = editable && gpuMode, label = stringResource(R.string.cam_tone_highlights),
            snapKey = null, ladder = com.wotagei.cam.ui.widget.percentLadder(-100, 100, 5), format = tonePercentFmt,
            onValueChange = { write(tone.copy(highlights = it / 100f)) },
            onValueChangeFinished = onPersist
        )

        // 归零（§九-1：色调面板内单独的复位出口，不连累曲线）
        PillChoices(
            options = listOf(PillOption(0, stringResource(R.string.cam_tone_reset))),
            selected = -1,
            onPick = {
                write(com.wotagei.cam.core.ToneParams.IDENTITY)
                onPersist()
            },
            enabled = editable && gpuMode
        )
    }
}

/** 色调电平读数：0..0.35 显示两位小数（与滑杆步长 0.01 对齐） */
private val toneFmt: (Float) -> String =
    { String.format(Locale.US, "%.2f", it) }

/** 阴影/高光读数：±100 百分比域 */
private val tonePercentFmt: (Float) -> String =
    { String.format(Locale.US, "%+.0f%%", it) }

/**
 * Glow 状态行（"自动变化必须可见"）。
 *
 * 分支判定全部收在纯函数 [glowStatusNote] 里（JVM 六态全测）；这里只负责把选中的那句话
 * 用对应的参数渲染出来。顺序（DIRECT → 关 → 停用 → 夹取 → 分档）见该函数的 KDoc。
 */
@Composable
private fun GlowStatusLine(status: GlowStatus?, enabled: Boolean, gpuMode: Boolean) {
    val noteRes = glowStatusNote(status, enabled, gpuMode) ?: return
    val s = status
    val text = when {
        noteRes == R.string.cam_glow_clamped && s != null ->
            stringResource(noteRes, s.rtWidthPx, s.rtHeightPx)
        noteRes == R.string.cam_glow_status_res_label && s != null ->
            stringResource(noteRes, s.scale, s.inputWidthPx, s.inputHeightPx)
        noteRes == R.string.cam_glow_status_auto && s != null -> stringResource(noteRes, s.scale)
        else -> stringResource(noteRes)
    }
    NoteText(text, WotaColor.warn)
}

/**
 * 镜头选择：等效焦距与视场角都要读 characteristics（IPC），所以进弹窗才现取一次。
 * 取数逻辑由原 `LensSheet` 整体搬来（面板已删），选中态仍按 [LensSlot.key] 而不是档位——
 * 档位会重名（多颗同焦段后摄、多颗前摄），按档位会让几颗同时亮成「正在使用」。
 */
@Composable
private fun LensPill(
    anchor: IntRect,
    current: LensSlot?,
    editable: Boolean,
    onClose: () -> Unit,
    onPickLens: (LensSlot) -> Unit
) {
    val app = LocalContext.current.applicationContext
    // 镜头数量与可用项必须沿用运行时设备能力：每次打开重新 enumerateLenses（见 readLensCandidates）；
    // Pixso 56/57 的镜头行数/焦距只作视觉参考，不写死数量，不按 LensType 枚举造行。
    var items by remember { mutableStateOf<List<LensCandidate>>(emptyList()) }
    LaunchedEffect(app) { items = withContext(Dispatchers.IO) { readLensCandidates(app) } }
    val using = stringResource(R.string.cam_lens_using)
    val names = LensType.values().map { stringResource(lensLabelRes(it)) }
    val currentLabel = current?.let { slot ->
        val name = names.getOrElse(slot.type.ordinal) { "" }
        "$name ${fmt1(slot.eqFocal)}mm"
    }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_lens),
        valueText = currentLabel,
        maxWidth = 296.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        if (items.isEmpty()) {
            Note(R.string.cam_lens_empty, WotaColor.warn)
        } else {
            PillRowList(
                rows = items.map { c ->
                    val active = c.slot.key == current?.key
                    PillRow(
                        key = c.slot.key,
                        label = names[c.slot.type.ordinal] + if (active) " · $using" else "",
                        detail = lensDetail(c),
                        active = active
                    )
                },
                label = stringResource(R.string.cam_lens_tip),
                onPick = { row ->
                    items.firstOrNull { it.slot.key == row.key }?.let { onPickLens(it.slot) }
                    onClose()
                },
                enabled = editable
            )
        }
    }
}

/** 一行镜头候选：视场角要读 characteristics，读不到就只报等效焦距 */
private data class LensCandidate(val slot: LensSlot, val fovDeg: Float)

@Composable
private fun lensDetail(c: LensCandidate): String =
    if (c.fovDeg > 0f) {
        stringResource(R.string.cam_lens_fov, fmt1(c.slot.eqFocal), fmt1(c.fovDeg))
    } else {
        stringResource(R.string.cam_lens_fov_only, fmt1(c.slot.eqFocal))
    }

private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

private fun readLensCandidates(app: Context): List<LensCandidate> {
    val mgr = runCatching {
        app.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }.getOrNull() ?: return emptyList()
    return runCatching { enumerateLenses(mgr) }.getOrDefault(emptyList()).map { slot ->
        val fov = runCatching {
            hFovOf(mgr.getCameraCharacteristics(slot.physicalId ?: slot.logicId))
        }.getOrDefault(0f)
        LensCandidate(slot, fov)
    }
}


/** 防抖：底栏那颗就是它的锚点；档位可用性全看本机 OIS/EIS 能力 */
@Composable
private fun StabPill(
    anchor: IntRect,
    params: WotaParams,
    ability: CameraAbility?,
    editable: Boolean,
    onClose: () -> Unit,
    onUnsupported: () -> Unit
) {
    val stabilize by params.stabilize.observed()
    val names = Stabilize.values().map { stringResource(stabLabelRes(it)) }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_p_stab),
        valueText = names.getOrElse(stabilize.ordinal) { "" },
        maxWidth = 264.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        // 画布 52/53：四档 2×2 等宽玻璃按钮；能力可用性与点选即关闭保持原样。
        val stabOptions = Stabilize.values().mapIndexed { i, m ->
            val ok = when (m) {
                Stabilize.OFF -> true
                Stabilize.OIS -> ability?.oisAvailable == true
                Stabilize.EIS -> ability?.eisAvailable == true
                Stabilize.OIS_EIS -> ability != null && ability.oisAvailable && ability.eisAvailable
            }
            PillOption(m.ordinal, names[i], ok)
        }
        stabOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == stabilize.ordinal,
                        enabled = editable && opt.enabled,
                        onClick = {
                            if (!opt.enabled) {
                                onUnsupported()
                            } else {
                                params.stabilize.value = Stabilize.values()[opt.value]
                                onClose()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * 降噪（2026-10-26 用户需求）：一颗胶囊管两件事——**音频降噪（环境音）** 与 **画面降噪（夜间暗部）**，
 * 两项默认关（见 [com.wotagei.cam.core.Denoise] 的口径说明）。
 *
 * 能力门禁与提示都收在这一个面板里，不做成两个胶囊：
 * - 音频档只有「关闭 / 系统降噪」（NoiseSuppressor），点选即写总线；
 * - 画面档「关闭 / HAL 快速 / HAL 高质量 / GPU 双边」——HAL 两档要本机 HAL 声明了模式才可选；
 *   GPU 双边只在 GPU 渲染下可选，DIRECT 下若已选中则**如实提示"已退回 HAL 快速"**（不静默失效）。
 *
 * 录制中：与其余控件同一条 A4 纪律——能开面板，但档位禁用（[editable] 由调用方裁决）。
 */
@Composable
private fun DenoisePill(
    anchor: IntRect,
    params: WotaParams,
    editable: Boolean,
    gpuMode: Boolean,
    halModes: Set<Int>,
    monitorEffectOn: Boolean,
    onClose: () -> Unit,
    onPersist: () -> Unit
) {
    val audio by params.audioDenoise.observed()
    val video by params.videoDenoise.observed()
    val audioNames = com.wotagei.cam.core.AudioDenoise.ALL.map { stringResource(it.labelRes) }
    val videoNames = com.wotagei.cam.core.VideoDenoise.ALL.map { stringResource(it.labelRes) }
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_pill_denoise),
        valueText = videoNames.getOrElse(video.ordinal) { "" },
        maxWidth = 280.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)

        NoteText(stringResource(R.string.denoise_title_audio))
        val audioOptions = com.wotagei.cam.core.AudioDenoise.ALL.mapIndexed { i, m ->
            // 系统降噪档对"本机是否真的有 NoiseSuppressor"不做预判（NoiseSuppressor.create 要到
            // 起录才试得起），这里恒可选；真机不支持时由 AudioDenoiser 降级并在日志留痕
            PillOption(m.ordinal, audioNames[i], true)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            audioOptions.forEach { opt ->
                WideChoiceButton(
                    label = opt.label,
                    selected = opt.value == audio.ordinal,
                    enabled = editable,
                    onClick = {
                        params.audioDenoise.value = com.wotagei.cam.core.AudioDenoise.ALL[opt.value]
                        onPersist()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        NoteText(stringResource(R.string.denoise_audio_note))

        NoteText(stringResource(R.string.denoise_title_video))
        val videoOptions = com.wotagei.cam.core.VideoDenoise.ALL.mapIndexed { i, m ->
            // HAL 两档**逐档**判：模式集合里有它才可选（与 RequestApplier 的下发门同一集合，
            // 否则"能点但一个键都不发"，界面会谎报生效）
            val ok = com.wotagei.cam.core.halNoiseReductionMode(m)?.let { it in halModes }
                ?: (m == com.wotagei.cam.core.VideoDenoise.OFF || gpuMode)
            PillOption(m.ordinal, videoNames[i], ok)
        }
        videoOptions.chunked(2).forEach { rowOptions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowOptions.forEach { opt ->
                    WideChoiceButton(
                        label = opt.label,
                        selected = opt.value == video.ordinal,
                        enabled = editable && opt.enabled,
                        onClick = {
                            params.videoDenoise.value = com.wotagei.cam.core.VideoDenoise.ALL[opt.value]
                            onPersist()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(2 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        NoteText(stringResource(R.string.denoise_video_note))
        // GPU 双边 + 监看叠加开着：**预览**这一路按 denoise=0 渲染（判读工具不该被处理），
        // 但成片仍按所选档降噪（2026-10-27 双槽改口，docs/plan/25 §3.9.3）——
        // 如实说明，别让用户以为录出来的也没降噪
        if (video == com.wotagei.cam.core.VideoDenoise.GPU_BILATERAL && monitorEffectOn) {
            NoteText(stringResource(R.string.denoise_video_effect_on))
        }
        // 已选 GPU 双边但当前是 DIRECT：如实提示实际生效档（不静默失效）
        if (video == com.wotagei.cam.core.VideoDenoise.GPU_BILATERAL && !gpuMode) {
            NoteText(stringResource(R.string.denoise_video_fallback_direct), WotaColor.warn)
        }
    }
}

/**
 * 容量：顶栏「剩余 xxG」点开的读数浮层。
 * 容量本身没有可配项，但**能拍多久**取决于码率，所以这里同时给码率档位，
 * 让这颗胶囊点开有实际意义（§37 第 4 条：不能再拿分辨率胶囊顶替）。
 */
@Composable
private fun StoragePill(anchor: IntRect, params: WotaParams, freeMb: Long, editable: Boolean, onClose: () -> Unit) {
    val bitrate by params.bitrate.observed()
    val minutes = StorageEstimate.minutesOf(freeMb, bitrate)
    val unit = if (StorageEstimate.unitOf(minutes)) R.string.pill_hours_unit else R.string.pill_minutes_unit
    WotaPillPopup(
        anchor, onClose,
        frameless = false,
        translucent = true,
        showDismiss = false,
        title = stringResource(R.string.cam_free_space_title),
        valueText = freeSpaceText(freeMb),
        maxWidth = 276.dp,
        contentPadding = 13.dp,
        verticalPadding = 10.dp
    ) {
        if (!editable) Note(R.string.cam_recording_readonly, WotaColor.warn)
        PillChoices(
            label = stringResource(R.string.pill_record_minutes, stringResource(unit), StorageEstimate.humanize(minutes)),
            options = WotaTiers.BITRATES.map { PillOption(it / 1_000_000, bitrateText(it)) },
            selected = bitrate / 1_000_000,
            columns = 3,
            onPick = { opt -> params.bitrate.value = opt.value * 1_000_000 },
            enabled = editable
        )
        Note(R.string.pill_storage_note)
    }
}

@Composable
private fun Note(res: Int, color: Color? = null) {
    NoteText(stringResource(res), color)
}

@Composable
private fun NoteText(text: String, color: Color? = null) {
    Text(
        text = text,
        style = WotaType.caption.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
        color = color ?: Color(0xFF94A3B8),
        // 封宽（2026-10-05 紧凑化）：长说明句不封宽会把弹窗顶到 400dp 上限，
        // 改成在 220dp 内折行——弹窗面积由档位行决定，说明文字只往下加行
        modifier = Modifier.widthIn(max = 220.dp)
    )
}

private fun fmtX(v: Float): String = String.format(Locale.US, "%.1fx", v)

/**
 * 「音频」音源管理就近面板（内录体系批 2）：标题与「收起」由 `WotaPillPopup` 提供，
 * 内容是音源选择 + 蓝牙双页签（蓝牙页原样复用 [com.wotagei.cam.ui.dialog.BtSpeakerPanel]，零行为变化）。
 *
 * 键名历史：触发位原是蓝牙胶囊（`PillKey.BT`/`CamPill.BT`），批 2 换「音频」chip；
 * 键名保留——位掩码按 bit 持久化在 `hud_pills`，改键名等于改存量配置语义（P5 裁决）。
 */
@Composable
private fun AudioPill(
    anchor: IntRect,
    capture: com.wotagei.cam.record.PlaybackCaptureController,
    editable: Boolean,
    onEnableCapture: () -> Unit,
    controller: com.wotagei.cam.bt.BtSpeakerController,
    onClose: () -> Unit,
    /** 环境音开关态（真源 params.audioEnabled）：与内录独立，无默认值必传（双开定版 2026-10-07） */
    ambientEnabled: Boolean,
    onToggleAmbient: () -> Unit
) {
    com.wotagei.cam.ui.dialog.AudioSourcePanel(
        anchor = anchor,
        capture = capture,
        editable = editable,
        onEnableCapture = onEnableCapture,
        bt = controller,
        ambientEnabled = ambientEnabled,
        onToggleAmbient = onToggleAmbient,
        onDismiss = onClose
    )
}

