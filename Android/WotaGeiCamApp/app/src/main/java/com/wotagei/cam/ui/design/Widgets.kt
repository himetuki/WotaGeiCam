package com.wotagei.cam.ui.design

import com.wotagei.cam.diag.Diag as Log
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.camera.FrostCardTable
import com.wotagei.cam.ui.HudFrost
import com.wotagei.cam.ui.LocalPreviewCoords
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import com.wotagei.cam.ui.viewLocalRectInto
import com.wotagei.cam.ui.windowRectInto

/**
 * 参考图语言里的四类基础控件：胶囊 chip、圆形图标钮、标签在上数值在下的参数卡、白描边角标。
 * 三屏重排只准用这几个，别再各自写一份 background+padding 的一次性组合，否则观感一定会漂。
 */

/**
 * 常驻控件卡的通用底：74.9% 不透明暖黑（alpha 0xBF，透光只有 25.1%）+ 极淡高光边。
 * 分层靠透明度、不靠投影；描边是那条 1dp 高光边，不是"靠描边分层"（观感规范见 docs/plan/11）。
 *
 * 默认圆角是**件位档大卡 24dp**（`WotaShape.card`，design-spec §4.2 `ohos_id_corner_radius_card`，
 * Top 8 #2：相册卡/弹窗/半模态底板这一类）；要别的圆角照旧显式传。
 *
 * ⚠ **这一条只描述"霜没在屏幕上时"的样子**。取景 HUD 的底板走 [#84 步骤 2 的毛玻璃][wotaHudCard]：
 * 霜真在屏幕上时这一层 `background` 让位（74.9% 不透明的 fill 会把下面的霜全盖死，等于没做），
 * 只留描边、选中高亮与内容——那就是本函数去掉中间那一环之后的样子。
 * 纸面页（设置/媒体库/播放器/弹窗）永远走这里，一个像素都不受霜影响。
 */
fun Modifier.wotaCard(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(WotaShape.card)): Modifier =
    clip(shape).background(WotaColor.hudScrim).border(WotaStroke.hairline, WotaColor.acrylicBorder, shape)

/**
 * 一张 HUD 卡片在霜里的身份（#84 步骤 2 · A2 混合路线）。
 *
 * A2 的分工：**GL 只出「模糊纹理 + 圆角裁切 + 底板色」这一块板**，描边、选中高亮、图标、文字
 * 仍旧由 Compose 叠在 TextureView 之上画。所以本类不带任何颜色/笔刷，只带"该注册哪块矩形"这件事；
 * `ui/` 与 `camera/` 之间共享的就是这一张矩形表（`camera/FrostCardTable`），不是任何视觉。
 *
 * @param asPlate true = 自己就是一块玻璃板（把自己的窗口矩形注册进表）；
 *  false = 吃父板的玻璃（只把自己的纯色 fill 让掉，不注册）——竖 Dock 里那几颗胶囊就是这种，
 *  它们背后已经有整块板了，再注册一块只会叠一层。
 * @param radiusPx 圆角半径（px）；**负数 = 短边一半**（胶囊与圆形那一档，实测尺寸只有布局期才知道）。
 *  正数必须来自 [com.wotagei.cam.ui.design.WotaShape.radiusCard] 那批令牌，别写字面量。
 * @param ink 这张板承载的最弱那级文字，透光档位由 [frostScrimAlphaFor] 从它算出来（调用侧不许自带 alpha）。
 */
data class HudFrostCard(val asPlate: Boolean, val radiusPx: Float, val ink: HudInkLevel)

/** 自己出一块板：[radiusPx] 负数走"短边一半"，[ink] 决定透光档 */
fun hudFrostPlate(radiusPx: Float, ink: HudInkLevel = HudInkLevel.SECONDARY): HudFrostCard =
    HudFrostCard(asPlate = true, radiusPx = radiusPx, ink = ink)

/** 吃父板的玻璃：只让掉自己的 fill，不注册矩形 */
val hudFrostInherit: HudFrostCard = HudFrostCard(asPlate = false, radiusPx = 0f, ink = HudInkLevel.PRIMARY)

/**
 * 「预览叠加层（参考线 / 站位线）此刻在画」的**单一开关**（2026-10-28 用户报障）。
 *
 * 为什么 HUD 卡片要读它：开毛玻璃时 [wotaHudCard] 会把 74.9% 的实底**让位**给 GL 霜板
 * （#84 步骤 2 的 A2 分工）。而霜板属于**预览图层**——参考线/站位线是 Compose 叠加层，
 * 天然画在霜板之上：于是「广播安全框下边线、站位线」看起来压在底 Dock 卡片上
 * （WIKO 真机取证：同一行像素在开/关广播安全框两张截图里只差这条线，卡片其余像素不动）。
 *
 * 口径：叠加层在画时，HUD 卡片改回**近乎不透明**的实底（不是让位给霜板），线就落在控件之下；
 * 叠加层关掉时一切照旧走霜（观感与 #84 定版逐字相同）。录制页在 HUD 层提供它；
 * 编辑控件页没有预览叠加层，默认 false。
 */
val LocalPreviewOverlaysOn = compositionLocalOf { false }

/**
 * HUD 底板的霜感知版 `wotaCard`：**同一套描边、同一套圆角，只有那层纯色 fill 会在霜真贴在这块板上时让位**。
 *
 * 四条不可逆性守卫都落在这函数里：
 * - [frost] 为 null（纸面页/弹窗）或开关意图 [com.wotagei.cam.ui.HudFrost.intent] 为 false ⇒ 走
 *   [wotaCard] 那一条**逐字不变**的链，观感与接霜前完全相同；
 * - 注册（喂表）只看 `intent`，fill 让位只看**这一槽**的 GL 覆盖位（[HudFrost.isCovered]）。
 *   两者必须分开：用 live 去闸注册会形成"卡片要 live 才写、live 要画过板才真、画板要卡片才有"
 *   的启动死锁；而拿整页 live 去给所有板让位，会把完全落在信箱黑边上（[com.wotagei.cam.camera.frostUvInto]
 *   无交集 ⇒ 一块都没画）的板的本地底一起撤掉，留下透明描边框（Y14 真机缺陷）。
 * - 逐槽覆盖位只在 **GL swap 成功之后**才发布，所以不会出现"fill 让开了而底下没有霜"的空窗；
 *   反过来 GL 撤报那一帧起 fill 就回来（撤回的延迟见 HudFrost 那条轮询，≤ 一个轮询周期，真机未量）。
 * - 让位的是 fill，**不是** clip、不是 border、不是内容：圆角仍由 Shape 裁、1dp 高光边仍在这里描、
 *   选中态那层 accent 实底由调用方的 `.background(fill)` 负责（它在链路更内侧，霜动不到它）。
 * - **例外（2026-10-28）**：[LocalPreviewOverlaysOn] 为 true（参考线/站位线在画）时**不**让位——
 *   宁可牺牲这一态下的毛玻璃，也不许线画在控件上；用 97% 暖黑实底把叠加层挡在下面。
 */
@Composable
fun Modifier.wotaHudCard(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(WotaShape.card),
    frost: HudFrostCard? = null
): Modifier {
    if (frost == null || !HudFrost.intent) return this.wotaCard(shape)
    if (LocalPreviewOverlaysOn.current) {
        // 2026-11-10 二次反馈：97% 暖黑在左右黑边栏上等于"没有板"（用户报残影/降噪霜板变透明）。
        // 改为**压暗的毛玻璃**：自己出板的卡片铺 75% hudScrim 并继续注册 GL 霜板（板还在，只是压暗）；
        // 吃父板的胶囊不铺——父板已经压暗，叠第二层会黑成洞。参考线只透 25%，控件仍可读。
        val edged = this.clip(shape).border(WotaStroke.hairline, WotaColor.acrylicBorder, shape)
        if (!frost.asPlate) return edged
        // 只有自己出板的节点才领槽：吃父板的胶囊领了也从不写表，会把 8 枚槽位白白吃掉
        val slot = rememberFrostSlot(HudFrost.intent)
        return edged.background(WotaColor.hudScrim).then(hudFrostRectRegistrar(frost, slot))
    }
    if (!frost.asPlate) return this.wotaCard(shape)
    val slot = rememberFrostSlot(HudFrost.intent)
    // 逐板判据（Y14）：这一槽真贴出了 GL 霜才让 fill 让位；黑边上无交集 / 还没出帧的板
    // 保留本地纯色底——否则卡片只剩一圈描边，文字压在实时画面上。
    if (!HudFrost.isCovered(slot)) {
        return this.wotaCard(shape).then(hudFrostRectRegistrar(frost, slot))
    }
    val edged = this.clip(shape).border(WotaStroke.hairline, WotaColor.acrylicBorder, shape)
    return edged.then(hudFrostRectRegistrar(frost, slot))
}

/**
 * 为一块要注册霜板的节点领一枚槽位（组合期一次），节点离开组合时还回去（[FrostCardTable.releaseSlot]）。
 *
 * 把领槽/还槽从注册器里提出来，是为了让**画 fill 的那一处与写矩形的那一处用同一枚槽**：
 * Y14 的让位判据是逐槽的，两处各领一枚就会把 fill 的判据绑到别的板身上去。
 * `intent` 为 false 时恒 -1（不领槽、不写表，观感与接霜前逐字相同）。
 */
@Composable
internal fun rememberFrostSlot(intent: Boolean): Int {
    val slot = if (intent) remember(intent) { FrostCardTable.acquireSlot() } else -1
    DisposableEffect(slot) {
        onDispose {
            if (slot >= 0) FrostCardTable.releaseSlot(slot)
        }
    }
    return slot
}

/**
 * 把这一枚节点的**窗口矩形**注册进 `FrostCardTable`（GL 每帧读那张表来贴板）。
 *
 * 每帧零分配怎么做到的（这一段是本任务唯一的资源纪律，写清以免被后来人"顺手改成每帧 new"）：
 * - 槽位由调用方经 [rememberFrostSlot] `remember` 一次、节点离开组合时 `releaseSlot`；
 *   本函数只消费它（画 fill 的那一处与写矩形的那一处必须同一枚槽，Y14）；
 * - 写表发生在 `LaunchedEffect` 里，**键变了才写**：布局矩形变、`intent` 翻转、透光档位变这三件事
 *   才各花一次"表头事务 + 一格 7 个 float"；静止态一次都不写；
 * - 写之前先 [com.wotagei.cam.ui.HudFrost.refreshHeader]：视图原点用到的"组合根尺寸"与卡片矩形
 *   出自同一次布局，两件事不会因为一个改了另一个没跟而错开一整代（跨线程不撕裂那一半由
 *   `FrostCardTable` 的双缓冲 + 引用交换保证，两处各司其职、不是重复保险）。
 *
 * ⚠「量得到、但不跟」：矩形现算（视图局部系走 `localPositionOf`，窗口系走 `positionInWindow()`——
 * 后者**含祖先那层 `graphicsLayer` 的 translation**，滑回轮询机制本身就建立在这一点上，真机实测滑出
 * 途中写到过 x=-189；与 `ui/anim/LiquidMerge` 写的"不反映 graphicsLayer.translationX"不矛盾，
 * 那处说的是节点链更内侧的 layer，不是祖先）。真正的限制在**时序**：layer 位移不触发
 * 布局回调 ⇒ rectX..H 这组 key 不变 ⇒ effect 不重启 ⇒ 表停在拖前矩形，直到下一次 key
 * 翻转（visible / intent / 真实布局变化）才自愈。产品判断注记：编辑页拖拽期间霜板停在
 * 拖前位置、等下次 key 翻转才跟上，是否可接受待真机取证。底板本身跟着动的那一路（底栏
 * 换栏拖拽、录制态收拢）由 [com.wotagei.cam.ui.anim.wotaDockShell] 自己在绘制期回报
 * **可见**矩形，不走这条链，观感上不会脱节。
 *
 * 坐标系：录制页把 [LocalPreviewCoords]（承载预览的 `aspectRatio` 盒）provide 下来，本注册点据此
 * 在**承载视图局部坐标**里量矩形（分屏那层祖先缩放被 `localPositionOf` 抵消）；编辑控件页没有预览盒，
 * 自动回退旧的窗口系，观感不变。
 */
@Composable
private fun Modifier.hudFrostRectRegistrar(frost: HudFrostCard, slot: Int, visible: Boolean = true): Modifier {
    val alpha = frostScrimAlphaFor(frost.ink)
    // 预览盒坐标（CameraScreen 在录制页 provide）：非空 ⇒ 卡片矩形在**承载视图局部坐标**里量，
    // 分屏那层祖先 graphicsLayer 的缩放被 localPositionOf 抵消；为空（编辑控件页）⇒ 回退旧窗口系。
    val preview = LocalPreviewCoords.current
    // 喂表只看"开关意图"，不看 live —— 用 live 当闸门会启动死锁：卡片要 live 才写、
    // live 要 GL 画过板才真、GL 要表里有卡片才画得出。分工见 HudFrost.intent 的注释。
    // 槽位由调用方经 [rememberFrostSlot] 领好（fill 的让位判据也用同一枚，Y14）。
    val intent = HudFrost.intent
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // 矩形临时数组：布局回调与轮询复用同一枚（两者都在主线程，不会重叠）
    val rectScratch = remember { FloatArray(4) }
    // 布局回调每次递的都是**同一个** LayoutCoordinates 实例（坐标是现算值），
    // 只拿实例进 key 的话，注册稳定之后的任何纯布局变化都不会重启 effect ⇒ 表停在旧矩形、
    // GL 板与 Compose 描边/fill 分离（与 frostLast 漏窗口原点是同族病）。真实触发路径：
    // 旋转（本工程 manifest 配了 configChanges，Activity 不重建、组合活着）、状态栏/挖孔
    // 避让 inset 变化、本容器自己的 animateContentSize 逐帧变高。
    // 这里把这一刻量到的矩形四个分量一并进 key：矩形真变了才重启、才落表（重启后首轮立即
    // 写当前值，动画途中的每帧布局也因此逐帧跟手）。滑出/滑回走 graphicsLayer 位移，
    // 不触发布局回调、不会误重启，滑回动画仍由下面的稳定性轮询收敛，两条机制各管各的。
    // preview 一并进 key：预览盒从 null 到有值那一刻是**坐标系切换**，必须重启重写矩形。
    var rectX by remember { mutableFloatStateOf(Float.NaN) }
    var rectY by remember { mutableFloatStateOf(Float.NaN) }
    var rectW by remember { mutableFloatStateOf(Float.NaN) }
    var rectH by remember { mutableFloatStateOf(Float.NaN) }
    // 量当前矩形（视图局部优先；预览盒未登记时窗口系）。false = 坐标还没量到/未 attached/跨树/矩形退化，
    // 调用方须**写零面积哨兵**（不是"不写表"——不写会让表停在上一代矩形 = 残板）。
    // 这是"统一换算"的唯一入口：里面用 localPositionOf 抵消共同祖先变换，故体内不出现 positionInWindow。
    fun measure(card: LayoutCoordinates): Boolean =
        if (preview != null) viewLocalRectInto(rectScratch, card, preview) else windowRectInto(rectScratch, card)
    LaunchedEffect(slot, coords, preview, rectX, rectY, rectW, rectH, alpha, intent, visible) {
        Log.i("FrostDock", "effect slot=$slot hasCoords=${coords != null} intent=$intent visible=$visible")
        val c = coords ?: return@LaunchedEffect
        if (slot < 0 || !intent) return@LaunchedEffect
        HudFrost.refreshHeader()
        if (!visible) {
            // 屏外哨兵：板画在视口外 = 视觉上消失。**注册必须常驻**——若靠离场撤槽让板消失，
            // 面板期其他板一并退场会把表清空 → GL drew=0 → live=false → wotaHudCard 被 live
            // 短路成实底、registrar 永不回来 = 板永久回不来（2026-10-04 Dock 滑出真机死锁实证）
            FrostCardTable.writeCard(
                slot = slot,
                leftPx = -99999f,
                topPx = -99999f,
                rightPx = -99998f,
                bottomPx = -99998f,
                radiusPx = frost.radiusPx,
                alpha = 0f
            )
            Log.i("FrostDock", "sentinel slot=$slot")
            return@LaunchedEffect
        }
        // 恢复不能立刻落表：坐标**现算含祖先 graphicsLayer 位移**（旧窗口系口径下实测写到了 x=-189），
        // visible 翻转那一刻滑出位移还没归零，而 layer 归零不触发布局回调、coords 的 key 也不会变——
        // 表会永久停在带位移的位置。轮询到坐标稳定（滑回动画收尾）再写终值。
        // 上限 40×40ms=1600ms：滑回动画 FLUENT 档 415ms、LIQUID 弹簧更长，24 次的旧上限会
        // 在动画没走完时用尽、把表停在半路（用户报「动画切换过程中偏移」的一支）。
        var lastX = Long.MIN_VALUE
        var lastY = Long.MIN_VALUE
        var stable = 0
        var attempts = 0
        while (attempts < 40 && stable < 4) {
            // 坐标还没量到（首帧）或矩形退化时**写零面积哨兵**：writeCard 的退化口径
            // （right<=left || bottom<=top）会把该槽在场位清 0 = "这帧没有这块板"。
            // 不许只 continue——那会让表里留着上一代的合法矩形，GL 继续按旧矩形贴板 = 残板
            // （新口径下 measure 会 return false，与旧口径"无条件写、由 GL 退化判据丢弃"的差别正在这里）。
            if (!measure(c)) {
                FrostCardTable.writeCard(slot, 0f, 0f, 0f, 0f, frost.radiusPx, 0f)
                attempts++
                delay(40)
                continue
            }
            val x = rectScratch[0]
            val y = rectScratch[1]
            if (x.toLong() == lastX && y.toLong() == lastY) {
                stable++
            } else {
                stable = 0
                lastX = x.toLong()
                lastY = y.toLong()
            }
            FrostCardTable.writeCard(
                slot = slot,
                leftPx = x,
                topPx = y,
                rightPx = rectScratch[2],
                bottomPx = rectScratch[3],
                radiusPx = frost.radiusPx,
                alpha = alpha
            )
            attempts++
            // 逐拍轮询降到 d 级（2026-10-09）：它每 40ms 一行，实测把默认日志刷掉近八成
            // （243 行里 191 行是它）——降级后**常开日志能覆盖的窗口长了一个数量级**，
            // 排障要的"事发前后上下文"才留得住；要看它时开「详细日志」就全回来了。
            Log.d("FrostDock", "poll slot=$slot x=$x stable=$stable")
            delay(40)
        }
        Log.i("FrostDock", "real slot=$slot rect=$lastX,$lastY")
    }
    return this.onGloballyPositioned { c ->
        coords = c
        if (!measure(c)) {
            // 同族防线：布局回调量不到时也把表写空（零面积哨兵），别让表停在上一代矩形（残板）
            FrostCardTable.writeCard(slot, 0f, 0f, 0f, 0f, frost.radiusPx, 0f)
            return@onGloballyPositioned
        }
        val w = rectScratch[2] - rectScratch[0]
        val h = rectScratch[3] - rectScratch[1]
        if (rectX != rectScratch[0] || rectY != rectScratch[1] ||
            rectW != w || rectH != h
        ) {
            rectX = rectScratch[0]
            rectY = rectScratch[1]
            rectW = w
            rectH = h
        }
    }
}

/**
 * 竖 Dock 滑出用的常驻注册（用户 2026-10-04「Dock 背影未收回」修复）：[frostVisible]=false 时
 * 板写屏外哨兵而不是撤槽离场——离场会让 GL 表清空、逐槽覆盖位归零，恢复被让位判据挡死
 * （死锁机理见 [hudFrostRectRegistrar] 屏外哨兵分支注释）。
 * 槽位由调用方经 [rememberFrostSlot] 领好并自己决定 fill 是否让位（Y14：逐槽覆盖位）。
 */
@Composable
internal fun Modifier.hudFrostDockRegistrar(radiusPx: Float, frostVisible: Boolean, slot: Int): Modifier =
    hudFrostRectRegistrar(hudFrostPlate(radiusPx, HudInkLevel.PRIMARY), slot, frostVisible)

/**
 * 胶囊的**两档内剂量**（任务 #70 B）。做成"档"而不是直接改 [WotaChip] 的理由写在字段注释里：
 * 全局档是几处宽度账的输入，改它等于顺手改了别处的算式。
 *
 * - [horizontalPad]：Row 的左右内边距（上下两档共用 5dp——HDS 件高 28vp = 18sp 行高 + 2×5dp，
 *   component-map Top 8 #3；2026-10-02 从 6dp 收了 1dp，高从 30 变 28，宽度账不受影响）；
 * - [minLabelEm]：主标签的最短宽度下限，单位是「几个汉字」（13sp × 该系数 × fontScale，走 sp 所以跟着字体缩放涨）。
 *   下限的作用见 [WotaChip] 原注释：两字标签别配成长胶囊。
 */
enum class WotaChipTier(val horizontalPad: Dp, val minLabelEm: Float) {
    /**
     * 全局档：`horizontalPad = WotaSpace.m`（12dp，与 #70 之前那枚字面量同值，只是改挂令牌）、下限 3 汉字。
     *
     * **不许收窄**：播放器 4 处、曲线面板 2 处、就近胶囊弹窗的选项 2 处、编辑页操作栏 4 处、
     * 取景顶栏那两颗与右下读数块、以及**底栏那颗镜头胶囊**共用这一档
     * （设置页那排不吃这个件：它走 `SettingsScreen.ChipCell`，自带同一条 3 汉字下限），
     * 而 `HudLayer.DockSlotSpace = 63dp`（= 13sp × 3 + 12 + 12）是按它量出来的槽宽，
     * 那个数又是 #71 底板收拢算式的 `w(0)` 起点。动这里 = 连带改 #71 的输入。
     */
    Standard(WotaSpace.m, 3f),

    /**
     * 竖 Dock 专用紧凑档：左右各一枚 [WotaSpace.s]（8dp）、下限 2 汉字。
     *
     * 只有 `HudZone.LEFT` / `HudZone.RIGHT` 走这一档（裁决在 `HudLayer.chipTierFor`，唯一一处）。
     * 一颗四汉字标签的控件胶囊：52 + 24 = 76dp → 52 + 16 = **68dp**（−8dp）。
     * 装不下字的风险没有：竖 Dock 的底板是**包内容**宽（`HudDockZone` 不写死宽度），
     * 收窄只让底板跟着变窄，`Text` 的自然宽一直在 `widthIn(min=)` 之下没有上限截它。
     */
    Dock(WotaSpace.s, 2f)
}

/**
 * Chip / 工具胶囊的件位形：统一走全圆角 [WotaShape.pill]（画布 87 工具胶囊 96×40 r20 = 胶囊）；
 * 分段控件才用 [WotaShape.chip]（8dp = level4）。菜单弹层用 24dp（[WotaShape.menu] = level7）。
 * 放文件级省得每颗胶囊都 new 一枚。
 */
private val chipShape = WotaShape.pill

/**
 * 胶囊 chip：参考图顶栏「广角 13mm / 1080p 25p / 96.5G 3h20m」那一排。**全局档**，见 [WotaChipTier.Standard]。
 * [selected] 换成 [WotaColor.accentSurface] 实底 + 白字（13sp 小字承载面，见该令牌注）；
 * [valueColor] 给「剩余空间不足」这类告警读数；[dot] 是录制中的红点。
 * [onClick] 传 null 就是**纯读数**（不响应点击、无按压形变）：状态类胶囊不该假装是入口。
 *
 * 视觉规格 2026-10-02 对齐 HDS Chip（component-map Top 8 #3，design-spec §4.2/§5.2）：
 * 高 28dp、常态底 [WotaColor.chipBg]（#0C182431 原样照用）、激活 = 强调底 + 白字、圆角 [chipShape]；
 * 行为/语义（[enabled] 通道、[onClick]、命中区）一律没动。
 *
 * [enabled] 是 2026-10-02 给既有组件**补的通道**（真机事故：灰显档只调暗了文字、点上去照样回调，
 * 见 [com.wotagei.cam.ui.dialog.shutterItems] 的口径注释）：它只把点击真正关掉
 * （`clickable(enabled=false)`，无障碍树会如实报 `enabled=false`——这正是灰显档真机验收的判据），
 * **不新造视觉**——灰显观感仍由调用方用 `valueColor = textLo` 那套表达。
 * 默认 `true` 是有意的：这是给既有组件补通道，不是新增必传协作件——缺省值就是所有既有调用点的
 * 现状（一行都不用跟着改），而"调用方该传表达式却漏传"这种错不因必传而拦得住，所以不适用
 * 「就近弹窗锚点无默认值必传」那条纪律。它与 HudLayer.gatedClick 那条「刻意不用 clickable(enabled=false)」
 * 也不冲突：那里断的是命中区（#73 命中权交接，节点要整个让位），这里保的是灰显节点的 Disabled 语义
 * （节点必须留在无障碍树里、只是报 disabled）——两种刻意不同，别"统一"成一种。
 *
 * [frost] 只有取景 HUD 会传（#84 步骤 2）：非 null 且霜真在屏幕上时，那层纯色 fill 让位给底下的玻璃。
 * 纸面页与弹窗一律留空 ⇒ 这个默认值就是"观感与接霜前逐字相同"的那道门，别顺手在别处传。
 */
@Composable
fun WotaChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    secondary: String? = null,
    valueColor: Color? = null,
    dot: Color? = null,
    enabled: Boolean = true,
    frost: HudFrostCard? = null
) = WotaChipImpl(
    label, selected, modifier, onClick, onLongClick, secondary, valueColor, dot, WotaChipTier.Standard, enabled, frost
)

/**
 * 竖 Dock 里的那一颗胶囊：与 [WotaChip] **同一个实现**，只换一档内剂量（[WotaChipTier.Dock]，任务 #70 B）。
 *
 * 为什么另开一个入口而不给 `WotaChip` 加形参：全局那处的调用点一个都不许跟着变（见
 * [WotaChipTier.Standard] 那笔宽度账）；而"同一个实现"是硬性要求——`Widgets.kt` 文件头立着
 * 「别再各自写一份 background+padding 的一次性组合，否则观感一定会漂」，复制一份胶囊就违反它。
 */
@Composable
fun WotaDockChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    secondary: String? = null,
    valueColor: Color? = null,
    enabled: Boolean = true,
    frost: HudFrostCard? = null
) = WotaChipImpl(
    label, selected, modifier, onClick, onLongClick, secondary, valueColor, null, WotaChipTier.Dock, enabled, frost
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
@Suppress("LongParameterList")
private fun WotaChipImpl(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    secondary: String?,
    valueColor: Color?,
    dot: Color?,
    tier: WotaChipTier,
    enabled: Boolean,
    frost: HudFrostCard?
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) motion.pressScale else 1f, motion.press)
    /**
     * 选中底色与文字色**即时切换**（#81 第 1 条定版：只动画 alpha 与 scale，禁动画颜色）。
     * 原来这里走 `animateColorAsState` 渐变（理由是"硬切读起来像卡了一下"）；定版之后两枚值
     * **同一帧**一起换，渐变版最怕的"底还在渐变、字先跳成 onAccent"那类分叉反而结构性不存在。
     *
     * 底色对齐 HDS Chip（component-map Top 8 #3）：常态 = [WotaColor.chipBg]（#0C182431 薄罩，原样照用），
     * 选中 = [WotaColor.accentSurface]——13sp 白字要过 AA 正文，白字对 #007DFF 只有 3.91:1，
     * 对旧蓝 5.55:1（scripts/contrast-audit.py 实测），所以承载小字的选中面不走 [WotaColor.accent]。
     */
    val labelColor = if (selected) Color(0xFFF8FAFC) else Color(0xFFCBD5E1)
    // 专业摄影光学黑玻璃胶囊：纸面页走深邃光学暗玻璃 + 电影蓝微光激活态；HUD 仍保留 GL 霜路径。
    val chipGlass = Modifier.wotaGlass(
        tier = WotaGlass.thin,
        shape = chipShape,
        tint = if (selected) Color(0xFF2563EB) else Color(0xFF161B26),
        tintAlpha = if (selected) 0.26f else 0.72f,
        borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
        borderAlpha = if (selected) 0.85f else 0.14f,
    )
    val surfaceModifier = if (frost != null) {
        Modifier
            .wotaHudCard(chipShape, if (secondary != null) null else frost)
            .background(if (selected) WotaColor.accentSurface else WotaColor.chipBg)
    } else {
        chipGlass
    }
    val clickable = if (onClick == null) modifier else modifier
        .clip(chipShape)
        .then(
            if (onLongClick == null) Modifier.clickable(
                interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick
            ) else Modifier.combinedClickable(
                interactionSource = interaction, indication = null, enabled = enabled,
                onClick = onClick, onLongClick = onLongClick
            )
        )
    Row(
        clickable
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(surfaceModifier)
            .clip(chipShape)
            .heightIn(min = 28.dp)
            .padding(horizontal = tier.horizontalPad, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
    ) {
        if (dot != null) {
            Box(Modifier.size(7.dp).background(dot, CircleShape))
        }
        Text(
            text = label,
            modifier = Modifier.widthIn(
                min = (WotaType.chip.fontSize.value * tier.minLabelEm * LocalDensity.current.fontScale).dp
            ),
            style = WotaType.chip,
            color = valueColor ?: labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (secondary != null) {
            Text(
                text = secondary,
                style = WotaType.label,
                color = if (selected) WotaColor.onAccent else WotaColor.textLo,
                maxLines = 1
            )
        }
    }
}

/**
 * 圆形图标钮（参考图右上角网格/亮度、右下 1x 都是这一枚）。
 * [frost] 同 [WotaChip]：只有取景 HUD 会传，圆形的半径就是短边一半（送负数哨兵，见 [HudFrostCard]）。
 *
 * 选中态分两种落点（accent 压霜板收口 2026-10-02）：
 * - **霜在场**（[frost] 非 null 且整页 `HudFrost.live`；本枚板可能落在信箱黑边上、那时它的
 *   底色是自绘实底，不透明 accentSurface 在两种情形下都安全）：
 *   玻璃上不能再用 accent 作图标 tint——worst case（白墙透光）只有 1.49~1.79，图形档 3.0 都不过
 *   （accentActive 同样 1.46~1.75；textHi 能过 4.80+ 但选中态就和常态不可区分了）。
 *   改走与 [WotaChip] 选中同一套语言：accentSurface **实底** + onAccent 白图形——实底不透明，
 *   霜动不到它（`HudInkLevel.PRIMARY` 注明的「自带实底的选中态」正是这条豁免），白图形压它 5.55。
 * - **霜不在**（纸面页 / 实底兜底）：维持 accent tint——压 hudScrim 实底 4.79 ≥ 图形 3.0，观感不变。
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun WotaIconButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = WotaHit.iconButton,
    glyph: Dp = WotaHit.iconGlyph,
    frost: HudFrostCard? = null,
    /** 长按动作（2026-10-27 站位线圆钮：点按开关、长按选色）。null = 维持纯点按 */
    onLongClick: (() -> Unit)? = null
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) motion.pressScale else 1f, motion.press)
    // 整页 live 只在 GL 真画了任一块板之后才为 true；选中态那层不透明 accentSurface 实底
    // 在"本枚板有霜"和"本枚板落在黑边、底下是自绘实底"两种情形下都兜得住图形
    val onFrost = frost != null && HudFrost.live
    // 纸面页（frost == null）换 glassThin 圆玻璃钮；HUD 走原 GL 霜路径不动
    val paperGlass = Modifier.wotaGlass(
        tier = WotaGlass.thin,
        shape = CircleShape,
        tint = if (selected) WotaColor.accent else WotaColor.surface,
        tintAlpha = if (selected) 0.18f else null,
        borderColor = if (selected) WotaColor.accent else Color.White,
        borderAlpha = if (selected) 0.55f else WotaGlass.BORDER_ALPHA,
    )
    val surfaceModifier = if (frost != null) Modifier.wotaHudCard(CircleShape, frost) else paperGlass
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(size)
            .then(surfaceModifier)
            // 实底画在 wotaHudCard 内侧（链上更里一环）：clip 已是圆形，fill 跟着裁；霜的让位只发生在
            // wotaHudCard 自己那层 background，这里的 fill 与 WotaChipImpl 选中底同一做法，霜动不到
            .then(
                if (selected && onFrost) Modifier.background(WotaColor.accentSurface, CircleShape)
                else Modifier
            )
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            image,
            contentDescription = description,
            tint = if (selected) {
                if (onFrost) WotaColor.onAccent else WotaColor.accent
            } else {
                WotaColor.textHi
            },
            modifier = Modifier.size(glyph)
        )
    }
}


/**
 * 缩略图上的白描边角标：深色字 + 白环 + 半透明白底。
 * 纯 tint 图标压在亮画面上会整个看不见（真机截图核对过），所以必须自带底衬。
 */
@Composable
fun WotaOutlineIcon(
    image: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    size: Dp = 26.dp,
    glyph: Dp = 15.dp,
    stroke: Dp = 1.5.dp,
    edge: Color = Color.White,
    ink: Color = WotaColor.outlineInk
) {
    Box(
        modifier
            .size(size)
            .let { if (onClick != null) it.clip(CircleShape).clickable(onClick = onClick) else it }
            .background(edge.copy(alpha = 0.45f), CircleShape)
            .border(stroke, edge, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(image, contentDescription = description, tint = ink, modifier = Modifier.size(glyph))
    }
}

/** 缩略图左下角时长角标 */
@Composable
fun WotaDurationBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = WotaType.mono.copy(fontSize = 11.sp, lineHeight = 13.sp),
        color = WotaColor.textHi,
        maxLines = 1,
        modifier = modifier
            .wotaCard(WotaShape.pill)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** 紧凑菜单的一行 */
data class WotaMenuEntry(
    val label: String,
    val danger: Boolean = false,
    val icon: ImageVector? = null,
    val accent: Boolean = false,
    val onClick: () -> Unit
)

/** 菜单弹窗按设置页「动画风格」三档解析出的入场与按压动效参数（纯数据，便于 JVM 单测锁定联动）。 */
internal data class WotaMenuMotionParams(
    val animateEntrance: Boolean,
    val initialScale: Float,
    val riseDp: Float,
    val staggerRows: Boolean,
    val rowPressScale: Float
)

internal fun menuMotionParamsFor(motion: MotionSpec): WotaMenuMotionParams {
    if (!motion.magneticEnabled || motion.mode == MotionMode.PLAIN) {
        return WotaMenuMotionParams(
            animateEntrance = false,
            initialScale = 1f,
            riseDp = 0f,
            staggerRows = false,
            rowPressScale = motion.pressScale
        )
    }
    return when (motion.mode) {
        MotionMode.FLUENT -> WotaMenuMotionParams(
            animateEntrance = true,
            initialScale = 0.95f,
            riseDp = motion.toastRiseDp,
            staggerRows = false,
            rowPressScale = motion.pressScale
        )
        MotionMode.LIQUID -> WotaMenuMotionParams(
            animateEntrance = true,
            initialScale = 0.88f,
            riseDp = motion.toastRiseDp,
            staggerRows = true,
            rowPressScale = motion.pressScale
        )
        MotionMode.PLAIN -> WotaMenuMotionParams(
            animateEntrance = false,
            initialScale = 1f,
            riseDp = 0f,
            staggerRows = false,
            rowPressScale = motion.pressScale
        )
    }
}

/**
 * 紧凑液态玻璃菜单小弹窗。
 * - 使用 [IntrinsicSize.Max] + 紧凑内距，宽度严格自适应最长操作项，避免占满屏幕；
 * - 外层配轻柔景深暗化遮罩（点空白关闭），内壳走 `GlassSurface` + `WotaGlass.regular` + 镜面弧光层；
 * - 入场缩放/位移、液态错峰行动画与按压微缩全部随设置页「动画风格」（`LocalMotion`）联动。
 */
@Composable
fun WotaMenuPopup(
    onDismiss: () -> Unit,
    entries: List<WotaMenuEntry>,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    val rawDensity = LocalDensity.current
    val motion = LocalMotion.current
    val motionParams = remember(motion) { menuMotionParamsFor(motion) }
    val menuDensity = remember(rawDensity) {
        androidx.compose.ui.unit.Density(
            rawDensity.density,
            rawDensity.fontScale.coerceAtMost(1.05f)
        )
    }
    Popup(
        alignment = Alignment.Center,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
        onDismissRequest = onDismiss
    ) {
        CompositionLocalProvider(
            LocalDensity provides menuDensity,
            LocalMotion provides motion
        ) {
            val appear = remember(motion.mode, motionParams.animateEntrance) {
                Animatable(if (motionParams.animateEntrance) 0f else 1f)
            }
            val slidePx = with(LocalDensity.current) { motionParams.riseDp.dp.toPx() }
            LaunchedEffect(motion.mode, motionParams.animateEntrance) {
                if (motionParams.animateEntrance) {
                    appear.animateTo(1f, motion.float)
                } else {
                    appear.snapTo(1f)
                }
            }
            val menuShape = RoundedCornerShape(WotaShape.menu)
            GlassSurface(
                modifier = modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .graphicsLayer {
                        val p = appear.value
                        alpha = p.coerceIn(0f, 1f)
                        translationY = (1f - p) * slidePx
                        val s = motionParams.initialScale + (1f - motionParams.initialScale) * p
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(
                        elevation = 16.dp,
                        shape = menuShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.65f)
                    )
                    .widthIn(min = 156.dp, max = 232.dp),
                tier = WotaGlass.regular,
                corner = WotaShape.menu,
                tint = Color(0xFF10151F),
                alphaOverride = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.56f else 0.95f,
                borderAlphaOverride = 0.38f,
            ) {
                // 液态玻璃顶部镜面弧光与底缘回光层
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.16f),
                                0.22f to Color.White.copy(alpha = 0.04f),
                                0.62f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = 0.05f)
                            )
                        )
                )
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .padding(horizontal = 5.dp, vertical = 5.dp)
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = WotaType.label.copy(
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            ),
                            color = Color.White.copy(alpha = 0.52f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 180.dp)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .height(0.75.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Transparent,
                                        0.12f to Color.White.copy(alpha = 0.28f),
                                        0.88f to Color.White.copy(alpha = 0.28f),
                                        1.0f to Color.Transparent
                                    )
                                )
                        )
                    }
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        entries.forEachIndexed { idx, entry ->
                            if (entry.danger && idx > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .height(0.75.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                0.0f to Color.Transparent,
                                                0.12f to Color.White.copy(alpha = 0.24f),
                                                0.88f to Color.White.copy(alpha = 0.24f),
                                                1.0f to Color.Transparent
                                            )
                                        )
                                )
                            }
                            WotaMenuRow(
                                entry = entry,
                                index = idx,
                                motion = motion,
                                params = motionParams
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WotaMenuRow(
    entry: WotaMenuEntry,
    index: Int,
    motion: MotionSpec,
    params: WotaMenuMotionParams
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) params.rowPressScale else 1f,
        motion.press,
        label = "menuRowPress"
    )
    val rowAppear = remember(params.staggerRows) {
        Animatable(if (params.staggerRows) 0f else 1f)
    }
    LaunchedEffect(params.staggerRows) {
        if (params.staggerRows) {
            val d = motion.staggerDelayMs(index)
            if (d > 0) delay(d.toLong())
            rowAppear.animateTo(1f, motion.staggerIn)
        } else {
            rowAppear.snapTo(1f)
        }
    }
    val rowRisePx = with(LocalDensity.current) { 4.dp.toPx() }
    val rowShape = RoundedCornerShape(9.dp)
    val textColor = if (entry.danger) Color(0xFFFF6B6B) else Color(0xFFF8FAFC)
    val iconColor = when {
        entry.danger -> Color(0xFFFF6B6B)
        entry.accent -> Color(0xFFFF6B8A)
        else -> Color(0xFFE2E8F0)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .graphicsLayer {
                val rp = rowAppear.value
                alpha = rp.coerceIn(0f, 1f)
                translationY = (1f - rp) * rowRisePx
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(rowShape)
            .background(
                if (pressed) Color.White.copy(alpha = if (entry.danger) 0.14f else 0.10f)
                else Color.Transparent
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = entry.onClick
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        entry.icon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = entry.label,
            style = WotaType.chip.copy(
                fontSize = 12.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 全应用统一的液态玻璃二级小弹窗壳：
 * - 材质与 [WotaMenuPopup] 同源：GlassSurface(regular, menu 圆角) + 顶弧镜面光 + 45° 双向渐变折射描边 + 柔和投影；
 * - 尺寸：受 [minWidth]..[maxWidth] 紧凑约束，按屏幕自适应收缩，不再撑满 360~380dp 宽框；
 * - 动画：显式捕获并透传 `LocalMotion`，通过 [menuMotionParamsFor] 严格同步设置页三档动画风格与减少动效。
 */
@Composable
fun WotaGlassDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 240.dp,
    maxWidth: Dp = 304.dp,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val rawDensity = LocalDensity.current
    val motion = LocalMotion.current
    val motionParams = remember(motion) { menuMotionParamsFor(motion) }
    val dialogDensity = remember(rawDensity) {
        androidx.compose.ui.unit.Density(
            rawDensity.density,
            rawDensity.fontScale.coerceAtMost(1.05f)
        )
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside,
            dismissOnBackPress = dismissOnBackPress
        )
    ) {
        CompositionLocalProvider(
            LocalDensity provides dialogDensity,
            LocalMotion provides motion
        ) {
            val appear = remember(motion.mode, motionParams.animateEntrance) {
                Animatable(if (motionParams.animateEntrance) 0f else 1f)
            }
            val slidePx = with(LocalDensity.current) { motionParams.riseDp.dp.toPx() }
            LaunchedEffect(motion.mode, motionParams.animateEntrance) {
                if (motionParams.animateEntrance) {
                    appear.animateTo(1f, motion.float)
                } else {
                    appear.snapTo(1f)
                }
            }
            val dialogShape = RoundedCornerShape(WotaShape.menu)
            Box(
                Modifier
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    modifier = modifier
                        .graphicsLayer {
                            val p = appear.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * slidePx
                            val s = motionParams.initialScale + (1f - motionParams.initialScale) * p
                            scaleX = s
                            scaleY = s
                        }
                        .shadow(
                            elevation = 16.dp,
                            shape = dialogShape,
                            ambientColor = Color.Black.copy(alpha = 0.55f),
                            spotColor = Color.Black.copy(alpha = 0.65f)
                        )
                        .widthIn(min = minWidth, max = maxWidth),
                    tier = WotaGlass.regular,
                    corner = WotaShape.menu,
                    tint = Color(0xFF10151F),
                    alphaOverride = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.56f else 0.95f,
                    borderAlphaOverride = 0.38f,
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = 0.16f),
                                    0.22f to Color.White.copy(alpha = 0.04f),
                                    0.62f to Color.Transparent,
                                    1.0f to Color.White.copy(alpha = 0.05f)
                                )
                            )
                    )
                    Column(
                        Modifier.widthIn(min = minWidth, max = maxWidth),
                        content = content
                    )
                }
            }
        }
    }
}
