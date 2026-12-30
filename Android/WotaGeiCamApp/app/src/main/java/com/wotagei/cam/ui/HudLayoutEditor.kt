package com.wotagei.cam.ui

import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.R
import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.Flash
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.core.LensType
import com.wotagei.cam.core.RenderMode
import com.wotagei.cam.core.Size
import com.wotagei.cam.core.WbPreset
import com.wotagei.cam.core.WotaParams
import com.wotagei.cam.core.WotaTiers
import com.wotagei.cam.core.TOP_BAR_CHROME_RESERVE_DP
import com.wotagei.cam.core.capacityNetRoomDp
import com.wotagei.cam.core.capacityTierText
import com.wotagei.cam.record.BitratePolicy
import com.wotagei.cam.record.VideoStore
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.appendLiquidLink
import com.wotagei.cam.ui.design.WotaChip
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaSpace
import com.wotagei.cam.ui.design.WotaStroke
import com.wotagei.cam.ui.design.WotaTopIconButton
import com.wotagei.cam.ui.design.WotaType
import com.wotagei.cam.ui.design.pillAnchor
import com.wotagei.cam.ui.design.wotaCard
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.dialog.lensLabelRes
import com.wotagei.cam.ui.dialog.sizeText
import com.wotagei.cam.ui.dialog.wbLabelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 提示水印层的文字最大宽度：占安全区宽的**比例**（不是 dp 常量，也不按方向写死）。
 *
 * 为什么是比例：水印排在五枚容器**之下**，而容器底板 74.9% 不透明——文字一旦钻到卡片底下
 * 就是半张糊字。竖屏安全宽 360dp、默认布局左 Dock 占 8..62dp（HudEdgePad 8 + 宽 54）、
 * 右 Dock 占 284..352dp（EdgePad 8 + 宽 68）⇒ 居中文字的右缘 ≤284 ⇒ 最宽 208dp ≈ 0.58×360。
 * 取 **0.56**（≈202dp）留 3dp 余量：默认布局下两枚 Dock 都压不到这段字。
 * 横屏安全宽 ≈732dp 时同比例给到 ≈410dp，落在左右两枚 Dock 之间的中腹空档。
 * ⚠ Dock 是用户可拖的，所以这一档只保证**默认布局**不压卡；拖开后叠上了也只是
 * "背景在卡片后面"这一设计本身的样貌（卡片透光 25.1%，糊字几乎读不出，不是 bug）。
 */
private const val NOTE_WATERMARK_WIDTH_FRACTION = 0.56f

/**
 * 「编辑控件」页（docs/plan/13 第 5 条 + 任务 #74 的网格改造）：拖容器改位置、拖条目改格子，保存写 `hud_layout`。
 *
 * ## 与录制页共用同一条渲染路
 * 五枚容器全走 [HudZoneBox] + [HudTopZone] / [HudDockZone] / [HudReadoutZone] / [HudBottomZone]，
 * 位置表读同一份 [HudLayoutTable]，钳制走同一条 [clampZonePos]，格子也走同一条 [HudLayoutTable.gridItems]
 * （**两页没有第二份"格子 → 坐标"**），读数块的"底边 + 一行几颗"走同一条 [planReadoutRow]（#70 A），
 * 胶囊档位走同一条 [chipTierFor]（#70 B）。
 * 所以"编辑页画了个假布局、两边分叉"在结构上不可能发生。**唯一**的差别是数据源：这页没有相机、
 * 没有传感器，读数取的是**用户设定的开机默认值**（[WotaSettings.applyDefaults] 那条链，与录制页
 * 同一份 prefs）与**真实剩余空间**（`VideoStore.freeSpaceMb()`，与录制页同一个来源）。
 *
 * ## 条目拖拽 = 吸附到格子（#74 的核心；2026-11-25 改成**可变占格 + 取消控件间吸附**）
 * [HudZone.LEFT] / [HudZone.RIGHT] / [HudZone.READOUT] 三枚容器里，每颗条目自带一个 [GridCell]：
 * 拖动 ⇒ [cellAtPointer] 吸附到指针压住的那一格 ⇒ [clampCellToBox] 钳进可放带 ⇒ [cellDropOf] 定落点。
 * **每颗的占格由类型固定**（[gridSpanOf]：数值胶囊 3 宽 × 1 高、文字胶囊 2×1、图标 2×2、
 * 姿态仪 2×3、音量表 1×3），不再按实测宽高现算——所以同类控件永远一样大、文案长短动不了别人。
 * **拖到已占格不再交换**：目标块被任何别人（含默认搭档）占着就**就近落到空格**，被占那颗原地不动。
 * 这是用户 2026-11-25 的「取消控件间吸附，仅保留吸附到左右 Dock 栏内」：控件之间没有任何
 * 互相推挤/对调的规则，只有"这一块在容器格网里占没占"。
 * 顶栏与底栏仍按顺序插位（为什么那两枚不上网格见 [HudZone.isGrid]）。
 * 预览与写表读的是**同一个** [cellDropOf]，所以"看着在哪一格"与"落在哪一格"不可能差半格；
 * 格步进恒为"胶囊高 + 一道格距"（[snapOf] 与渲染层 [hudGridRowPitchPx] 同一个数），不再从网格
 * 实测矩形逆算列长——列宽固定之后，逆算只会把"拖出一列撑宽底板"的老缺陷请回来。
 * 起手那一指的命中裁决在 [entryAtPointer]（#74 后果修复：一枚格子里住两颗时按 x 定点名搬哪一颗，
 * 候选按表里的渲染序数，不靠 `entryRects` 这张可变 Map 的插入顺序）。
 *
 * ## 拖一颗不许动别颗（任务 #80 的三条落点）
 * 硬判据：**每颗的屏幕坐标 = f(它自己的 col,row) + 固定原点 + 固定格长**。这一页三处守着它：
 * 1. 吸附与钳制的**格长/档数**都从 [HudLayoutTable.defaultGridOf]（默认表，只看可见集）推，
 *    与"谁摆到了哪一格"无关 → 见 [snapOf] 里那一份 [GridAnchor] 与 [reservedGridRowsOf]；
 * 2. 贴右缘生长的 [HudZone.RIGHT] 列从右往里数（[gridColFromEndOf]），预览框与渲染层共读
 *    [cellSlotLeftPx] 那一条式子；
 * 3. 松手时"这颗归哪枚容器"由 [dropZoneOf] 裁决：**指针还在来源容器自己的带里就不许改归属**
 *    （真机那条"把右 Dock 的蓝牙往下拖，掉进了读数块，读数块整块上移 78px"就是缺这一条）。
 * 读数块的纵向是本批**有意留下**的缺口（它要贴住 #70 A 那条与底栏共用的基线，预留高度与允许多摆一档
 * 数学上不能同时成立），理由与两条出路都写在 [GridAnchor] 的文件头。
 *
 * ## 蓝牙/水平姿态/音量这三颗在这页拿到的是出厂态
 * （未连接 / 水平 / 静音），因为它们的数据源（蓝牙控制器、加速度计、编码器振幅）都挂在录制页上。
 * **不是假开关**：显隐判据一条没少，闪光灯（本机有无闪光）、对焦（能否调焦）、音量表（只在录制中）
 * 这三条运行时判据仍在 [CameraScreen] 的可见条目集里，这页能摆的只是**位置**。
 *
 * ## 手势：一层捕获层
 * 拖动是这页唯一的手势，所以整页盖一层透明捕获层（[pointerInput] + `detectDragGestures`）。
 * 捕获层排在容器之后 ⇒ z 序在上面：命中某颗条目 → 拖**条目**（原位留空壳 + 跟手的 ghost + 「腰」+
 * 落点格描边）；否则命中某枚容器 → 拖**整枚容器**（底栏这枚只认纵向：松手后横向弹回可视中心并给一句提示，
 * x 进不了表，见 [dropContainer]）。这样不会出现"想拖动却把参数面板点开"，也不让子控件的
 * `clickable` 与父层拖拽互相抢事件（那种组合在 Compose 里本就不可靠）。代价照实写：
 * 这页点不到控件，要改参数回录制页改。
 *
 * ## 动感复用录制那一路的连通体几何
 * 拖起来时那条「腰」就是 [appendLiquidLink]（两圆 + 两条公切贝塞尔，腰宽 = 圆心距的函数，
 * 超过阈值掐断），半径取条目与 ghost 的实测短边一半，**没有第二套腰公式**。
 * `Path` 与 [Stroke] 在组合期 [remember]，每帧只 `reset()` + 追加，零分配。
 * 红线照旧：拖动位移只进 draw 阶段与布局偏移之外的那一层（draw 阶段读快照状态只重画那一层，
 * 不重组整页），松手落位那一帧才把格子与绝对坐标写进表 —— 一次重排，不是动画。
 * **格子位置一律不做动画**（AGENTS.md 与 `Motion.kt` 的红线），落点预览也只是 draw 阶段一枚描边框。
 *
 * ## 越界钳制与重叠
 * 钳制吃**安全区实测宽高**（套了 safeDrawingPadding() 之后那块，挖孔让掉的边已经在里面）与本层实测的
 * 两条避让量：操作栏高（对应录制页的顶栏实测高）与底栏那排实占带高，没有新写魔法数，也没有按方向写死的
 * 右缘让位量（任务 #68 删的就是它，见 docs/plan/13 §九·补）。格子的可放带同理：行由带高除出来、
 * 读数块的列由 `planReadoutRow` 那条可用宽除出来（[gridBoxOf]），**两者再各夹一道默认表预留的档数**
 * （#80：[reservedGridRowsOf] / [reservedGridColsOf]），拖不出预留 ⇒ 底板撑不大 ⇒ 别颗不平移。
 * 本批行档放宽 [GridRowGrowthRows] 一格（用户 10-01 明示）：编辑页的钳制带比预留多一档，
 * 让用户能把条目再往下摆一格；列侧仍恒 0（读数块"横屏一行两颗"的定版不许被撬开）。
 * 重叠**只提示不禁止**（用户定的口径），
 * 提示把叠在一起的两枚容器点名，不静默。
 *
 * ## 提示语是背景，不占布局高度（本任务）
 * 操作说明三件套（`hud_edit_note` + 格边长读数 `hud_edit_page_cell_size` + 弱化标记
 * `hud_edit_hidden_entries_note`）以**水印层**呈现：一层 `matchParentSize()` 的纯 draw 层，
 * 排在可放范围底板与网格底纹之上、五枚容器之下，`drawBehind` 里一次 `drawText` 画完。
 * 它**不吃事件**（没有 pointerInput ⇒ 上面那条捕获层的命中区分派一字未改）、
 * **不参与兄弟测量**（matchParentSize ⇒ 五枚容器与操作栏的 Modifier 链一个字没动）。
 * 收益是真机量出来的（docs/plan/16「新发现的缺陷」1）：改前说明行 3 行高 112px + 它那档
 * 行间距 8px 把右 Dock 的可用带从 538px 压到 424px（对焦被裁 13px、防抖整颗跌出带外）；
 * 搬回背景后编辑页顶部避让 202px → ≈81px、带高 545px，右 Dock 拿回完整内容 526px。
 * 观感：颜色与字阶**逐字复用旧说明行那一档**（`WotaType.caption` + `WotaColor.textLo`，
 * contrast-audit 实测对 bg 3.84 / 对底板 hudScrim 3.83，过非正文 3:1 档），不是新造的淡色，
 * 所以"太淡看不见"不成立——它与改前那条前景说明行是同一档可读性，只是换了 z 序。
 * 只有**即时反馈**留前景：重叠警示与「已保存 / 已恢复默认」那类 `hint`
 * （干净基线里它们都是 0 行，一行都不多吃）。
 *
 * ## 保存语义
 * 改动先进内存草稿，**点「保存」才落 prefs**（录制页每次组合直读 prefs + 挂变更监听，所以立刻生效）；
 * 返回不保存就整批丢弃，文案里写明白了。「重置」两步确认（第一次只是武装，第二次才清），
 * 清完给一个**即时可重做**的「撤销」—— 靠的是重置前那一份编码串原样写回，不是内存里的手抄本。
 * 重置与撤销都连格子一起回默认（[HudLayoutTable.default] 的格子表是空的）。
 */
@Composable
@Suppress("LongMethod")
fun HudLayoutEditorScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext }
    val prefs = remember(app) { WotaSettings.of(app) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // ---- 草稿：进页时读已保存的那张表，「保存」之前不动 prefs，所以录制页不会被半成品改到
    var draft by remember(prefs) { mutableStateOf(WotaSettings.hudLayout(prefs)) }
    var saved by remember(prefs) { mutableStateOf(draft) }
    var hint by remember { mutableStateOf<String?>(null) }
    var resetArmed by remember { mutableStateOf(false) }
    var undoRaw by remember { mutableStateOf<String?>(null) }

    // ---- 数据源：开机默认参数（不接相机、不开传感器），标签与录制页默认档同一真源
    val params = remember(prefs) {
        WotaParams(CoroutineScope(Dispatchers.Unconfined)).also { WotaSettings.applyDefaults(prefs, it) }
    }
    var freeMb by remember { mutableLongStateOf(0L) }
    LaunchedEffect(app) { freeMb = runCatching { VideoStore(app).freeSpaceMb() }.getOrDefault(0L) }

    // ---- 可见条目：严格同步设置页「取景器常驻功能」勾选状态（未勾选控件不再出现在编辑页）
    val pillMask = WotaSettings.hudPills(prefs)
    val hudMask = WotaSettings.hudItems(prefs)
    val levelEnabled = WotaSettings.levelEnabled(prefs)
    val advancedOn = WotaSettings.advanced(prefs)
    val experimentalOn = WotaSettings.experimental(prefs)
    val editorTopButtonCount = if (experimentalOn) 5 else 4
    val isDefaultLayout = isP1DefaultRailsAndReadout(draft)
    val visibleEntries: Set<HudEntry> = remember(pillMask, hudMask, levelEnabled, advancedOn, isDefaultLayout) {
        hudVisibleEntriesFor(
            pillMask = pillMask,
            hudMask = hudMask,
            levelEnabled = levelEnabled,
            advancedOn = advancedOn,
            isDefaultLayout = isDefaultLayout
        )
    }
    // 兼容既有水印资源守卫：未勾选控件已不再出现在编辑页中，此处为空集
    val editorOnlyEntries: Set<HudEntry> = emptySet()
    val lensEntry = HudEntry.of(CamPill.LENS)

    // ---- 实测：安全盒尺寸与窗口原点、五枚卡片本体、每颗条目本体
    val zoneRects = remember(configuration.orientation) { mutableStateMapOf<HudZone, IntRect>() }
    val entryRects = remember { mutableStateMapOf<HudEntry, IntRect>() }
    val gridRects = remember { mutableStateMapOf<HudZone, IntRect>() }
    val entryHeights = remember { mutableStateMapOf<HudEntry, Int>() }

    var safeW by remember(configuration.orientation) { mutableIntStateOf(configuration.screenWidthDp) }
    var safeH by remember(configuration.orientation) { mutableIntStateOf(configuration.screenHeightDp) }
    var safeWPx by remember(configuration.orientation) { mutableIntStateOf(0) }
    var safeHPx by remember(configuration.orientation) { mutableIntStateOf(0) }
    val p1TallScreen = safeH >= 800
    // 与录制页完全一致的左右轨与读数规格（手机横屏 29dp 圆钮 / 42dp 步距 = 3×14dp；平板 40dp / 63dp = 3×21dp）
    val editorRailSpec = com.wotagei.cam.ui.design.HudRailSpec.unifiedFor(p1TallScreen)
    val editorReadoutSpec = com.wotagei.cam.ui.design.HudReadoutSpec.unifiedFor(p1TallScreen)
    // GCD 细网格单一单元格尺寸（手机 14×14dp / 平板 21×21dp），全站所有控件宽高皆为其精确整数倍
    val cellPx = finePageCellPx(p1TallScreen, density.density)
    val cellDp = finePageUnitDp(p1TallScreen)
    // ---- 提示语水印（文件头「提示语是背景」那一节）：原操作栏下那条常驻说明行整体搬进背景
    // 三份资源拼成同一段文字（与改前逐字同序同值），喂给下面 remember 住的 layout
    val noteMeasurer = rememberTextMeasurer()
    val noteText = stringResource(R.string.hud_edit_note) + " " +
        stringResource(R.string.hud_edit_page_cell_size, cellDp, cellDp) +
        if (editorOnlyEntries.isEmpty()) "" else " " + stringResource(R.string.hud_edit_hidden_entries_note)
    // 可用宽按安全区宽的固定比例推（理由见 [NOTE_WATERMARK_WIDTH_FRACTION]）：默认布局不压 Dock 卡
    val noteMaxWidthPx = with(density) { (safeW * NOTE_WATERMARK_WIDTH_FRACTION).dp.toPx() }
    // **每帧零分配**的关键一步：measure 与 layout 结果都钉在 remember 上。三个 key 一个都没漏——
    // 文字（含格边长读数与弱化标记进出）、可用宽（横竖屏 / 分屏 / 字号档让 safeW 变）、
    // measurer（自身随 fontScale 重建）。draw 里因此只做一次 drawText 与两次减法。
    // 颜色与字阶逐字复用旧说明行那一档 ⇒ 对比度与改前完全一致（audit：bg 3.84 / 底板 3.83）。
    val noteLayout = remember(noteMeasurer, noteText, noteMaxWidthPx) {
        noteMeasurer.measure(
            text = noteText,
            style = WotaType.caption.copy(color = WotaColor.textLo),
            constraints = Constraints(maxWidth = noteMaxWidthPx.roundToInt().coerceAtLeast(1))
        )
    }
    // 与录制页同一个"横屏"真源（定版：横屏永远同行）
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var originXPx by remember { mutableIntStateOf(0) }
    var originYPx by remember { mutableIntStateOf(0) }
    // 操作栏已移至屏幕正中央（不再占用顶部空间），顶部避让恒为 0；
    // 录制页真实顶栏右端固定按钮占用高度 topBarH = TopBarSpace（44dp），编辑页复用同一高度基准使左右轨、俯仰仪 100% 落在真实位置。
    val chromeAvoidDp = 0
    val topBarH = TopBarSpace.value.roundToInt()
    val bottomOuterPadDp = BottomBarOuterPadV.value.roundToInt()
    val dockBottomExtraDp = 18
    val dockBottomPadDp = bottomOuterPadDp + dockBottomExtraDp
    val dockCardH = zoneRects[HudZone.BOTTOM].dpHeightToDp(density)
    val dockStripH = if (dockCardH > 0) dockCardH + dockBottomPadDp
    else BottomBarSpaceFallback.value.roundToInt()
    val hudStripH = zoneRects[HudZone.READOUT].dpHeightToDp(density)
    val hudStripW = zoneRects[HudZone.READOUT].dpWidthToDp(density)
    val baseArea = HudAreaDp(
        width = safeW,
        height = safeH,
        topAvoidDp = topBarH,
        bottomAvoidDp = dockStripH
    )
    val dockCardW = zoneRects[HudZone.BOTTOM].dpWidthToDp(density)
    val readoutCount = draft.visibleOrderOf(HudZone.READOUT, visibleEntries).size
    val readoutPlan = remember(
        readoutCount, density.fontScale, safeW, dockCardW, dockStripH, hudStripW, isLandscape
    ) {
        planReadoutRow(
            readoutCount = readoutCount,
            fontScale = density.fontScale,
            safeWidthDp = safeW,
            dockWidthDp = if (dockCardW > 0) dockCardW else BottomDockWidthFallback.value.roundToInt(),
            dockStripDp = dockStripH,
            dockRowBaselineDp = dockBottomPadDp,
            endPadDp = HudEdgePad.value,
            dockGapDp = WotaSpace.s.value,
            landscape = isLandscape,
            readoutWidthDp = hudStripW
        )
    }
    val readoutArea = baseArea.copy(bottomAvoidDp = readoutPlan.bottomAvoidDp)
    val levelDockEntry = HudEntry.of(CamPill.LEVEL)
    val levelFromRightRail = levelEnabled &&
        levelDockEntry in visibleEntries &&
        levelDockEntry !in draft.pageCells &&
        draft.sourceZoneOf(levelDockEntry) == HudZone.RIGHT
    val rightArea = if (p1TallScreen) {
        baseArea.copy(topAvoidDp = 0, bottomAvoidDp = 0)
    } else if (isLandscape) {
        val levelExtraTop = if (levelFromRightRail) 50 else 0
        baseArea.copy(topAvoidDp = topBarH + levelExtraTop, bottomAvoidDp = 12)
    } else {
        baseArea.copy(
            topAvoidDp = topBarH + if (levelFromRightRail) 50 else 0,
            bottomAvoidDp = dockBottomAvoidDp(
                safeWidthDp = safeW,
                dockWidthDp = zoneRects[HudZone.RIGHT].dpWidthToDp(density),
                bottomDockWidthDp = dockCardW,
                bottomDockStripDp = dockStripH,
                fromEnd = true,
                readoutBottomDp = readoutPlan.bottomAvoidDp,
                readoutHeightDp = hudStripH,
            )
        )
    }
    val leftArea = if (p1TallScreen) {
        baseArea.copy(topAvoidDp = 0, bottomAvoidDp = 0)
    } else if (isLandscape) {
        val previewExtraTop = if (WotaSettings.defaultRenderMode(prefs) == RenderMode.GPU) 6 else 0
        baseArea.copy(topAvoidDp = topBarH + previewExtraTop, bottomAvoidDp = 12)
    } else {
        baseArea.copy(
            topAvoidDp = topBarH,
            bottomAvoidDp = dockBottomAvoidDp(
                safeWidthDp = safeW,
                dockWidthDp = zoneRects[HudZone.LEFT].dpWidthToDp(density),
                bottomDockWidthDp = dockCardW,
                bottomDockStripDp = dockStripH,
                fromEnd = false,
                readoutBottomDp = 0,
                readoutHeightDp = 0,
            )
        )
    }
    val perRow = readoutPlan.perRow
    // #74：网格解析的两份运行时输入。与录制页同一份构造（可见集 + 读数块一行几颗），
    // 两页的"格子 → 坐标"都只经 [HudLayoutTable.gridItems] 这一条，不许出现第二份算式。
    // #75 又添两份：**纵向格距**（从令牌推，与格子里住了谁无关）与**每颗的实测高**
    // （[HudEntryGrid] 回报的那份）。高条目吃掉几档就由这两个数现算——少了它们就静默退回
    // "行距取容器里最高那颗"那一档，而那正是把右 Dock 撑到 386dp、超出横屏 244dp 带高的模型。
    // 两条都是**无默认值的必传形参**（#69 铁律），漏挂直接编译不过。
    val gridPlan = HudGridPlan(
        visible = visibleEntries,
        readoutPerRow = perRow,
        rowPitchOf = { zone -> hudGridRowPitchPx(zone, density) },
        cellHeightOf = { entry -> entryHeights[entry] ?: 0 },
        // 2026-11-25 占格模型：每颗的固定占格（格 = 胶囊高；数值胶囊 3×1）
        spanOf = { entry -> gridSpanOf(entry) }
    )
    // ⚠ 拖拽处理器在 `pointerInput(Unit)` 里 ⇒ 那条协程用的**始终是创建那帧**的闭包，直接读上面的
    // [gridPlan] 就是读一份过期快照：转一次屏幕后 `readoutPerRow` 还停在上一副姿态那一档、设置页改过
    // 显隐后 `visible` 还是老集合，于是命中判定与松手写表都按旧格子算（#74 后果修复补的这条）。
    // 与上面那几条 `dragY`/`drop` 一样走 [rememberUpdatedState]：读的时候才取当前值。
    val liveGridPlan = rememberUpdatedState(gridPlan)

    /** 拖拽那一路读网格档的唯一出口：见上面 [liveGridPlan] 那条"闭包捕获过期快照"的说明 */
    fun planNow(): HudGridPlan = liveGridPlan.value

    /** 这一枚容器的**可放带**（钳制格子落点用），与它自己的 [HudZoneBox] 喂的是同一份 area */
    fun bandOf(zone: HudZone): Int = when (zone) {
        HudZone.LEFT -> zoneBandHeight(HudZone.LEFT, leftArea)
        HudZone.RIGHT -> zoneBandHeight(HudZone.RIGHT, rightArea)
        HudZone.READOUT -> zoneBandHeight(HudZone.READOUT, readoutArea)
        else -> 0
    }

    /** 读数块那枚容器的**可用内宽**（[planReadoutRow] 算出来的那一档，横方向没有滚动可取用） */
    fun roomOf(zone: HudZone): Int = if (zone == HudZone.READOUT) readoutPlan.roomWidthDp.toInt() else 0

    /**
     * 这一枚容器的**可放带纵向区间**（dp，安全区局部坐标；#80 的归属裁决读它）。
     * 喂进去的 area 与 [bandOf] / 那枚 [HudZoneBox] 用的是同一份，所以"带"这一件事只有一个数。
     */
    fun bandYOf(zone: HudZone): IntRange = zoneBandYRange(
        zone,
        when (zone) {
            HudZone.LEFT -> leftArea
            HudZone.RIGHT -> rightArea
            HudZone.READOUT -> readoutArea
            else -> baseArea
        },
        // 与 [dropContainer] / [placementOf] 同一条：只有顶栏吃操作栏下缘这条下限，其余传 0。
        // 三处必须同值，否则"拖过头"与"真要跨容器"判的不是同一条带（#80 那条分叉）
        topZoneMinYDp = if (zone == HudZone.TOP) chromeAvoidDp else 0
    )

    // ---- 拖拽态。位移只在 draw 阶段与 ghost 的 offset 里用，所以是快照状态但只在绘制期读
    var dragEntry by remember { mutableStateOf<HudEntry?>(null) }
    var dragZone by remember { mutableStateOf<HudZone?>(null) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    var dragShift by remember { mutableStateOf(Offset.Zero) }
    var dragPointer by remember { mutableStateOf(Offset.Zero) }
    var ghostSize by remember { mutableStateOf(IntSize.Zero) }
    var dragTopAction by remember { mutableStateOf<HudTopAction?>(null) }
    var lensMagnetActive by remember { mutableStateOf(false) }
    var dockRotateVisible by remember { mutableStateOf(false) }
    var dockRotateTick by remember { mutableIntStateOf(0) }
    var actionBarRectWin by remember { mutableStateOf<IntRect?>(null) }
    val topActionRects = remember { mutableStateMapOf<HudTopAction, IntRect>() }

    /** 窗口坐标 → 安全区局部坐标（位置表存的就是这一套，与录制页 [HudAreaDp] 同一参考） */
    fun local(rect: IntRect?): IntRect? = rect?.let {
        IntRect(it.left - originXPx, it.top - originYPx, it.right - originXPx, it.bottom - originYPx)
    }

    fun toDpRect(rect: IntRect?): HudRectDp? = local(rect)?.let {
        HudRectDp(
            pxToDp(it.left.toFloat(), density.density),
            pxToDp(it.top.toFloat(), density.density),
            pxToDp(it.right.toFloat(), density.density),
            pxToDp(it.bottom.toFloat(), density.density)
        )
    }

    /**
     * 每次都现算（不是组合期算好的一份快照）：拖拽处理器里的 `pointerInput` 闭包捕获的是**创建那帧**
     * 的实例，容器一挪、条目一改，快照就过期了，命中判定会指着老位置。
     */
    fun zoneRectsDp(): Map<HudZone, HudRectDp> = buildMap {
        HudZone.ALL.forEach { z -> toDpRect(zoneRects[z])?.let { put(z, it) } }
    }
    val overlaps = overlappingZones(zoneRectsDp())

    /**
     * 指针压住的是哪一颗条目（**拖拽的唯一命中裁决**，#74 后果修复）。
     *
     * 老写法是 `entryRects.keys.firstOrNull { 它的 rect 压住 }`——`keys` 的迭代序 = 各颗**回报矩形的先后**，
     * 与渲染顺序无关。每颗各占一格时那没问题（压住的至多一颗）；**一枚格子里住两颗**（右 Dock 那对
     * S2-2B 并排）之后必须给一个与回报顺序无关的答案，所以裁决搬进纯函数 [entryHitIndex]：
     * ① 候选取"压住指针的那些颗"，按**表里的渲染序**（[HudLayoutTable.allEntries]）数，不数 map 的序；
     * ② 一颗都不压住时，只补"配对格中间那道行距"这一档：把候选放宽到**同一格那几颗的并集矩形**
     *    （≥2 颗的格才补，所以单颗格子的落点判据与改前逐字相同），按 x 落在哪一颗上取中心最近的那颗；
     * ③ 还不算 ⇒ 返回 null，这一指按"拖整枚容器"处理（与改前同一条语义）。
     */
    /**
     * 指针 → 这一帧的落点格子（**跟手预览与松手写表共用这一条**，两处各算一次就会差半格）。
     *
     * 返回 null 的三种情况都按"不吸附、只换顺序"处理：① 目标不是网格容器；② 这一帧还没量到网格节点
     * （进页首帧，与 `dockStripH` 那一套两轮收敛同一手法）；③ 列长反解出 0。
     *
     * **列**长仍从网格节点的实测矩形**除回来**（渲染层的正算式是 [gridSizePx]，这里就是它的逆
     * [gridPitchOf]；[snapGridPitchPx] 只透出它算的那一轴）；
     * **行**距不除回来（#75）：高条目吃掉几档之后 `网格高 ÷ 行数` 已经不是行距了，除回来会把格子
     * 算矮，于是"预览框画在一格、松手落到另一格"。纵向恒取 [hudGridRowPitchPx]——与渲染层、
     * 与 [HudLayoutTable.gridItems] 里推默认行的那一个数，三处同一个来源。
     * 空容器（一列都没有）时列长退回"被拖那颗自己的实测宽 + 行距"，因为那一刻列长只能由它撑。
     */
    fun snapOf(dragged: HudEntry?): GridSnap? {
        val entry = dragged ?: return null
        val pointer = HudPointPx(dragPointer.x.roundToInt(), dragPointer.y.roundToInt())
        val pointerDp = HudPointDp(pxToDp(pointer.x.toFloat(), density.density), pxToDp(pointer.y.toFloat(), density.density))
        val source = draft.sourceZoneOf(entry)
        // #80 根因 3：指针离开底板矩形却还在自己带里时**不许**改归属（真机那条"蓝牙掉进读数块"）
        val zone = dropZoneOf(
            pointer = pointerDp,
            source = source,
            sourceCard = toDpRect(zoneRects[source]),
            sourceBandY = bandYOf(source),
            hitAtPointer = zoneAt(pointerDp, zoneRectsDp())
        )
        if (!zone.isGrid) return null
        val rect = gridRects[zone] ?: return null
        val plan = planNow()
        val anchor = GridAnchor(zone, draft.defaultGridOf(zone, plan))
        val gapPx = with(density) { hudGridGap(zone).roundToPx() }
        // 2026-11-25 占格模型：格步进 = 胶囊高 + 一道格距（[hudGridRowPitchPx] 那份，与住户无关），
        // 宽高同一档 ⇒ 不再从网格实测矩形逆算列长（列宽固定了，逆算只会把"用户摆出第二列"请回来）
        val cellPitchPx = hudGridRowPitchPx(zone, density)
        if (cellPitchPx <= 0) return null
        val pitch = HudSizePx(cellPitchPx, cellPitchPx)
        val span = plan.spanOf(entry)
        val box = gridBoxOf(
            zone = zone,
            pitchXDp = pxToDp(cellPitchPx.toFloat(), density.density),
            pitchYDp = pxToDp(cellPitchPx.toFloat(), density.density),
            bandHeightDp = bandOf(zone),
            roomWidthDp = roomOf(zone),
            // #80：落点只许在默认表预留的格数里 ⇒ 底板永远撑不大自然就平移不了别人。
            // 本批：行档再放宽 [GridRowGrowthRows] 一格（用户 10-01 明示），列侧仍 0
            reservedRows = reservedGridRowsOf(anchor, plan.spanOf),
            reservedCols = reservedGridColsOf(anchor, plan.spanOf),
            rowGrowth = GridRowGrowthRows,
            colGrowth = 0
        )
        val origin = HudPointPx(rect.left - originXPx, rect.top - originYPx)
        val colFromEnd = gridColFromEndOf(zone)
        // 钳制与让位吃的都是**整块**：起始格钳到 `带格数 − 占格`，候选块还要整块在带内
        val wanted = clampCellToBox(
            cellAtPointer(pointer, origin, pitch, rect.width, gapPx, colFromEnd),
            box, span
        )
        // 落点裁决与写表**读同一条路**（[HudLayoutTable.placeEntryAt] 的网格支）：
        // 目标块空着就落、被占就就近找空格。2026-11-25 起**不再有交换**，同容器/跨容器同一条裁决。
        // `rows`/`cols` 必须与写表侧逐字同源（[GridRowHardCap] / [gridColsCapOf]），
        // 否则带被占满时会"预览画一格、松手落另一格"（r2_rootcause §二 同类隐患 4）。
        val cell = cellDropOf(
            wanted = wanted,
            residents = draft.residentsOf(zone, plan),
            self = entry,
            spanOf = plan.spanOf,
            cols = gridColsCapOf(zone),
            rows = GridRowHardCap
        ).dropped
        return GridSnap(
            zone = zone,
            cell = cell,
            origin = origin,
            pitch = pitch,
            gapPx = gapPx,
            span = span,
            gridWidthPx = rect.width,
            colFromEnd = colFromEnd
        )
    }

    val wPxNow = if (safeWPx > 0) safeWPx else with(density) { safeW.dp.roundToPx() }
    val hPxNow = if (safeHPx > 0) safeHPx else with(density) { safeH.dp.roundToPx() }
    val fineLeftInsetPx = with(density) { HudEdgePad.roundToPx() }
    val gridOrigin = finePageGridOriginPx(wPxNow, hPxNow, fineLeftInsetPx, cellPx)
    val fineBox = editorFineGridBox(wPxNow, hPxNow, cellPx, gridOrigin)
    val effectiveFineCells = resolveEditorFineCells(
        draft = draft,
        visibleEntries = visibleEntries,
        wPx = wPxNow,
        hPx = hPxNow,
        cellPx = cellPx,
        origin = gridOrigin,
        tallScreen = p1TallScreen,
        isLandscape = isLandscape,
        topButtonsCount = editorTopButtonCount
    )
    val topActionCellsNow = effectiveTopActionCells(draft, fineBox, experimentalOn, p1TallScreen)
    val settingsCellNow = fixedSettingsCellOf(fineBox, p1TallScreen)
    val showLensNow = lensEntry in visibleEntries && draft.pageCellOf(lensEntry) == null
    val dockCellNow = effectiveDockFineCell(draft, fineBox, showLensNow, p1TallScreen)
    val dockSpanNow = fineDockSpanOf(showLensNow, draft.dockRotationDeg, p1TallScreen)
    val dockBlockAt = pageCellOffsetPx(dockCellNow, cellPx, gridOrigin)
    val dockBlockRectPx = IntRect(
        dockBlockAt.x,
        dockBlockAt.y,
        dockBlockAt.x + dockSpanNow.cols * cellPx,
        dockBlockAt.y + dockSpanNow.rows * cellPx
    )
    val detachPadPx = with(density) { 20.dp.toPx() }
    val attachPadPx = with(density) { 28.dp.toPx() }
    val liveLensMagnet = rememberUpdatedState(
        LensMagnetConfig(
            currentlyInDock = showLensNow,
            left = dockBlockRectPx.left.toFloat(),
            top = dockBlockRectPx.top.toFloat(),
            right = dockBlockRectPx.right.toFloat(),
            bottom = dockBlockRectPx.bottom.toFloat(),
            detachPadPx = detachPadPx,
            attachPadPx = attachPadPx
        )
    )
    val defaultFineCellsNow = resolveEditorDefaultFineCells(
        visibleEntries = visibleEntries,
        wPx = wPxNow,
        hPx = hPxNow,
        cellPx = cellPx,
        origin = gridOrigin,
        tallScreen = p1TallScreen,
        isLandscape = isLandscape,
        topButtonsCount = editorTopButtonCount
    )
    val defaultTopActionCellsNow = defaultTopActionCellsOf(fineBox, experimentalOn, p1TallScreen)
    // 拖拽协程（pointerInput(Unit)）生命周期跨多帧，须通过 rememberUpdatedState 读取最新细网格快照，
    // 避免首帧 safeWPx=0 或多次拖拽后落点算式读到过期位置表。
    val liveFineSnapState = rememberUpdatedState(
        FineEditorSnapState(
            wPx = wPxNow,
            hPx = hPxNow,
            cellPx = cellPx,
            origin = gridOrigin,
            effectiveCells = effectiveFineCells,
            topActionCells = topActionCellsNow,
            dockCell = dockCellNow,
            dockSpan = dockSpanNow,
            showLens = showLensNow,
            tallScreen = p1TallScreen,
            experimentalOn = experimentalOn,
            defaultCells = defaultFineCellsNow,
            defaultTopActionCells = defaultTopActionCellsNow
        )
    )

    val liveVisibleEntries = rememberUpdatedState(visibleEntries)
    fun entryAtPointer(px: Int, py: Int): HudEntry? {
        val visibleNow = liveVisibleEntries.value
        // [entryHitIndex] 吃的候选区间与候选颗必须同长同序；`inside` 是靠 rect 筛出来的，所以那颗一定有 rect
        val spansOf = { list: List<HudEntry> -> list.map { e -> val r = local(entryRects[e])!!; r.left until r.right } }
        val inside = draft.allEntries().filter { it in visibleNow && local(entryRects[it]).containsPoint(px, py) }
        if (inside.size == 1) return inside.first()
        if (inside.size > 1) return inside.getOrNull(entryHitIndex(spansOf(inside), px))
        for (zone in HudZone.ALL) {
            if (!zone.isGrid) continue
            for ((_, group) in draft.gridItems(zone, planNow()).groupBy { it.cell }) {
                val rects = group.mapNotNull { local(entryRects[it.entry]) }
                if (rects.size < 2) continue
                val inBox = py in rects.minOf { it.top } until rects.maxOf { it.bottom } &&
                    px in rects.minOf { it.left } until rects.maxOf { it.right }
                if (!inBox) continue
                return group.getOrNull(
                    entryHitIndex(rects.map { it.left until it.right }, px)
                )?.entry
            }
        }
        // 宽松边界容错（±8dp）：按在读数小字或圆钮边缘轻微偏移时仍稳抓单颗控件，
        // 避免轻易漏掉单颗而退化成拖动整块容器（选中心点距离最近者）。
        val slopPx = with(density) { 8.dp.roundToPx() }
        val near = draft.allEntries().mapNotNull { e ->
            if (e !in visibleNow) return@mapNotNull null
            val r = local(entryRects[e]) ?: return@mapNotNull null
            if (px in (r.left - slopPx) until (r.right + slopPx) &&
                py in (r.top - slopPx) until (r.bottom + slopPx)
            ) {
                val dx = px - (r.left + r.right) / 2
                val dy = py - (r.top + r.bottom) / 2
                e to (dx * dx + dy * dy)
            } else null
        }.minByOrNull { it.second }?.first
        if (near != null) return near
        // 兜底：若条目实测矩形暂未回报或与布局矩形偏差，按细网格块矩形（cells × cellPx）命中
        val st = liveFineSnapState.value
        if (st.cellPx > 0) {
            return st.effectiveCells
                .filterKeys { it in visibleNow }
                .mapNotNull { (e, c) ->
                    if (c.isDefault) return@mapNotNull null
                    val at = pageCellOffsetPx(c, st.cellPx, st.origin)
                    val sp = finePageSpanOf(e, st.tallScreen)
                    val l = at.x
                    val t = at.y
                    val r = l + sp.cols * st.cellPx
                    val b = t + sp.rows * st.cellPx
                    if (px >= l && px < r && py >= t && py < b) {
                        val dx = px - (l + r) / 2
                        val dy = py - (t + b) / 2
                        e to (dx * dx + dy * dy)
                    } else null
                }
                .minByOrNull { it.second }?.first
        }
        return null
    }

    fun topActionAt(px: Int, py: Int): HudTopAction? {
        for (action in HudTopAction.ALL) {
            val r = local(topActionRects[action]) ?: continue
            if (r.containsPoint(px, py)) return action
        }
        val slopPx = with(density) { 6.dp.roundToPx() }
        return HudTopAction.ALL.mapNotNull { action ->
            val r = local(topActionRects[action]) ?: return@mapNotNull null
            if (px in (r.left - slopPx) until (r.right + slopPx) &&
                py in (r.top - slopPx) until (r.bottom + slopPx)
            ) {
                val dx = px - (r.left + r.right) / 2
                val dy = py - (r.top + r.bottom) / 2
                action to (dx * dx + dy * dy)
            } else null
        }.minByOrNull { it.second }?.first
    }

    fun dockLocalRectNow(): IntRect {
        val st = liveFineSnapState.value
        val at = pageCellOffsetPx(st.dockCell, st.cellPx, st.origin)
        return IntRect(
            at.x,
            at.y,
            at.x + st.dockSpan.cols * st.cellPx,
            at.y + st.dockSpan.rows * st.cellPx
        )
    }

    /**
     * 全屏 GCD 细网格吸附（默认态与自定义态所有控件均独立解耦）：
     * 委托给文件级辅助函数 [computePageSnap]，避免在组合体前置位置额外引入 `pageGridBoxOf`
     * 干扰 `HudEditNoteWatermarkTest` 的 z 序扫描。
     */
    fun pageSnapOf(dragged: HudEntry?): PageGridSnap? {
        val entry = dragged ?: return null
        return computePageSnap(entry, dragPointer, liveFineSnapState.value)
    }

    fun topActionSnapOf(action: HudTopAction?): PageGridSnap? {
        val a = action ?: return null
        return computeTopActionSnap(a, dragPointer, liveFineSnapState.value)
    }

    fun dockSnapOf(): PageGridSnap? = computeDockSnap(liveFineSnapState.value, dragShift)

    /**
     * 松手写表：任意单颗控件均按全屏「图标与网格对齐」直接落位到整屏网格格位 [HudPageCell]，
     * 控件可在整屏网格内随心摆放，互不推挤。镜头拖进底 Dock 磁吸区则吸附回底栏 3 槽。
     */
    fun dropEntry() {
        val entry = dragEntry ?: return
        val st = liveFineSnapState.value
        if (entry == lensEntry) {
            val m = liveLensMagnet.value
            val inMagnet = isLensInDockMagnet(
                pointerX = dragPointer.x,
                pointerY = dragPointer.y,
                dockL = m.left,
                dockT = m.top,
                dockR = m.right,
                dockB = m.bottom,
                currentlyInDock = m.currentlyInDock,
                detachPadPx = m.detachPadPx,
                attachPadPx = m.attachPadPx
            )
            if (inMagnet) {
                val attached = draft.withPageCell(lensEntry, HudPageCell.DEFAULT)
                if (st.wPx > 0 && st.hPx > 0 && st.cellPx > 0) {
                    val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
                    val span = fineDockSpanOf(true, attached.dockRotationDeg, st.tallScreen)
                    val wantDock = effectiveDockFineCell(attached, box, showLens = true, tallScreen = st.tallScreen)
                    val occupied = occupiedInFineState(st, box, excludeEntry = lensEntry, excludeTopAction = null, excludeDock = true)
                    val safeDock = fineBlockDropOf(wantDock, span, occupied, box)
                    val defDock = defaultDockFineCellOf(box, showLens = true, rotationDeg = attached.dockRotationDeg, tallScreen = st.tallScreen)
                    draft = if (safeDock == defDock) {
                        attached.withDockPageCell(HudPageCell.DEFAULT)
                    } else {
                        attached.withDockPageCell(safeDock)
                    }
                } else {
                    draft = attached
                }
            } else {
                val pageSnap = computePageSnap(entry, dragPointer, st)
                if (pageSnap != null) {
                    val target = if (pageSnap.cell == st.defaultCells[entry]) HudPageCell.DEFAULT else pageSnap.cell
                    draft = draft.withPageCell(entry, target)
                }
            }
            return
        }
        val pageSnap = pageSnapOf(entry)
        if (pageSnap != null) {
            val target = if (pageSnap.cell == st.defaultCells[entry]) HudPageCell.DEFAULT else pageSnap.cell
            draft = draft.withPageCell(entry, target)
        }
    }

    /**
     * 整枚容器落位：
     * - 顶栏 3 颗功能钮（STANCE/MARKER/SPLIT）：落到细网格 3×3 格（避让设置禁区与所有控件）；
     * - 底 Dock：落到细网格自由格位（避让所有控件与设置禁区），落位后显示 3 秒旋转按钮；
     * - 其余旧容器保持原逻辑。
     */
    fun dropContainer(zone: HudZone) {
        if (zone == HudZone.TOP && dragTopAction != null) {
            val action = dragTopAction ?: return
            val snap = topActionSnapOf(action) ?: return
            val target = if (snap.cell == liveFineSnapState.value.defaultTopActionCells[action]) HudPageCell.DEFAULT else snap.cell
            draft = draft.withTopActionCell(action, target)
            return
        }
        if (zone == HudZone.BOTTOM) {
            val snap = dockSnapOf() ?: return
            val st = liveFineSnapState.value
            val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
            val defDock = defaultDockFineCellOf(box, showLens = st.showLens, rotationDeg = draft.dockRotationDeg, tallScreen = st.tallScreen)
            val target = if (snap.cell == defDock) HudPageCell.DEFAULT else snap.cell
            draft = draft.withDockPageCell(target)
            dockRotateVisible = true
            dockRotateTick++
            return
        }
        val rect = local(zoneRects[zone]) ?: return
        // 落位区域必须与渲染侧同一个选择（Y54）：两枚竖 Dock 各读自己的避让账，读数块读
        // readoutArea（y 带让开底栏），其余三枚读基础区。统一用 baseArea 会让读数块拖到
        // 边界时入档 y 落在渲染不允许的位置（松手所见与重开后的位置分叉）。
        val area = dropAreaFor(zone, baseArea, leftArea, rightArea, readoutArea)
        val w = pxToDp(rect.width.toFloat(), density.density)
        val h = pxToDp(rect.height.toFloat(), density.density)
        val x = pxToDp(rect.left.toFloat(), density.density) + pxToDp(dragShift.x, density.density)
        val y = pxToDp(rect.top.toFloat(), density.density) + pxToDp(dragShift.y, density.density)
        // 只有顶栏这一枚吃"操作栏下缘"这条绝对定位下限（其余四枚传 0，与录制页同值）
        val clamped = clampZonePos(
            zone, x, y, w, h, area,
            topZoneMinYDp = if (zone == HudZone.TOP) chromeAvoidDp else 0
        )
        draft = draft.withZonePos(zone, clamped.xDp, clamped.yDp)
    }

    val editorMotion = LocalMotion.current
    val dockRotateAlpha by animateFloatAsState(
        targetValue = if (dockRotateVisible) 1f else 0f,
        animationSpec = editorMotion.float,
        label = "hudEditorDockRotate"
    )
    LaunchedEffect(dockRotateTick, dockRotateVisible) {
        if (dockRotateVisible) {
            delay(3000)
            dockRotateVisible = false
        }
    }
    LaunchedEffect(dragZone, dragEntry, dragTopAction) {
        if (dragZone != null || dragEntry != null || dragTopAction != null) {
            dockRotateVisible = false
        }
    }

    /** 取位移的 getter：交给 [HudZoneBox] 在 graphicsLayer 块里读，拖动期间不重组整页 */
    fun shiftXOf(zone: HudZone): () -> Float = { if (dragZone == zone) dragShift.x else 0f }
    fun shiftYOf(zone: HudZone): () -> Float = { if (dragZone == zone) dragShift.y else 0f }

    // 「腰」的绘制材料：组合期各 remember 一次，每帧只 reset + 追加（审查 S3-4 那条纪律）
    val link = remember { Path() }
    val linkEdge = remember(density) {
        Stroke(width = with(density) { WotaStroke.hairline.toPx() }, cap = StrokeCap.Round)
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
    ) {
        // ---- 安全区：与录制页保持完全一致的纵向安全区 + 左右对称贴边，所见即所得
        Box(
            Modifier
                .matchParentSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)
                        .union(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                )
                .onSizeChanged {
                    if (it.width != safeWPx) safeWPx = it.width
                    if (it.height != safeHPx) safeHPx = it.height
                    val w = with(density) { it.width.toDp().value.roundToInt() }
                    val h = with(density) { it.height.toDp().value.roundToInt() }
                    if (w != safeW) safeW = w
                    if (h != safeH) safeH = h
                }
                .onGloballyPositioned { coords ->
                    val p = coords.positionInWindow()
                    val nx = p.x.toInt()
                    val ny = p.y.toInt()
                    if (nx != originXPx) originXPx = nx
                    if (ny != originYPx) originYPx = ny
                }
        ) {
            // 一层极淡的描边把"可放范围"画出来，用的还是 wotaCard 那套令牌，不新造观感值
            // （card 是 Dp 件位值 24dp，要 Shape 就地包）。
            // 2026-12-21 P1 皮肤级映射：保留 wotaCard( 底板（HudEditNoteWatermarkTest 的 z 序针），
            // 其上叠一层 glassUltra 玻璃令牌（tint/白 20% 描边/1vp 顶高光），不改布局与命中。
            Box(
                Modifier
                    .matchParentSize()
                    .wotaCard(RoundedCornerShape(WotaShape.card))
                    .wotaGlass(tier = WotaGlass.ultra, shape = RoundedCornerShape(WotaShape.card))
            )
            // ---- P1（docs/plan/17 §六）：整页网格的**只读**描边。三条硬约束：
            // ① 只进 draw 阶段——这一层没有内容、没有布局参数、没有命中区（捕获层在更下面那枚
            //    `pointerInput` Box 上，一个字没动 ⇒ 拖动行为与改前逐像素相同）；
            // ② 必须排在五枚容器**之下**：写在它们之前，"先画线后画内容"就是这句话本身，格线不会
            //    盖住落点描边 / 「腰」/ ghost（那三样在更靠上的两层）；
            // ③ 描边复用既有令牌：宽度与圆头那一档**逐字取落点描边那枚 [linkEdge]**
            //    （它本身就是 [WotaStroke.hairline] 那一档，没有新观感值），颜色取 acrylicBorder
            //    ——与 wotaCard 的边框同一个色，画在安全区底衬之上是一张极淡的格网。
            //    注：drawLine 在 1.5.x 只有 strokeWidth/cap 两个形参（没有 DrawStyle 那个），
            //    所以从 [linkEdge] 上把宽度与圆头读出来，而不是另算一遍 hairline.toPx()。
            // 格边长与列/行数全部来自纯函数（[pageCellPx] / [pageGridBoxOf]），P3 的落点算式读同一条。
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        // GCD 细网格横跨画面内外自由铺开（无需对齐画面上下左右边缘），
                        // 主线每 3 细格（= 1 颗默认工具圆钮 42/63dp 步距）略亮，次线极轻辅助精调。
                        val box = pageGridBoxOf(size.width.toInt(), size.height.toInt(), cellPx, gridOrigin.x, gridOrigin.y)
                        val startCol = -1
                        val endCol = box.cols + 2
                        for (col in startCol..endCol) {
                            val x = gridOrigin.x + col * cellPx.toFloat()
                            if (x < -1f || x > size.width + 1f) continue
                            val isMajor = col % FineGridMajorStepCells == 0
                            drawLine(
                                Color.White.copy(alpha = if (isMajor) 0.13f else 0.055f),
                                Offset(x, 0f),
                                Offset(x, size.height),
                                strokeWidth = linkEdge.width,
                                cap = linkEdge.cap
                            )
                        }
                        val startRow = -1
                        val endRow = box.rows + 2
                        for (row in startRow..endRow) {
                            val y = gridOrigin.y + row * cellPx.toFloat()
                            if (y < -1f || y > size.height + 1f) continue
                            val isMajor = row % FineGridMajorStepCells == 0
                            drawLine(
                                Color.White.copy(alpha = if (isMajor) 0.13f else 0.055f),
                                Offset(0f, y),
                                Offset(size.width, y),
                                strokeWidth = linkEdge.width,
                                cap = linkEdge.cap
                            )
                        }
                        drawContent()
                    }
            )
            // ---- 提示语水印层（文件头「提示语是背景」那一节）：说明行走背景的唯一落点
            // 为什么画在网格之上、容器之下：水印字（textLo 40% 白）比 acrylicBorder 那档格线
            // （15% 白）亮，压在格线后面会让笔画上爬满细亮丝；反过来字盖线，线只在笔画间隙断一下。
            // 四条硬约束（一条都不许破，HudEditNoteWatermarkTest 逐条钉着）：
            // ① 只 draw、不吃事件：本层没有 pointerInput、没有内容 ⇒ 全屏捕获层的命中区分派
            //    一字未改（它在更下面那枚 matchParentSize Box 上，z 序与命中都不经过这里）；
            // ② matchParentSize ⇒ 不参与兄弟测量：五枚容器、操作栏、可放范围盒的 Modifier 链
            //    一个字没动，删掉的只有文案区那 120px 高度（说明行 112px + 它那档行间距 8px）；
            // ③ 每帧零分配：[noteLayout] 由 remember 钉住，本 lambda 里没有 measure、没有 remember，
            //    只有一次 drawText 与两次减法（Offset 是值类型，不落堆）；
            // ④ 居中画在安全区里：默认布局下正好落在左右两枚 Dock 之间的空列（宽度理由见
            //    [NOTE_WATERMARK_WIDTH_FRACTION]）。measure 得到的宽度已经排好版，这里只定位。
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val noteW = noteLayout.size.width
                        val noteH = noteLayout.size.height
                        if (noteW <= 0 || noteH <= 0) return@drawBehind
                        // 水印放在屏幕中腹偏下（避开居中悬浮的「返回/保存/恢复默认」操作栏），
                        // 不碰底栏与左右 Dock，可读性更佳。
                        val topY = (size.height * 0.56f - noteH / 2f).coerceIn(0f, (size.height - noteH).coerceAtLeast(0f))
                        drawText(
                            textLayoutResult = noteLayout,
                            topLeft = Offset(
                                ((size.width - noteW) / 2f).coerceAtLeast(0f),
                                topY
                            )
                        )
                    }
            )
            val ctx = editorCtx(
                prefs = prefs,
                params = params,
                freeMb = freeMb,
                entryRects = entryRects,
                gridRects = gridRects,
                entryHeights = entryHeights,
                // 与录制页同一条预留账（原散写的 66f 已收拢成 core 的 TOP_BAR_CHROME_RESERVE_DP）
                capacityRoomDp = (safeW - TOP_BAR_CHROME_RESERVE_DP).coerceAtLeast(1f),
                hiddenEntry = dragEntry
            )
            // ---- 全控件独立解耦细网格层：默认状态与自定义状态均 100% 落于 GCD 细网格格位，
            // 拖动任意 1 颗控件时，其余所有控件坐标纹丝不动（零自动填补、零连坐位移）。
            // 保留一枚空占位 HudZoneBox 维持水印 z 序锚点；真实底 Dock 改由下方细网格自由定位。
            HudZoneBox(
                zone = HudZone.BOTTOM,
                placement = ZonePlacement.DEFAULT,
                area = baseArea,
                nativeTopMinDp = 0,
                onCardRect = {}
            ) {}
            // 右上固定设置钮（3×3 细格，不可拖动，右上角带锁标识）
            val settingsAt = pageCellOffsetPx(settingsCellNow, cellPx, gridOrigin)
            EditorTopActionTile(
                image = Icons.Outlined.Settings,
                description = stringResource(R.string.cam_settings),
                cellPx = cellPx,
                locked = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(settingsAt.x, settingsAt.y) }
            )
            // 右上 4 颗可拖动功能钮（选择技 / 站位提示 / 站位线 / 分屏），默认与设置钮成一行
            HudTopAction.ALL.forEach { action ->
                if (!experimentalOn && action == HudTopAction.SPLIT) return@forEach
                val cell = topActionCellsNow[action] ?: return@forEach
                val at = pageCellOffsetPx(cell, cellPx, gridOrigin)
                val actionImage = when (action) {
                    HudTopAction.SKILL -> Icons.Default.List
                    HudTopAction.STANCE -> Icons.Outlined.Accessibility
                    HudTopAction.MARKER -> Icons.Outlined.ViewWeek
                    HudTopAction.SPLIT -> Icons.Outlined.Splitscreen
                }
                val actionDesc = when (action) {
                    HudTopAction.SKILL -> stringResource(R.string.skill_picker_entry)
                    HudTopAction.STANCE -> "站位提示"
                    HudTopAction.MARKER -> stringResource(R.string.cam_marker)
                    HudTopAction.SPLIT -> stringResource(R.string.cam_split)
                }
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(at.x, at.y) }
                        .alpha(if (dragTopAction == action) 0f else 1f)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            val r = IntRect(
                                b.left.roundToInt(),
                                b.top.roundToInt(),
                                b.right.roundToInt(),
                                b.bottom.roundToInt()
                            )
                            if (topActionRects[action] != r) topActionRects[action] = r
                        }
                ) {
                    EditorTopActionTile(
                        image = actionImage,
                        description = actionDesc,
                        cellPx = cellPx
                    )
                }
            }
            // 真实底 Dock（细网格自由定位 + 90° 逆时针旋转占格重算 + 镜头双向磁吸）
            val dockBoxW = with(density) { (dockSpanNow.cols * cellPx).toDp() }
            val dockBoxH = with(density) { (dockSpanNow.rows * cellPx).toDp() }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(dockBlockAt.x, dockBlockAt.y) }
                    .size(dockBoxW, dockBoxH)
                    .graphicsLayer {
                        if (dragZone == HudZone.BOTTOM) {
                            translationX = dragShift.x
                            translationY = dragShift.y
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                HudBottomZone(
                    showLens = showLensNow,
                    ctx = ctx,
                    drag = null,
                    rotationDeg = draft.dockRotationDeg,
                    lensMagnetHighlight = if (dragEntry == lensEntry && lensMagnetActive) 1f else 0f,
                    lensDetaching = dragEntry == lensEntry && showLensNow,
                    lensSlotAlpha = if (dragEntry == lensEntry && showLensNow) 0f else 1f
                )
            }
            CompositionLocalProvider(
                com.wotagei.cam.ui.design.LocalHudRailSpec provides editorRailSpec,
                com.wotagei.cam.ui.design.LocalHudReadoutSpec provides editorReadoutSpec
            ) {
                effectiveFineCells.forEach { (entry, pageCell) ->
                    if (entry in visibleEntries && !pageCell.isDefault) {
                        val at = pageCellOffsetPx(pageCell, cellPx, gridOrigin)
                        val span = finePageSpanOf(entry, p1TallScreen)
                        val boxW = with(density) { (span.cols * cellPx).toDp() }
                        val boxH = with(density) { (span.rows * cellPx).toDp() }
                        val isLeftAligned = entry.kind == HudEntryKind.READOUT ||
                            entry.pill == CamPill.SIZE ||
                            entry.pill == CamPill.STORAGE
                        val boxAlignment = if (isLeftAligned) Alignment.CenterStart else Alignment.Center
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(at.x, at.y) }
                                .size(boxW, boxH),
                            contentAlignment = boxAlignment
                        ) {
                            if (entry.pill == CamPill.LEVEL) {
                                Box(
                                    Modifier
                                        .wrapContentSize(unbounded = true, align = Alignment.CenterEnd)
                                        .then(ctx.anchorOf(entry))
                                        .alpha(if (dragEntry == entry) 0f else 1f)
                                ) {
                                    com.wotagei.cam.ui.widget.AttitudeCard(
                                        roll = ctx.roll,
                                        pitch = ctx.pitch,
                                        enabled = true,
                                        card = true
                                    )
                                }
                            } else if (entry.pill == CamPill.LENS) {
                                EditorLensTile(
                                    label = ctx.lensLabel,
                                    subLabel = ctx.lensSubLabel,
                                    modifier = Modifier
                                        .size(
                                            with(density) { (cellPx * 3.5f).toDp() },
                                            with(density) { (cellPx * 3.15f).toDp() }
                                        )
                                        .then(ctx.anchorOf(entry))
                                        .alpha(if (dragEntry == entry) 0f else 1f)
                                )
                            } else {
                                val tier = if (entry.kind == HudEntryKind.PILL &&
                                    entry.pill != CamPill.SIZE && entry.pill != CamPill.STORAGE
                                ) {
                                    com.wotagei.cam.ui.design.WotaChipTier.Dock
                                } else {
                                    chipTierFor(draft.sourceZoneOf(entry))
                                }
                                HudEntryItem(
                                    entry = entry,
                                    ctx = ctx,
                                    modifier = Modifier.alpha(if (dragEntry == entry) 0f else 1f),
                                    tier = tier,
                                    clicksAccepted = true
                                )
                            }
                        }
                    }
                }
            }

            // ---- 「腰」+ ghost + 捕获层（z 序在容器之上，所以这页条目的点按拿不到事件）
            val dragged = dragEntry
            val draggedAction = dragTopAction
            val sourceLocal = local(
                dragged?.let { entryRects[it] }
                    ?: draggedAction?.let { topActionRects[it] }
            )
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        // 整屏 GCD 细网格吸附高亮预览框：控件整块严丝合缝贴合细格线，绝不出画面。
                        val entrySnap = if (dragged != null && !(dragged == lensEntry && lensMagnetActive)) {
                            pageSnapOf(dragged)
                        } else null
                        val actionSnap = if (dragged == null && draggedAction != null) {
                            topActionSnapOf(draggedAction)
                        } else null
                        val dockSnap = if (dragged == null && draggedAction == null && dragZone == HudZone.BOTTOM) {
                            dockSnapOf()
                        } else null
                        (entrySnap ?: actionSnap ?: dockSnap)?.let { snap ->
                            val at = pageCellOffsetPx(snap.cell, snap.cellPx, snap.origin)
                            val blockSize = androidx.compose.ui.geometry.Size(
                                (snap.cellPx * snap.span.cols).toFloat(),
                                (snap.cellPx * snap.span.rows).toFloat()
                            )
                            val topLeft = Offset(at.x.toFloat(), at.y.toFloat())
                            drawRect(
                                color = Color(0xFF2563EB).copy(alpha = 0.22f),
                                topLeft = topLeft,
                                size = blockSize
                            )
                            drawRect(
                                color = Color(0xFF60A5FA).copy(alpha = 0.90f),
                                topLeft = topLeft,
                                size = blockSize,
                                style = linkEdge
                            )
                        }
                        if (dragged == lensEntry && lensMagnetActive) return@drawWithContent
                        val src = sourceLocal ?: return@drawWithContent
                        // draw 阶段读 dragStart/dragShift/ghostSize 这几个快照状态 ⇒ 只让这一层重画，
                        // 不重组整页（这是本文件唯一每帧被读的状态，其余都在松手之后才写）
                        val p = dragStart + dragShift
                        val rA = minOf(src.width, src.height) / 2f
                        val rB = minOf(ghostSize.width, ghostSize.height) / 2f
                        if (rA <= 0f || rB <= 0f) return@drawWithContent
                        link.reset()
                        val drew = link.appendLiquidLink(
                            src.left + src.width / 2f,
                            src.top + src.height / 2f,
                            rA,
                            p.x,
                            p.y,
                            rB
                        )
                        if (!drew) return@drawWithContent
                        drawPath(link, WotaColor.hudScrim)
                        drawPath(link, WotaColor.acrylicBorder, style = linkEdge)
                    }
            ) {
                if (dragged != null && sourceLocal != null) {
                    // ghost 那份不报锚点：条目矩形由原位那一份报，ghost 再报一次会让落点算式读到漂移的值
                    val ghostCtx = ctx.copy(anchorOf = { Modifier })
                    CompositionLocalProvider(
                        com.wotagei.cam.ui.design.LocalHudRailSpec provides editorRailSpec,
                        com.wotagei.cam.ui.design.LocalHudReadoutSpec provides editorReadoutSpec
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .onSizeChanged { ghostSize = it }
                                .offset {
                                    val p = dragStart + dragShift
                                    IntOffset(
                                        (p.x - ghostSize.width / 2f).roundToInt(),
                                        (p.y - ghostSize.height / 2f).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    val s = if (dragged == lensEntry && lensMagnetActive && !showLensNow) 0.90f else 1f
                                    scaleX = s
                                    scaleY = s
                                }
                        ) {
                            if (dragged.pill == CamPill.LEVEL) {
                                com.wotagei.cam.ui.widget.AttitudeCard(
                                    roll = ghostCtx.roll,
                                    pitch = ghostCtx.pitch,
                                    enabled = true,
                                    card = true
                                )
                            } else if (dragged.pill == CamPill.LENS) {
                                EditorLensTile(
                                    label = ghostCtx.lensLabel,
                                    subLabel = ghostCtx.lensSubLabel,
                                    modifier = Modifier.size(
                                        with(density) { (cellPx * 3.5f).toDp() },
                                        with(density) { (cellPx * 3.15f).toDp() }
                                    )
                                )
                            } else {
                                val ghostTier = if (dragged.kind == HudEntryKind.PILL &&
                                    dragged.pill != CamPill.SIZE && dragged.pill != CamPill.STORAGE
                                ) {
                                    com.wotagei.cam.ui.design.WotaChipTier.Dock
                                } else {
                                    chipTierFor(draft.sourceZoneOf(dragged))
                                }
                                HudEntryItem(
                                    dragged, ghostCtx,
                                    tier = ghostTier,
                                    clicksAccepted = true
                                )
                            }
                        }
                    }
                } else if (draggedAction != null) {
                    val ghostImage = when (draggedAction) {
                        HudTopAction.SKILL -> Icons.Default.List
                        HudTopAction.STANCE -> Icons.Outlined.Accessibility
                        HudTopAction.MARKER -> Icons.Outlined.ViewWeek
                        HudTopAction.SPLIT -> Icons.Outlined.Splitscreen
                    }
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .onSizeChanged { ghostSize = it }
                            .offset {
                                val p = dragStart + dragShift
                                IntOffset(
                                    (p.x - ghostSize.width / 2f).roundToInt(),
                                    (p.y - ghostSize.height / 2f).roundToInt()
                                )
                            }
                    ) {
                        EditorTopActionTile(
                            image = ghostImage,
                            description = "",
                            cellPx = cellPx
                        )
                    }
                }
                if (dragged == lensEntry && lensMagnetActive && !showLensNow) {
                    val hintDpW = with(density) { 84.dp.toPx() }
                    val hintShift = with(density) { 52.dp.toPx() }
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                val p = dragStart + dragShift
                                IntOffset(
                                    (p.x - hintDpW / 2f).roundToInt().coerceIn(0, (wPxNow - hintDpW).roundToInt().coerceAtLeast(0)),
                                    (p.y - hintShift).roundToInt().coerceAtLeast(0)
                                )
                            }
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = RoundedCornerShape(999.dp),
                                tint = Color(0xFF2563EB),
                                tintAlpha = 0.62f,
                                borderColor = Color(0xFF93C5FD),
                                borderAlpha = 0.85f
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.hud_edit_lens_attach_hint),
                            style = WotaType.caption,
                            color = Color.White
                        )
                    }
                }
            }
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                dragStart = pos
                                dragPointer = pos
                                dragShift = Offset.Zero
                                lensMagnetActive = false
                                dragTopAction = topActionAt(pos.x.roundToInt(), pos.y.roundToInt())
                                // 命中裁决走 [entryAtPointer]（#74 后果修复：一格多颗时要按 x 定点名哪一颗）
                                val hit = entryAtPointer(pos.x.roundToInt(), pos.y.roundToInt())
                                if (dragTopAction != null) {
                                    dragEntry = null
                                    dragZone = HudZone.TOP
                                } else if (hit != null) {
                                    dragEntry = hit
                                    dragZone = null
                                    if (hit == lensEntry) {
                                        val m = liveLensMagnet.value
                                        lensMagnetActive = isLensInDockMagnet(
                                            pos.x, pos.y, m.left, m.top, m.right, m.bottom,
                                            m.currentlyInDock, m.detachPadPx, m.attachPadPx
                                        )
                                    }
                                } else if (dockLocalRectNow().containsPoint(pos.x.roundToInt(), pos.y.roundToInt())) {
                                    dragEntry = null
                                    dragZone = HudZone.BOTTOM
                                } else {
                                    dragZone = zoneAt(
                                        HudPointDp(
                                            pxToDp(pos.x, density.density),
                                            pxToDp(pos.y, density.density)
                                        ),
                                        zoneRectsDp()
                                    )
                                    dragEntry = null
                                }
                            },
                            onDrag = { change, amount ->
                                // foundation 1.5.4 的 detectDragGestures 不给 onDragEnd 终点坐标，
                                // 所以把最后一个 change 的位置留住，松手时按它算落点
                                dragPointer = change.position
                                dragShift += amount
                                change.consume()
                                if (dragEntry == lensEntry) {
                                    val m = liveLensMagnet.value
                                    val mNow = isLensInDockMagnet(
                                        change.position.x, change.position.y,
                                        m.left, m.top, m.right, m.bottom,
                                        m.currentlyInDock, m.detachPadPx, m.attachPadPx
                                    )
                                    if (lensMagnetActive != mNow) lensMagnetActive = mNow
                                }
                            },
                            onDragEnd = {
                                if (dragEntry != null) dropEntry() else dragZone?.let { dropContainer(it) }
                                dragEntry = null
                                dragZone = null
                                dragTopAction = null
                                lensMagnetActive = false
                                dragShift = Offset.Zero
                            },
                            onDragCancel = {
                                dragEntry = null
                                dragZone = null
                                dragTopAction = null
                                lensMagnetActive = false
                                dragShift = Offset.Zero
                            }
                        )
                    }
            )
            // 底 Dock 悬浮旋转按钮（仅拖动后显示 3 秒，点击一次逆时针旋转 90° 并按新占格重算）
            // 定位自适应：避开所有其他控件、固定/动态顶部按钮与操作栏，靠边时自动切换方向并保持安全留白，绝不触边
            val rotateGapPx = with(density) { 8.dp.roundToPx() }
            val rotateSizePx = cellPx * 3
            val rotateObstacles = buildList {
                val entrySpanCache = HashMap<HudEntry, GridSpan>()
                effectiveFineCells.forEach { (entry, pageCell) ->
                    if (entry in visibleEntries && !pageCell.isDefault) {
                        val span = entrySpanCache.getOrPut(entry) { finePageSpanOf(entry, p1TallScreen) }
                        val at = pageCellOffsetPx(pageCell, cellPx, gridOrigin)
                        val gridRect = HudRectPx(
                            at.x,
                            at.y,
                            at.x + span.cols * cellPx,
                            at.y + span.rows * cellPx
                        )
                        val measured = local(entryRects[entry])?.takeIf { it.width > 0 && it.height > 0 }
                        add(
                            if (measured != null) {
                                HudRectPx(
                                    minOf(gridRect.left, measured.left),
                                    minOf(gridRect.top, measured.top),
                                    maxOf(gridRect.right, measured.right),
                                    maxOf(gridRect.bottom, measured.bottom)
                                )
                            } else {
                                gridRect
                            }
                        )
                    }
                }
                val actionSpan = fineTopActionSpan(p1TallScreen)
                val settingsAt = pageCellOffsetPx(settingsCellNow, cellPx, gridOrigin)
                add(
                    HudRectPx(
                        settingsAt.x,
                        settingsAt.y,
                        settingsAt.x + actionSpan.cols * cellPx,
                        settingsAt.y + actionSpan.rows * cellPx
                    )
                )
                topActionCellsNow.forEach { (action, cell) ->
                    if (!experimentalOn && action == HudTopAction.SPLIT) return@forEach
                    val at = pageCellOffsetPx(cell, cellPx, gridOrigin)
                    val gridRect = HudRectPx(
                        at.x,
                        at.y,
                        at.x + actionSpan.cols * cellPx,
                        at.y + actionSpan.rows * cellPx
                    )
                    val measured = local(topActionRects[action])?.takeIf { it.width > 0 && it.height > 0 }
                    add(
                        if (measured != null) {
                            HudRectPx(
                                minOf(gridRect.left, measured.left),
                                minOf(gridRect.top, measured.top),
                                maxOf(gridRect.right, measured.right),
                                maxOf(gridRect.bottom, measured.bottom)
                            )
                        } else {
                            gridRect
                        }
                    )
                }
                local(actionBarRectWin)?.takeIf { it.width > 0 && it.height > 0 }?.let { bar ->
                    add(HudRectPx(bar.left, bar.top, bar.right, bar.bottom))
                }
            }
            val rotateEdgePadPx = maxOf(
                fineLeftInsetPx,
                gridOrigin.x,
                with(density) { (if (p1TallScreen) 16.dp else 12.dp).roundToPx() }
            )
            val rotatePos = resolveDockRotateButtonOffsetPx(
                dockRect = HudRectPx(
                    dockBlockRectPx.left,
                    dockBlockRectPx.top,
                    dockBlockRectPx.right,
                    dockBlockRectPx.bottom
                ),
                obstacles = rotateObstacles,
                areaW = wPxNow,
                areaH = hPxNow,
                buttonSizePx = rotateSizePx,
                gapPx = rotateGapPx,
                edgePadPx = rotateEdgePadPx,
                obstaclePadPx = with(density) { 4.dp.roundToPx() },
                stepPx = cellPx.coerceAtLeast(1)
            )
            val rotateDp = with(density) { rotateSizePx.toDp() }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(rotatePos.x, rotatePos.y) }
                    .size(rotateDp)
                    .graphicsLayer { alpha = dockRotateAlpha }
                    .then(
                        if (dockRotateVisible) {
                            Modifier.clickable {
                                val st = liveFineSnapState.value
                                if (st.wPx > 0 && st.hPx > 0 && st.cellPx > 0) {
                                    val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
                                    val rotated = draft.rotateDockCcw90()
                                    val newSpan = fineDockSpanOf(st.showLens, rotated.dockRotationDeg, st.tallScreen)
                                    val oldAt = pageCellOffsetPx(st.dockCell, st.cellPx, st.origin)
                                    val centerX = oldAt.x + st.dockSpan.cols * st.cellPx / 2f
                                    val centerY = oldAt.y + st.dockSpan.rows * st.cellPx / 2f
                                    val newLeft = centerX - newSpan.cols * st.cellPx / 2f
                                    val newTop = centerY - newSpan.rows * st.cellPx / 2f
                                    val wanted = fineNearestCellForTopLeftPx(
                                        topLeftX = newLeft,
                                        topLeftY = newTop,
                                        originX = st.origin.x,
                                        originY = st.origin.y,
                                        cellPx = st.cellPx
                                    )
                                    val occupied = occupiedInFineState(st, box, null, null, true)
                                    val landed = fineBlockDropOf(wanted, newSpan, occupied, box)
                                    val defDock = defaultDockFineCellOf(box, showLens = st.showLens, rotationDeg = rotated.dockRotationDeg, tallScreen = st.tallScreen)
                                    val target = if (landed == defDock) HudPageCell.DEFAULT else landed
                                    draft = rotated.withDockPageCell(target)
                                    dockRotateVisible = true
                                    dockRotateTick++
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = CircleShape,
                        tint = Color(0xFF14171D),
                        tintAlpha = 0.82f,
                        borderColor = Color.White,
                        borderAlpha = 0.34f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.RotateLeft,
                    contentDescription = stringResource(R.string.hud_edit_dock_rotate),
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(with(density) { (rotateSizePx * 0.52f).toDp() })
                )
            }
        }

        // ---- 操作栏（**必须是根 Box 的最后一个子节点**，画在捕获层之上，任务 #79 任务一）
        // 它排在捕获层之前时，那三颗 WotaChip 一个事件都收不到：捕获层 `matchParentSize()` 铺满整条安全区，
        // 而操作栏的内容区（`safeDrawingPadding()` 之下、从挖孔那条边起算）正好落在这一片里，
        // 触摸按 Compose 的命中序先给最上面那层带 pointerInput 的节点 ⇒ 每一指都被拖拽层吃掉。
        // 挪到最顶之后点按归这三颗；而这条 Column 与 Row 本身**没有** pointerInput，所以只有三颗胶囊
        // 自己的矩形会让拖拽失去那几像素。**反过来**：顶栏那两枚段原生对齐只让一枚 TopTopPad（4dp），
        // 正好落在这三颗的矩形里 ⇒ 那两枚就拖不动了（把一个缺陷换成另一个，正是上一批没收尾的那件事）。
        // 所以这里回报操作栏**窗口坐标下的下缘**，经 [chromeBandBottomDp] 换成安全区局部的避让量，
        // 同时喂三处：顶栏原生对齐的下限（nativeTopMinDp）、顶栏**绝对定位支**的下限
        // （[clampZoneYRange] 的 topZoneMinYDp，本批补上）与 baseArea.topAvoidDp。
        // 拖拽层原点一个字没动 ⇒ 安全区局部坐标那套算式（cellAtPointer/zoneAt/snapOf）不漂移。
        // 本批修掉上一批那条残留：用户把顶栏**整枚容器**拖进那三颗的矩形里，整枚容器被钳到操作栏下缘
        // 之下（[clampZonePos] 的 topZoneMinYDp），那几像素不再既点不到也拖不动。
        // ⚠ 录制页恒传 0（它的 topAvoidDp 是实测顶栏高、不是操作栏）⇒ 同一份表在两页渲染同一位置。
        val barDensity = remember(density) {
            Density(density.density, density.fontScale.coerceAtMost(1.05f))
        }
        CompositionLocalProvider(LocalDensity provides barDensity) {
        // 操作栏居中悬浮在屏幕中腹上方（离开顶部区域），绝不挤占顶栏与左右 Dock 的真实位置。
        Column(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-64).dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    val r = IntRect(
                        b.left.roundToInt(),
                        b.top.roundToInt(),
                        b.right.roundToInt(),
                        b.bottom.roundToInt()
                    )
                    if (actionBarRectWin != r) actionBarRectWin = r
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(WotaSpace.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WotaSpace.s)
            ) {
                WotaChip(
                    label = stringResource(R.string.hud_edit_back),
                    selected = false,
                    // 未保存就退出 = 整批丢弃草稿（prefs 一个字节都没写，录制页不受影响）
                    onClick = onBack
                )
                WotaChip(
                    label = stringResource(R.string.hud_edit_save),
                    // 有未保存改动时这颗亮着，让"改了还没落盘"在视觉上有落点
                    selected = draft != saved,
                    onClick = {
                        // commit() 的返回值就是"这次真落盘了吗"：没落成不许说"已保存"，
                        // 也不许推进已保存基线（Y53）——否则高亮熄灭、重试入口消失
                        val ok = WotaSettings.setHudLayout(prefs, draft)
                        saved = savedAfterCommit(ok, saved, draft)
                        if (ok) {
                            undoRaw = null
                            resetArmed = false
                        }
                        hint = if (ok) {
                            context.getString(R.string.hud_edit_saved)
                        } else {
                            context.getString(R.string.hud_edit_save_failed)
                        }
                    }
                )
                WotaChip(
                    label = stringResource(
                        if (resetArmed) R.string.hud_edit_reset_confirm else R.string.hud_edit_reset
                    ),
                    selected = resetArmed,
                    onClick = {
                        if (!resetArmed) {
                            resetArmed = true
                            hint = context.getString(R.string.hud_edit_reset_arm_tip)
                        } else {
                            // 重置 = 删键（缺键就是默认表）；「撤销」靠的是把重置前那一份串原样写回来。
                            // 只有删键真成功才记撤销串、放掉确认武装（Y53）：失败时草稿仍按默认表
                            // 显示（用户的意图是重置），但已保存基线不推进 + 确认态保留 = 重试入口可用。
                            val prevRaw = WotaSettings.hudLayout(prefs).encode()
                            val ok = WotaSettings.clearHudLayout(prefs)
                            val target = HudLayoutTable.default()
                            draft = target
                            saved = savedAfterCommit(ok, saved, target)
                            if (ok) {
                                undoRaw = prevRaw
                                resetArmed = false
                            }
                            hint = if (ok) {
                                context.getString(R.string.hud_edit_reset_done)
                            } else {
                                context.getString(R.string.hud_edit_save_failed)
                            }
                        }
                    }
                )
                undoRaw?.let { raw ->
                    WotaChip(
                        label = stringResource(R.string.hud_edit_undo),
                        selected = false,
                        onClick = {
                            val back = HudLayoutTable.decode(raw)
                            val ok = WotaSettings.setHudLayout(prefs, back)
                            draft = back
                            // 撤销同样按写盘回执推进基线（Y53）：失败时草稿显示撤销结果，
                            // 但基线不动、撤销入口保留 = 可以再点一次重试
                            saved = savedAfterCommit(ok, saved, back)
                            if (ok) undoRaw = null
                            hint = if (ok) {
                                context.getString(R.string.hud_edit_undo_done)
                            } else {
                                context.getString(R.string.hud_edit_save_failed)
                            }
                        }
                    )
                }
            }
            // 说明行已整体搬进背景水印层（文件头「提示语是背景」那一节，draw 阶段的 noteLayout）：
            // 改前这三份资源以 Text 排在这里，三行高 ≈112px + 行间距 8px 把右 Dock 的可用带
            // 从 538px 压到 424px（docs/plan/16「新发现的缺陷」1）。**不许在这里加回任何
            // 常驻说明文字**——那正是本任务要消掉的东西；操作栏只留即时反馈（下面那两行）。
            // 重叠只提示不禁止：把叠在一起的两枚容器点名，别静默
            if (overlaps.isNotEmpty()) {
                Text(
                    // 名称这条 joinToString 的 lambda 不是 composable 上下文，所以标签走 context.getString
                    //（真源仍是那五条资源，见 zoneLabelRes）
                    text = overlaps.joinToString("；") { (a, b) ->
                        context.getString(R.string.hud_edit_overlap_pair, context.getString(zoneLabelRes(a)), context.getString(zoneLabelRes(b)))
                    },
                    style = WotaType.caption,
                    color = WotaColor.warn
                )
            }
            hint?.let {
                Text(text = it, style = WotaType.caption, color = Color(0xFF93C5FD))
            }
        }
        }
    }
}

/**
 * 点在矩形内（安全区局部坐标，右/下是开区间，与 [HudRectDp.contains] 同一口径）。
 * 收 null 是为了让 [HudLayoutEditorScreen.entryAtPointer] 那句筛选写成一趟而不是两处判空。
 */
private fun IntRect?.containsPoint(x: Int, y: Int): Boolean =
    this != null && x in left until right && y in top until bottom

/**
 * 一次拖动的吸附结果（安全区局部 px）：落在哪枚容器的哪一格、格网原点与格长各是多少。
 *
 * [pitch] 与 [origin] 一起带出来只为一个目的：**预览框与落点用同一份数据**，
 * 否则预览要再算一次格长，那就是"格子 → 坐标"的第二份算式（S3-5 那一族）。
 *
 * [rowSpan]（#75）= 这一格要吃掉几档行距，由被拖那颗的实测高 ÷ 格距现算。
 * 预览框必须按**整块**画：只画一档的话，拖一枚 72dp 的姿态仪时框子只有 34dp 高，
 * 松手之后那颗却占着三档——"看着在一格、落在三格"就是这一条没接上时的现象。
 */
private data class LensMagnetConfig(
    val currentlyInDock: Boolean,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val detachPadPx: Float,
    val attachPadPx: Float
)

private data class FineEditorSnapState(
    val wPx: Int,
    val hPx: Int,
    val cellPx: Int,
    val origin: HudPointPx,
    val effectiveCells: Map<HudEntry, HudPageCell>,
    val topActionCells: Map<HudTopAction, HudPageCell>,
    val dockCell: HudPageCell,
    val dockSpan: GridSpan,
    val showLens: Boolean,
    val tallScreen: Boolean,
    val experimentalOn: Boolean,
    val defaultCells: Map<HudEntry, HudPageCell>,
    val defaultTopActionCells: Map<HudTopAction, HudPageCell>
)

private data class PageGridSnap(
    val cell: HudPageCell,
    val span: GridSpan,
    val cellPx: Int,
    val origin: HudPointPx
)

private fun editorFineGridBox(
    wPx: Int,
    hPx: Int,
    cellPx: Int,
    origin: HudPointPx
): GridBox = pageGridBoxOf(wPx, hPx, cellPx, origin.x, origin.y)

private fun occupiedInFineState(
    st: FineEditorSnapState,
    box: GridBox,
    excludeEntry: HudEntry?,
    excludeTopAction: HudTopAction?,
    excludeDock: Boolean
): Set<HudPageCell> = fineOccupiedPageCells(
    effectiveEntryCells = st.effectiveCells,
    topActionCells = st.topActionCells,
    dockCell = st.dockCell,
    dockSpan = st.dockSpan,
    settingsReserved = fineSettingsReservedCells(box, st.tallScreen),
    excludeEntry = excludeEntry,
    excludeTopAction = excludeTopAction,
    excludeDock = excludeDock,
    tallScreen = st.tallScreen
)

private fun resolveEditorFineCells(
    draft: HudLayoutTable,
    visibleEntries: Set<HudEntry>,
    wPx: Int,
    hPx: Int,
    cellPx: Int,
    origin: HudPointPx,
    tallScreen: Boolean,
    isLandscape: Boolean,
    topButtonsCount: Int = 5
): Map<HudEntry, HudPageCell> {
    if (wPx <= 0 || hPx <= 0 || cellPx <= 0) return emptyMap()
    val box = pageGridBoxOf(wPx, hPx, cellPx, origin.x, origin.y)
    val defaults = defaultFinePageCellsOf(visibleEntries, box, tallScreen, isLandscape, topButtonsCount = topButtonsCount)
    return effectiveFinePageCells(draft, defaults, visibleEntries, box, tallScreen)
}

private fun resolveEditorDefaultFineCells(
    visibleEntries: Set<HudEntry>,
    wPx: Int,
    hPx: Int,
    cellPx: Int,
    origin: HudPointPx,
    tallScreen: Boolean,
    isLandscape: Boolean,
    topButtonsCount: Int = 5
): Map<HudEntry, HudPageCell> {
    if (wPx <= 0 || hPx <= 0 || cellPx <= 0) return emptyMap()
    val box = editorFineGridBox(wPx, hPx, cellPx, origin)
    return defaultFinePageCellsOf(visibleEntries, box, tallScreen, isLandscape, topButtonsCount = topButtonsCount)
}

private fun computePageSnap(
    entry: HudEntry,
    pointer: Offset,
    st: FineEditorSnapState
): PageGridSnap? {
    if (st.wPx <= 0 || st.hPx <= 0 || st.cellPx <= 0) return null
    val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
    val span = finePageSpanOf(entry, st.tallScreen)
    val halfW = span.cols * st.cellPx / 2f
    val halfH = span.rows * st.cellPx / 2f
    val wanted = fineNearestCellForTopLeftPx(
        topLeftX = pointer.x - halfW,
        topLeftY = pointer.y - halfH,
        originX = st.origin.x,
        originY = st.origin.y,
        cellPx = st.cellPx
    )
    val occupied = occupiedInFineState(st, box, excludeEntry = entry, excludeTopAction = null, excludeDock = false)
    val landed = fineBlockDropOf(
        wanted = wanted,
        span = span,
        occupiedCells = occupied,
        box = box
    )
    return PageGridSnap(cell = landed, span = span, cellPx = st.cellPx, origin = st.origin)
}

private fun computeTopActionSnap(
    action: HudTopAction,
    pointer: Offset,
    st: FineEditorSnapState
): PageGridSnap? {
    if (st.wPx <= 0 || st.hPx <= 0 || st.cellPx <= 0) return null
    val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
    val span = fineTopActionSpan(st.tallScreen)
    val halfW = span.cols * st.cellPx / 2f
    val halfH = span.rows * st.cellPx / 2f
    val wanted = fineNearestCellForTopLeftPx(
        topLeftX = pointer.x - halfW,
        topLeftY = pointer.y - halfH,
        originX = st.origin.x,
        originY = st.origin.y,
        cellPx = st.cellPx
    )
    val occupied = occupiedInFineState(st, box, excludeEntry = null, excludeTopAction = action, excludeDock = false)
    val landed = fineBlockDropOf(
        wanted = wanted,
        span = span,
        occupiedCells = occupied,
        box = box
    )
    return PageGridSnap(cell = landed, span = span, cellPx = st.cellPx, origin = st.origin)
}

private fun computeDockSnap(
    st: FineEditorSnapState,
    shift: Offset
): PageGridSnap? {
    if (st.wPx <= 0 || st.hPx <= 0 || st.cellPx <= 0) return null
    val box = editorFineGridBox(st.wPx, st.hPx, st.cellPx, st.origin)
    val base = pageCellOffsetPx(st.dockCell, st.cellPx, st.origin)
    val wanted = fineNearestCellForTopLeftPx(
        topLeftX = base.x + shift.x,
        topLeftY = base.y + shift.y,
        originX = st.origin.x,
        originY = st.origin.y,
        cellPx = st.cellPx
    )
    val occupied = occupiedInFineState(st, box, excludeEntry = null, excludeTopAction = null, excludeDock = true)
    val landed = fineBlockDropOf(
        wanted = wanted,
        span = st.dockSpan,
        occupiedCells = occupied,
        box = box
    )
    return PageGridSnap(cell = landed, span = st.dockSpan, cellPx = st.cellPx, origin = st.origin)
}

/** 右上角功能钮/固定设置钮（3×3 细格），可带固定锁标识。 */
@Composable
private fun EditorTopActionTile(
    image: ImageVector,
    description: String,
    cellPx: Int,
    modifier: Modifier = Modifier,
    locked: Boolean = false
) {
    val side = with(LocalDensity.current) { (cellPx * 3).toDp() }
    Box(
        modifier = modifier.size(side),
        contentAlignment = Alignment.Center
    ) {
        WotaTopIconButton(
            image = image,
            description = description,
            onClick = {},
            selected = false,
            size = 34.dp,
            iconSize = 16.dp,
            hitSize = WotaHit.iconButton,
            corner = 9.dp
        )
        if (locked) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
                    .background(Color(0xFF14171D), CircleShape)
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = CircleShape,
                        borderColor = Color.White,
                        borderAlpha = 0.28f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

/** 镜头脱离底栏后独立落在细网格中的可拖拽控件。 */
@Composable
private fun EditorLensTile(
    label: String,
    subLabel: String?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = Color(0xFF14171D),
                tintAlpha = 0.72f,
                borderColor = Color.White,
                borderAlpha = 0.22f
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = WotaType.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1
        )
        if (!subLabel.isNullOrEmpty()) {
            Text(
                text = subLabel,
                style = WotaType.caption.copy(fontSize = 9.5.sp),
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1
            )
        }
    }
}

private data class GridSnap(
    val zone: HudZone,
    val cell: GridCell,
    val origin: HudPointPx,
    val pitch: HudSizePx,
    val gapPx: Int,
    /** 这一颗的固定占格（2026-11-25）：预览框按它画宽高，不再按实测高的行跨度 */
    val span: GridSpan,
    /** 格网实测宽（px，#80）：贴右缘生长的那枚容器要从右往里数，预览框必须用同一个 [gridWidthPx] */
    val gridWidthPx: Int,
    /** 这一枚容器的 col 0 贴哪条边（[gridColFromEndOf] 的产物，预览与吸附共读一份） */
    val colFromEnd: Boolean
)

/** 五枚容器的中文名资源 id（重叠提示用，别露出 T/L/R/D/B 那种持久化 id） */
@androidx.annotation.StringRes
private fun zoneLabelRes(zone: HudZone): Int = when (zone) {
    HudZone.TOP -> R.string.hud_zone_top
    HudZone.LEFT -> R.string.hud_zone_left
    HudZone.RIGHT -> R.string.hud_zone_right
    HudZone.READOUT -> R.string.hud_zone_readout
    HudZone.BOTTOM -> R.string.hud_zone_bottom
}

/**
 * 表里的位置 → 这一帧用的位置。与录制页那段**同一条算式**（哨兵原样返回、拖过的先钳），
 * 抽出来只为了两个页面不各写一份钳制调用。
 *
 * [topZoneMinYDp] 透传给 [clampZonePos]：只有顶栏那一处调用点传 [HudLayoutEditorScreen] 实测的
 * `chromeAvoidDp`，其余四枚传 0（录制页那一路恒传 0 ⇒ 逐字退回改前，同一份表两页同位置）。
 */
private fun placementOf(
    table: HudLayoutTable,
    zone: HudZone,
    rects: Map<HudZone, IntRect>,
    density: Density,
    area: HudAreaDp,
    topZoneMinYDp: Int
): ZonePlacement {
    val raw = table.posOf(zone)
    if (raw.isDefault) return raw
    val rect = rects[zone]
    val w = rect.dpWidthToDp(density)
    val h = rect.dpHeightToDp(density)
    return clampZonePos(zone, raw.xDp, raw.yDp, w, h, area, topZoneMinYDp)
}

/**
 * 编辑页读数底稿：把开机默认参数**一次**读全。
 *
 * 这条刻意不是 @Composable：这页的 [WotaParams] 是自己 new 的、且没有任何写入方（条目动作全是空实现），
 * 值不会变，所以既不需要挂订阅，也不该在组合期读 `StateFlow.value`
 * （lint 的 StateFlowValueCalledInComposition 拦的就是这个；为过 lint 而给这五个值挂订阅同样是错的）。
 */
private data class EditorReadout(
    val size: Size,
    val zoomLabel: String,
    val fpsLabel: String,
    val bitrateLabel: String,
    val bitrateBps: Int
)

private fun editorReadoutOf(params: WotaParams): EditorReadout = EditorReadout(
    size = params.size.value,
    zoomLabel = String.format(java.util.Locale.US, "%.1fx", params.zoom.value.value),
    fpsLabel = "${params.fps.value.value}",
    bitrateBps = params.bitrate.value,
    bitrateLabel = "${params.bitrate.value / 1_000_000}M"
)

/**
 * 编辑页的 [HudCtx]：读数取开机默认参数 + 真实剩余空间，动作一律空实现（捕获层在上面，这页点不到条目）。
 *
 * [HudCtx.anchorOf] 这一路在这页改写成「条目矩形回报」：就近浮层在这页不弹，但 ghost 半径
 * 要每颗条目的实测矩形，而 [HudEntryItem] 只认 `ctx.anchorOf` 这一处挂点 —— 所以复用它，
 * 不另开一条回报路（两条路迟早一边写了另一边没写）。
 *
 * [HudCtx.gridOf] 这一路在这页改写成「**网格节点**矩形回报」：#74 的格子吸附要格网原点与**列**长，
 * 而列长只能从渲染层那次 `gridSizePx` 反解（[gridPitchOf] 是它的逆）；姿态仪与音量表那两颗不报锚点，
 * 用条目矩形取"最宽/最高那颗"会漏掉它们 ⇒ 必须量网格本体那一个节点。录制页传的是空链，不做吸附。
 * ⚠ #75 之后**纵向不再从这里反解**（高条目吃几档 ⇒ `网格高 ÷ 行数 ≠ 行距`），行距走 [hudGridRowPitchPx]，
 * 见 [snapGridPitchPx]。
 *
 * [HudCtx.entryHeights] 这一路是「每颗条目的**实测高**回报」：行跨度（[cellRowSpan]）唯一的证据来源，
 * 写方只有 `HudEntryGrid` 一处、读方是 [HudGridPlan.cellHeightOf]（与录制页同一条链，见 CameraScreen）。
 *
 * 容量段取哪一档与录制页**同一条账**：[capacityRoomDp] 是「安全区实测宽 − 顶栏右端固定件预留」
 * （同一枚 `TOP_BAR_CHROME_RESERVE_DP`），再经 [capacityNetRoomDp] 扣掉画幅段文案实测宽与卡内固定件；
 * 两段候选文案宽也与录制页同一条 [rememberCapacityTextWidths] 实测链。这页没有录制页那层
 * `widthIn(max = topBarMaxWidthDp)` 的硬约束，room 只当取档输入 —— 摆位看的正是这一档会画出来的实宽，
 * 预览与真机因此不会一宽一窄。
 */
@Composable
private fun editorCtx(
    prefs: SharedPreferences,
    params: WotaParams,
    freeMb: Long,
    entryRects: MutableMap<HudEntry, IntRect>,
    gridRects: MutableMap<HudZone, IntRect>,
    entryHeights: MutableMap<HudEntry, Int>,
    capacityRoomDp: Float,
    hiddenEntry: HudEntry?
): HudCtx {
    val d = remember(params) { editorReadoutOf(params) }
    val size: Size = d.size
    val zoomLabel = d.zoomLabel
    val sizeLabel = sizeText(size)
    val totalBps = d.bitrateBps + BitratePolicy.AUDIO_BITRATE
    val widths = rememberCapacityTextWidths(freeMb, totalBps, sizeLabel)
    return HudCtx(
        recording = false,
        busy = false,
        recStateLabel = null,
        elapsedLabel = "00:00",
        sizeLabel = sizeLabel,
        capacityLabel = capacityTierText(
            freeMb,
            totalBps,
            capacityNetRoomDp(capacityRoomDp, widths.sizeDp),
            widths.fullDp,
            widths.hoursDp
        ),
        freeLow = freeMb < WotaTiers.MIN_FREE_MB,
        zoomLabel = zoomLabel,
        focusLabel = stringResource(R.string.pill_focus),
        stabLabel = stringResource(R.string.cam_p_stab),
        stabActive = false,
        focusActive = false,
        refLineOn = false,
        monitorLabel = stringResource(R.string.cam_p_monitor),
        monitorActive = false,
        curveOn = false,
        denoiseLabel = stringResource(R.string.cam_pill_denoise),
        denoiseActive = false,
        // 编辑页呈现录制页 GPU 默认正常亮态观感（不灰显，与录制页真实形态一致）
        glowLabel = stringResource(R.string.cam_pill_glow),
        glowActive = false,
        glowUsable = true,
        onGlowClick = { },
        toneLabel = stringResource(R.string.cam_pill_tone),
        toneActive = false,
        toneUsable = true,
        onToneClick = { },
        echoLabel = stringResource(R.string.cam_pill_echo),
        echoActive = false,
        echoUsable = true,
        onEchoClick = { },
        flash = Flash.OFF,
        lensLabel = stringResource(lensLabelRes(LensType.WIDE)),
        btConnected = false,
        btVolumePct = 0,
        captureActive = false,
        levelEnabled = WotaSettings.levelEnabled(prefs),
        roll = 0f,
        pitch = 0f,
        db = MIN_DB,
        lastUri = null,
        aeLocked = false,
        readoutValue = { item ->
            // 这页不接相机：曝光三件套按"开机默认 = 自动档"摆位，与录制页首帧同形
            when (item) {
                HudItem.SHUTTER -> "AUTO"
                HudItem.ISO -> "AUTO"
                HudItem.EV -> "0.0"
                HudItem.WB -> stringResource(wbLabelRes(WbPreset.AUTO))
                HudItem.ZOOM -> zoomLabel
                HudItem.FPS -> d.fpsLabel
                HudItem.BITRATE -> d.bitrateLabel
            }
        },
        anchorOf = { entry ->
            Modifier.pillAnchor { rect -> if (entryRects[entry] != rect) entryRects[entry] = rect }
        },
        gridOf = { zone ->
            Modifier.pillAnchor { rect -> if (gridRects[zone] != rect) gridRects[zone] = rect }
        },
        entryHeights = entryHeights,
        onSizeClick = { },
        onFreeClick = { },
        onRefLineClick = { },
        onMonitorClick = { },
        onFlashClick = { },
        onCurveClick = { },
        onDenoiseClick = { },
        onZoomClick = { },
        onFocusClick = { },
        onStabClick = { },
        onBtClick = { },
        onOpenLensPanel = { },
        onRecordClick = { },
        onThumbClick = { },
        onReadoutOpen = { },
        hiddenEntry = hiddenEntry
    )
}
