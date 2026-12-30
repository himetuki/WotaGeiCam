package com.wotagei.cam.media

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.wotagei.cam.R
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.needsMediaAccessHint
import com.wotagei.cam.player.WotaPlayerSurface
import com.wotagei.cam.player.rememberPlayerEngine
import com.wotagei.cam.ui.WotaSettings
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.LikeHeart
import com.wotagei.cam.ui.design.NoticeTone
import com.wotagei.cam.ui.design.Popups
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaGlassDialog
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaIconButton
import com.wotagei.cam.ui.design.WotaMenuEntry
import com.wotagei.cam.ui.design.WotaMenuPopup
import com.wotagei.cam.ui.design.galleryGridMetrics
import com.wotagei.cam.ui.design.nextGalleryColumnsWithin
import com.wotagei.cam.ui.design.WotaNoticeData
import com.wotagei.cam.ui.design.WotaNoticeStack
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaStroke
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.dialog.BottomPanel
import com.wotagei.cam.ui.dialog.DividerLine
import com.wotagei.cam.ui.openAppSettings
import com.wotagei.cam.ui.theme.MonoStyle
import com.wotagei.cam.ui.theme.WotaAccent
import com.wotagei.cam.ui.theme.WotaBg
import com.wotagei.cam.ui.theme.WotaRec
import com.wotagei.cam.ui.theme.WotaSurface
import com.wotagei.cam.ui.theme.WotaSurfaceAlt
import com.wotagei.cam.ui.theme.WotaText
import com.wotagei.cam.ui.theme.WotaTextDim
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * 导航路由常量（UI 层 NavHost 照此注册）：
 * - `gallery` 媒体库
 * - `player/{mediaId}?row={row}` 单视频播放页
 * - `compare?leftMediaId={leftMediaId}&row={row}` 双视频对比（右视频页内选取）
 *
 * `row`（真实行 URI）是**可选查询参数**（Y27）：新发起的播放/对比都带上它，加载走
 * [com.wotagei.cam.media.MediaRepo.clipByRowUri]，回收站里同号的另一卷片不可能被顶上来；
 * 历史裸 ID 深链没有这个参数，仍按原路（`clipById` 唯一命中，多行即关死）加载。
 * 把行身份放进**同一个**路由模板而不是另开平行目的地：系统栏/常亮/亮度/练习回程这些
 * 「按路由常量判定」的外壳逻辑都只认这一枚模板，不会再分裂出第二套口径。
 */
object WotaNav {
    const val GALLERY = "gallery"
    const val PLAYER = "player/{mediaId}?row={row}"
    const val PLAYER_ARG = "mediaId"
    const val PLAYER_ROW_ARG = "row"
    const val COMPARE = "compare?leftMediaId={leftMediaId}&row={row}"
    const val COMPARE_ARG_LEFT = "leftMediaId"
    const val COMPARE_ROW_ARG = "row"

    /** 正常播放路由：id 供历史深链/标题，行 URI 供按卷加载（编码后才进查询参数） */
    fun player(mediaId: Long, row: Uri): String =
        "player/$mediaId?$PLAYER_ROW_ARG=${Uri.encode(row.toString())}"

    /** 正常对比路由：左片同上，右片仍由页内选取 */
    fun compare(leftMediaId: Long, row: Uri): String =
        "compare?$COMPARE_ARG_LEFT=$leftMediaId&$COMPARE_ROW_ARG=${Uri.encode(row.toString())}"

    /** 路由参数 → 行 URI：缺参/空值 = 历史裸 ID 深链（null）；形状由 `mediaRowRefOf` 另行判定 */
    fun rowUriOf(raw: String?): Uri? =
        raw?.takeIf { it.isNotBlank() }?.let { Uri.parse(Uri.decode(it)) }
}

/** 页签切换入场位移：比胶囊按下缩放的反馈更明显，但不到半个屏，免得读成「整页在跑」 */
private const val GALLERY_ENTER_SLIDE_DP = 24

/**
 * 画布 07/08/09/10 实测弹窗宽 360dp（P1 相册局部可配置默认值）。
 * 规范 §3 的相册/设置弹窗档位 400–560vp 由 `Popups.paper` 统一持有（`GlassTokensTest` 钉死 440），
 * 这里不改全局档位，只在相册私有弹窗壳使用画布真值（tmp/p1-gallery-spec.md §6-3）。
 */
internal val GalleryDialogWidth = 300.dp

/**
 * 画布 01 多选条 r20 / 画布 17 权限横幅 r14 不在 §0 官方圆角阶梯（2/4/6/8/12/16/24/32）上；
 * 规格默认按画布值落地并登记冲突（tmp/p1-gallery-spec.md §6-5），其余圆角一律走 [WotaShape] token。
 * 同一局部常量集中在这里，未来若统一收敛到 24/16 只改这两处。
 */
private val GallerySelectionCorner = 20.dp
private val GalleryBannerCorner = 14.dp

/** 画布 07/08 标签行高（含 1vp 顶部分隔线，见 §3.1）与列表滚动上限行数 */
private val GalleryTagRowHeight = 38.dp
private val GalleryTagRowContentHeight = 37.dp
private const val GALLERY_TAG_MAX_ROWS = 4

/**
 * 画布 01/07/08/09/10/17 的次级文字/图标色 `#A6A6A6`（画布节点 fill 实测值）。
 * 全局 `WotaColor.textLo` 是白 40%（≈ #666666），比画布暗一档；此处按画布真值保留为相册局部常量，
 * 不改共享 token（tmp/p1-gallery-spec.md §0 证据索引 + §1.1/§1.3/§2/§3）。
 */
private val GalleryInkMid = Color(0xFFA6A6A6)

/**
 * HDS 子页签容器高：画布 01 页签条实测 54dp（y=72–126）。原 56vp 令牌让位给画布真值，
 * 文字/指示条垂直居中，底线 1vp 白 10% 由 [GalleryTabStrip] 自己画。
 */
private val SUBTAB_CONTAINER_HEIGHT = 42.dp

/**
 * 子页签指示条与文字的间距。
 */
private val SUBTAB_LINE_GAP = 6.dp

/**
 * 相册操作回执 Toast 的待展示项（画布 82 D / 13/14）：只存资源 id，组合内再用 `stringResource`
 * 解析文案（不改/不新增文案资源），随配置变化跟着重解析。
 */
private data class GalleryNotice(val key: Long, val textRes: Int)

/**
 * 操作回执资源 → Toast 语义点（画布 13/14 语义规则与 `tmp/p3-exception-spec.md` C-12）：
 * - 失败（含未获授权的失败兜底、同号无法判定导致的取消）→ Error（红）；
 * - 缺「所有文件访问」的去设置引导 → Warn（橙）；
 * - 输入校验、回收站分享前置说明、无可用分享应用等中性说明 → Neutral（灰）。
 * 覆盖 `MediaActions`/`MediaOps` 经 `onMessage` 可能回传的全部资源；未知资源保持中性。
 */
internal fun galleryNoticeTone(textRes: Int): NoticeTone = when (textRes) {
    R.string.media_rename_failed,
    R.string.media_trash_failed,
    R.string.media_restore_failed,
    R.string.media_delete_failed,
    R.string.media_share_failed,
    R.string.media_op_failed,
    R.string.gallery_row_ambiguous -> NoticeTone.Error
    R.string.media_need_all_files -> NoticeTone.Warn
    R.string.media_tag_invalid,
    R.string.media_name_empty,
    R.string.media_share_trashed,
    R.string.media_share_no_app -> NoticeTone.Neutral
    else -> NoticeTone.Neutral
}

/**
 * 媒体库页（需求 29 行）：收藏 / 分享 / 删除 / 回收站 / tag（无数量限制 + 分类标签页）
 * 与时间线 / 网格 / 全屏滑动三种形态。
 */
@Composable
fun GalleryScreen(
    onOpen: (VideoClip) -> Unit,
    onCompare: (VideoClip) -> Unit,
    onBack: () -> Unit,
    repo: MediaRepo = rememberMediaRepo(),
    ops: MediaOps = rememberMediaOps()
) {
    val app = LocalContext.current.applicationContext
    // 列数是用户选择，必须跨进程活：以前是 remember(2)，看个视频退回来就重置了
    val prefs = remember(app) { WotaSettings.of(app) }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val galleryDensity = LocalDensity.current
    val galleryWidthDp = configuration.screenWidthDp.toFloat()
    val galleryFontScale = galleryDensity.fontScale
    var scope by remember { mutableStateOf(MediaScope.WotaLibrary) }
    var mode by remember { mutableStateOf(ListMode.Grid) }
    // 未显式设置过列数时按屏宽自适应（360dp→2 / 800dp→4 / 1600dp→4）；点过列数 chip 后写 pref 覆盖。
    // 即便已有显式偏好（如旧版 4 列），实际列数仍按可用宽与最小可读卡宽收窄（竖屏 360dp → 2 列）。
    var columnsExplicit by remember(prefs) { mutableStateOf(prefs.contains(WotaSettings.KEY_GALLERY_COLUMNS)) }
    var gridColumns by remember {
        mutableIntStateOf(
            if (columnsExplicit) WotaSettings.galleryColumns(prefs)
            else com.wotagei.cam.ui.design.galleryAutoColumns(galleryWidthDp)
        )
    }
    LaunchedEffect(galleryWidthDp, columnsExplicit) {
        if (!columnsExplicit) {
            gridColumns = com.wotagei.cam.ui.design.galleryAutoColumns(galleryWidthDp)
        }
    }
    val galleryMaxCols = com.wotagei.cam.ui.design.galleryMaxColumns(galleryWidthDp, galleryFontScale)
    val effectiveGridColumns = com.wotagei.cam.ui.design.galleryEffectiveColumns(
        gridColumns, galleryWidthDp, galleryFontScale
    )
    var filter by remember { mutableStateOf<ClipFilter>(ClipFilter.All) }
    var tabIndex by remember { mutableIntStateOf(0) }
    var banner by remember { mutableStateOf<Int?>(null) }
    // 操作回执 Toast（画布 82 D / 13/14）：最多纵向叠 2 条（新到替换最旧），每条独立驻留 2600ms。
    // `banner` 保留原「最新一条回执资源 id」写入与 2.6s 清空路径；`notices` 是实际渲染栈。
    var noticeSeq by remember { mutableLongStateOf(0L) }
    var notices by remember { mutableStateOf<List<GalleryNotice>>(emptyList()) }
    // 菜单作用域：存的是「这次要真正动到的片」的**展开结果**，不是那一枚代表段
    var menuTargets by remember { mutableStateOf<List<VideoClip>?>(null) }
    // 网格组卡展开的子段弹层：只钉 seriesId，面板自己按当前 clips 重新解析（理由同 menuTargets）
    var seriesSheet by remember { mutableStateOf<Long?>(null) }
    // 选择/待删集合的键是**真实行 URI**（Y27）：聚合 MediaStore 上不同卷的 `_ID` 会重号，
    // 用裸 id 做键会把另一卷的同号行一起选中/一起删。
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    var purgeKeys by remember { mutableStateOf(setOf<String>()) }
    // 标签管理态：单击顶栏「标签管理」进入；再次单击打开批量管理弹窗；长按退出
    var tagManageMode by remember { mutableStateOf(false) }
    var showTagBatchDialog by remember { mutableStateOf(false) }
    var tagRenameTarget by remember { mutableStateOf<String?>(null) }
    var tagDeleteTargets by remember { mutableStateOf<List<String>?>(null) }
    // 外层标签管理态与批量管理弹窗共享同一个 6 步历史栈
    val tagHistory = remember { TagHistoryController(maxDepth = 6) }

    LaunchedEffect(filter, scope, mode) { selectedKeys = emptySet() }

    // 2026-10-02 真机实测交互缺陷修复：多选态没有独立出口——长按进多选后按系统 BACK 直接
    // popBackStack 关掉整个媒体库，缺了通用相册惯例的「第一段退多选、第二段才退页面」两段式。
    // 只在多选态启用回调：普通浏览态不注册，BACK 仍走 NavHost 默认 popBackStack，与旧版逐字节
    // 等价，系统返回手势的预测性回退也不受影响（我们依旧不拦）。批量彻底删除确认框（purgeKeys）
    // 开着时 BACK 先落进 AlertDialog 自己的窗口（onDismissRequest），走不到这里；万一走到
    // （跨窗口语义变化），也不能替用户把整个媒体库退出去，故维持只清多选态这一档。
    BackHandler(enabled = selectedKeys.isNotEmpty()) { selectedKeys = emptySet() }
    BackHandler(enabled = tagManageMode && !showTagBatchDialog && selectedKeys.isEmpty()) {
        tagManageMode = false
    }

    // 这两条 Flow **必须 remember**：`repo.clips(...)` / `repo.customTags()` 每次调用都造一条新的
    // 冷管道，而 `collectAsState` 的 producer 以 **Flow 实例**为 key —— 不 remember 就等于
    // 「每重组一次就取消并重开一轮 MediaStore + Room 查询」（多选点一下、横幅变一次、切页签都算），
    // 进媒体库那几帧本来就紧，这些 churn 是白送的。键取 (repo, scope, filter)：库是单例，
    // 作用域/页签一变就该换管道，与原来「每次调用新建」的语义等价，只是不再随重组重开。
    val clipsFlow = remember(repo, scope, filter) { repo.clips(scope, filter) }
    val tagsFlow = remember(repo) { repo.customTags() }
    val customTags by tagsFlow.collectState(emptyList())
    val tagCountsFlow = remember(repo) { repo.tagCounts() }
    val tagCounts by tagCountsFlow.collectState(emptyMap())
    val tabs = remember(customTags) { GalleryTabs.build(app, customTags) }
    // 自定义 tag 页签随删视频/删 tag 收窄后，选中态 (tabIndex, filter) 会与页签表失配：
    // index 越界时高亮被显示处 coerce 而内容区恒空；index 合法但 filter 指向已删 tag 同样恒空。
    // tabs 一变就矫正一次（判定在 GalleryTabs.clampedSelection，纯函数 + JVM 单测）；一致时不回写。
    LaunchedEffect(tabs) {
        val (i, f) = GalleryTabs.clampedSelection(tabs, tabIndex, filter)
        if (i != tabIndex || f != filter) {
            tabIndex = i
            filter = f
        }
    }
    val clips by clipsFlow.collectState(emptyList())
    // 闸门押后列表下发的那一瞬间（播放器"彻底删除"返回媒体库时最多约 1.1s）：这时空列表是
    // **编排的结果**而不是真相，照旧显示"这里还没有视频"会被读成"视频全没了"。
    // 它不是持久化开关、不进 remember：闸门是仓库级进程状态，UI 只订阅。
    val listRefreshing by repo.listRefreshing.collectState(false)
    // Y26：四态要分开——加载中 / 真空 / 读取失败 / 权限受限。三者都是仓库级只读流。
    val listFailure by repo.listFailure.collectState(null)
    val listLoaded by repo.listLoaded.collectState(false)
    val accessState by repo.mediaAccess.collectState(null)

    // 回前台重验媒体权限：用户从系统设置撤权/授权后回来，列表与缩略图必须主动失效（Y26）。
    // 与 CompareScreen 的 practiceOwner 同一写法；observer 注册时会补发当前状态，首次组合即探测。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, repo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) repo.refreshAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 权限变化的那一刻，旧选择/旧菜单/旧确认框/旧系列面板都指向可能已不可见的行：一并作废。
    // 首次探测（prev == null）不清——那时本来就没有选择。
    var lastAccess by remember { mutableStateOf<MediaAccessState?>(null) }
    LaunchedEffect(accessState) {
        val now = accessState ?: return@LaunchedEffect
        val prev = lastAccess
        lastAccess = now
        if (prev != null && prev != now) {
            selectedKeys = emptySet()
            menuTargets = null
            purgeKeys = emptySet()
            seriesSheet = null
        }
    }

    // Y27：选中/待删集合必须与当前可见行求交。外部删片、撤权、别的页签操作导致列表收窄后，
    // 旧行不能再留在选择条/确认框里（否则动作会作用到已不存在的条目，或标题报错数量）。
    // 键是行 URI：跨卷同号的两条行各算各的，不会互相残留/误选。
    val liveKeys = remember(clips) { clips.mapTo(HashSet()) { rowKeyOf(it) } }
    LaunchedEffect(liveKeys) {
        val kept = pruneSelection(selectedKeys, liveKeys)
        if (kept != selectedKeys) selectedKeys = kept
        val purgeKept = pruneSelection(purgeKeys, liveKeys)
        if (purgeKept != purgeKeys) purgeKeys = purgeKept
    }

    // Y27：打开/对比现在把**整条行**交出去（`clip.uri` 随路由进播放/对比页），加载按具体卷钉行；
    // 跨卷同号不再需要在这里显式拒绝——行 URI 本身就是无歧义身份（见 `WotaNav`）。
    // 裸 Long 出口（玩家/对比左片的旧深链）仍由 MediaRepo 的唯一命中判据把关，不在这里分流。
    val openRow: (VideoClip) -> Unit = { clip -> onOpen(clip) }
    val compareRow: (VideoClip) -> Unit = { clip -> onCompare(clip) }
    // 菜单目标按行 URI 重新解析：裸 id 重号时 `firstOrNull { it.id == r.id }` 会拿另一卷的行。
    val liveByKey = remember(clips) { clips.associateBy { rowKeyOf(it) } }

    DisposableEffect(ops) {
        ops.onMessage = { res ->
            banner = res
            noticeSeq += 1
            // 新回执进渲染栈：最多 2 条（后到替换最旧）；每条驻留 2600ms 由 WotaNoticeStack 独立计时。
            notices = (notices + GalleryNotice(noticeSeq, res)).takeLast(2)
        }
        onDispose { ops.onMessage = null }
    }
    LaunchedEffect(banner) {
        if (banner != null) {
            delay(2600)
            banner = null
        }
    }

    // ⚠ **组级动作扇出**（#5 第 2 轮返修·甲/乙）：卡片 [⋯] 的作用域是**整组**，不是第 1 段。
    // 展开只发生在**入口处**（这里），动作面一个字不改：既有的 share / moveToTrash /
    // restoreFromTrash / deleteForever 全都是「收一个 List」，不需要为归组另开批量重载
    // （上一轮裁决：不新增 MediaActions 批量重载）。
    // 退化单片的卡与单段录制用户的卡走同一条路，`expandSeriesTargets` 原样返回它 ⇒ 逐字不变。
    // 子段自己的 [⋯] 不走这里（那一条只管那一段），见网格弹层的 `onPartMenu`。
    val openMenu: (VideoClip) -> Unit = { clip ->
        menuTargets = SeriesGroup.expandSeriesTargets(listOf(clip), clips)
    }
    val toggleLike: (VideoClip) -> Unit = { clip ->
        ops.setLike(clip, !clip.liked)
    }

    // 屏上没有 M3 Surface/Scaffold 兜底，环境色在根上给一次；同时阻尼系统超大字体（≤1.05×）
    // 与全沉浸无顶部黑边（仅横向避让挖孔，顶栏背景与底线贯穿至屏边）。
    val dampedGalleryDensity = remember(galleryDensity) {
        Density(galleryDensity.density, galleryDensity.fontScale.coerceAtMost(1.05f))
    }
    val cutoutPad = WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal).asPaddingValues()
    CompositionLocalProvider(
        LocalContentColor provides WotaText,
        LocalDensity provides dampedGalleryDensity
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0A0C10))) {
            Column(Modifier.fillMaxSize()) {
                val primaryTabs = remember(tabs) { tabs.take(3) }
                val tagTabs = remember(tabs) { tabs.drop(3) }
                val activeTabIndex = tabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                GalleryTopBar(
                    scope = scope,
                    mode = mode,
                    gridColumns = effectiveGridColumns,
                    maxColumns = galleryMaxCols,
                    cutoutPad = cutoutPad,
                    filterTabs = primaryTabs,
                    selectedFilterIndex = if (activeTabIndex < primaryTabs.size) activeTabIndex else -1,
                    onSelectFilter = { i, tab -> tabIndex = i; filter = tab.filter },
                    tagManageMode = tagManageMode,
                    onTagManageClick = {
                        if (!tagManageMode) {
                            tagManageMode = true
                        } else {
                            showTagBatchDialog = true
                        }
                    },
                    onTagManageLongClick = { tagManageMode = false },
                    onScope = { scope = it },
                    onMode = { mode = it },
                    onColumns = { n ->
                        columnsExplicit = true
                        gridColumns = n
                        prefs.edit().putInt(WotaSettings.KEY_GALLERY_COLUMNS, n).apply()
                    },
                    onBack = {
                        if (selectedKeys.isNotEmpty()) selectedKeys = emptySet() else onBack()
                    }
                )

                // 原「全部/收藏/回收站」行改为条件式 Tag 分类标签行：无自定义标签时不占任何空间。
                if (tagTabs.isNotEmpty() || tagManageMode) {
                    GalleryTagStrip(
                        tabs = tagTabs,
                        selected = activeTabIndex - primaryTabs.size,
                        cutoutPad = cutoutPad,
                        manageMode = tagManageMode,
                        onSelect = { i, tab -> tabIndex = primaryTabs.size + i; filter = tab.filter },
                        onReorderTags = { before, after ->
                            ops.reorderTags(before, after, tagHistory)
                        },
                        onRenameTag = { tag -> tagRenameTarget = tag },
                        onDeleteTag = { tag -> tagDeleteTargets = listOf(tag) }
                    )
                }

                // 权限受限但列表仍有内容（自录视频在 NONE/PARTIAL 下依然可见）时，
                // 空态文案落不到屏上；这条窄横幅把「为什么别家的视频不见了」说清楚（Y26）。
                val accessHint = accessState
                if (clips.isNotEmpty() && accessHint != null && needsMediaAccessHint(accessHint)) {
                    Box(Modifier.fillMaxWidth().padding(cutoutPad)) {
                        MediaAccessBanner(accessHint)
                    }
                }

                // 页签 / 布局切换：整块内容侧滑淡入。BOM 2023.10.01 落在 foundation 1.5.4，
                // 没有 animateItemPlacement，逐行位移动不了；这里只加 graphicsLayer，
                // 不重建 LazyGrid，免得两副网格同时解码缩略图。
                val motion = LocalMotion.current
                val density = LocalDensity.current
                val enterShift = remember { Animatable(0f) }
                val enterAlpha = remember { Animatable(1f) }
                var lastTabMode by remember { mutableStateOf<Pair<Int, ListMode>?>(null) }
                LaunchedEffect(tabIndex, mode) {
                    val prev = lastTabMode
                    lastTabMode = tabIndex to mode
                    // 进页首帧不入场，否则一打开媒体库就自己闪一下
                    if (prev == null) return@LaunchedEffect
                    val sign = when {
                        tabIndex > prev.first -> 1f
                        tabIndex < prev.first -> -1f
                        else -> 0f // 只换布局：没有左右语义，退化成纯淡入
                    }
                    enterShift.snapTo(sign * with(density) { GALLERY_ENTER_SLIDE_DP.dp.toPx() })
                    enterAlpha.snapTo(if (sign == 0f) 0.3f else 0.55f)
                    launch { enterAlpha.animateTo(1f, motion.float) }
                    enterShift.animateTo(0f, motion.float)
                }

                Box(
                    Modifier
                        .weight(1f)
                        .padding(cutoutPad)
                        .graphicsLayer {
                            alpha = enterAlpha.value
                            translationX = enterShift.value
                        }
                ) {
                    val isTrash = filter is ClipFilter.Trash
                    when (mode) {
                        ListMode.Timeline -> TimelineList(
                            clips,
                            isTrash,
                            listRefreshing,
                            accessState,
                            listFailure,
                            listLoaded,
                            openRow,
                            onMenu = openMenu,
                            onToggleLike = toggleLike
                        )
                        ListMode.Grid -> ClipGrid(
                            clips = clips,
                            columns = effectiveGridColumns,
                            isTrash = isTrash,
                            refreshing = listRefreshing,
                            access = accessState,
                            listFailure = listFailure,
                            loaded = listLoaded,
                            selectedKeys = selectedKeys,
                            onOpen = openRow,
                            onMenu = openMenu,
                            onToggleLike = toggleLike,
                            onOpenSeries = { sid -> seriesSheet = sid },
                            onToggleSelect = { c ->
                                val key = rowKeyOf(c)
                                selectedKeys =
                                    if (key in selectedKeys) selectedKeys - key else selectedKeys + key
                            }
                        )
                        ListMode.Fullscreen -> FullscreenBrowse(clips, listRefreshing, accessState, listFailure, listLoaded, openRow, compareRow, ops)
                    }
                }

                // 多选条从底边升起。退出动画期间 selectedKeys 已清空，动作数据钉在最后一次的
                // 快照上，否则滑出过程中会闪一帧「已选 0 个」。
                //
                // ⚠ **组级动作扇出**（#5 Step 4c）：多选里点中的是代表段，但分享 / 收藏 / 移入回收站 /
                // 还原 / 彻底删除这些动作必须落到**该系列的每一个成员**上 —— 否则会出现
                // 「只把首段移进回收站、其余段还在原地」的半截状态。
                // 扇出靠 `picked` 展开即可：既有的 ops 全都是「收一个 List」或「逐项调用」的形状，
                // 不需要为归组另开一套批量重载。
                val picked = SeriesGroup.expandSeriesTargets(clips.filter { rowKeyOf(it) in selectedKeys }, clips)
                var barSnapshot by remember { mutableStateOf(picked) }
                if (picked.isNotEmpty()) barSnapshot = picked
                AnimatedVisibility(
                    visible = picked.isNotEmpty(),
                    modifier = Modifier.padding(
                        start = if (galleryWidthDp < 520f) 16.dp else 32.dp,
                        end = if (galleryWidthDp < 520f) 16.dp else 32.dp,
                        bottom = if (galleryWidthDp < 520f) 16.dp else 28.dp
                    ),
                    enter = fadeIn(motion.float) + slideInVertically(motion.offset) { it },
                    exit = fadeOut(motion.float) + slideOutVertically(motion.offset) { it }
                ) {
                    SelectionBar(
                        count = barSnapshot.size,
                        trashedOnly = barSnapshot.all { it.isTrashed },
                        onShare = { ops.share(barSnapshot) },
                        onLike = { barSnapshot.forEach { ops.setLike(it, true) } },
                        onTrash = { ops.moveToTrash(barSnapshot) },
                        onRestore = { ops.restoreFromTrash(barSnapshot) },
                        onPurge = { purgeKeys = barSnapshot.mapTo(HashSet()) { rowKeyOf(it) } },
                        onClear = { selectedKeys = emptySet() }
                    )
                }

                // 批量彻底删除必须先过我们自己的确认框：改成直删之后没有系统授权框兜着了，
                // 少这一层就是「误触一次 = 不可恢复地删掉整批」（2026-09-27 真机误删过 19 个测试片）
                if (purgeKeys.isNotEmpty()) {
                    val doomed = clips.filter { rowKeyOf(it) in purgeKeys }
                    // 多选批量彻底删除与卡片菜单共用同一枚玻璃确认框（画布 09/10）：
                    // 逻辑/确认入口/disabled 门槛原样保留，只换呈现。
                    PurgeDialog(
                        title = stringResource(R.string.gallery_purge_title_many, doomed.size),
                        fileName = null,
                        fileSize = null,
                        confirmEnabled = doomed.isNotEmpty(),
                        onDismiss = { purgeKeys = emptySet() },
                        onConfirm = {
                            purgeKeys = emptySet()
                            if (doomed.isNotEmpty()) {
                                ops.deleteForever(
                                    doomed,
                                    pop = { selectedKeys = emptySet() },
                                    refresh = { repo.invalidate() }
                                )
                            }
                        }
                    )
                }

            }

            if (showTagBatchDialog) {
                TagBatchManageDialog(
                    tags = customTags,
                    tagCounts = tagCounts,
                    history = tagHistory,
                    ops = ops,
                    onDismiss = { showTagBatchDialog = false },
                    onTagRenamed = { oldTag, newTag ->
                        if (filter == ClipFilter.Tagged(oldTag)) {
                            filter = ClipFilter.Tagged(newTag)
                        }
                    }
                )
            }
            tagRenameTarget?.let { oldTag ->
                TagRenameDialog(
                    oldTag = oldTag,
                    existingTags = customTags,
                    onDismiss = { tagRenameTarget = null },
                    onConfirm = { newName ->
                        val normalized = TagSpace.normalize(newName)
                        tagRenameTarget = null
                        if (normalized != null && normalized != oldTag) {
                            if (filter == ClipFilter.Tagged(oldTag)) {
                                filter = ClipFilter.Tagged(normalized)
                            }
                            ops.renameTag(oldTag, normalized, customTags, tagHistory)
                        }
                    }
                )
            }
            tagDeleteTargets?.let { targets ->
                TagDeleteConfirmDialog(
                    tags = targets,
                    onDismiss = { tagDeleteTargets = null },
                    onConfirm = {
                        ops.deleteTags(targets, customTags, tagHistory)
                        tagDeleteTargets = null
                    }
                )
            }

            // 操作回执 Toast（画布 82 D / 13/14）：浮在页面顶部安全区内水平居中，不占网格/列表布局
            // 高度；最多 2 条纵向堆叠（间距 8 由 WotaNoticeStack 提供），新到替换最旧；每条独立驻留
            // 2600ms（进出场按当前 MotionMode）。纯展示、不挂点击入口，不拦截触摸；
            // 层级在页面内容之上、底部弹层（seriesSheet，层 3）之下。
            if (notices.isNotEmpty()) {
                WotaNoticeStack(
                    items = notices.map { notice ->
                        WotaNoticeData(
                            key = notice.key,
                            text = stringResource(notice.textRes),
                            tone = galleryNoticeTone(notice.textRes),
                        )
                    },
                    onExpire = { key -> notices = notices.filterNot { it.key == key } },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding(),
                )
            }

        // 网格组卡的子段弹层（#5 第 2 轮返修·乙）：整组操作走扇出，子段自己的 [⋯] 只管那一段。
        // 两条都复用上面那枚根级 CardMenu —— 弹层里不再另造一套菜单动作。
        seriesSheet?.let { sid ->
            SeriesSheet(
                seriesId = sid,
                clips = clips,
                onOpen = openRow,
                onDismiss = { seriesSheet = null },
                onPartMenu = { part -> menuTargets = listOf(part) },
                onGroupMenu = { rep -> menuTargets = SeriesGroup.expandSeriesTargets(listOf(rep), clips) },
                onToggleLike = toggleLike
            )
        }
        }
    }

    // 2026-10-02 排查「多选操作后立刻打开的『更多操作』菜单，点菜单项无响应」：
    // menuTargets 钉的是图标按下那一刻的片快照（组卡是多片的快照），批量操作的 repo.invalidate()
    // 重发可能在菜单打开之后才落地，菜单就拿着旧快照干活——收藏项对旧状态取反，撞上刚生效的
    // 批量收藏就是两次空写、零反馈（机理分析见下方 CardMenu 收藏项注释）。这里每个 id 都重新
    // 解析当前列表里的最新一份。
    //
    // Y27：**全部失配即关闭**，不再 `.ifEmpty { requested }` 回退旧快照——旧快照里的行已经
    // 不可见，动作会打到已删/已撤权的条目上。部分失配只保留仍在列表里的成员（组动作因此
    // 不会扇出到幽灵段）。重解析按**行 URI**：跨卷同号时按裸 id 会拿另一卷的行顶替。
    menuTargets?.takeIf { it.isNotEmpty() }?.let { requested ->
        val targets = requested.mapNotNull { r -> liveByKey[rowKeyOf(r)] }
        if (targets.isEmpty()) {
            LaunchedEffect(requested) { menuTargets = null }
        } else {
            CardMenu(
                targets = targets,
                ops = ops,
                onDismiss = { menuTargets = null },
                // 组卡对比必须开代表段（首段），不能拿输入顺序的第一个（可能是较晚分段，Y27）；
                // 代表段带着自己的真实行 URI 进路由，跨卷同号也不会拿错片。
                onCompare = { compareRow(SeriesGroup.representativeOf(targets) ?: targets.first()) }
            )
        }
    }
}

// region 顶栏

/** 列数按 2→3→4→5→2 循环；越界值（旧持久化数据里的 1 或 6）直接回到首档 */
internal fun nextColumnTier(current: Int): Int {
    val tiers = WotaSettings.GALLERY_COLUMN_TIERS
    val i = tiers.indexOf(current)
    return if (i < 0) tiers.first() else tiers[(i + 1) % tiers.size]
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryTopBar(
    scope: MediaScope,
    mode: ListMode,
    gridColumns: Int,
    maxColumns: Int,
    cutoutPad: PaddingValues,
    filterTabs: List<GalleryTab>,
    selectedFilterIndex: Int,
    onSelectFilter: (Int, GalleryTab) -> Unit,
    tagManageMode: Boolean,
    onTagManageClick: () -> Unit,
    onTagManageLongClick: () -> Unit,
    onScope: (MediaScope) -> Unit,
    onMode: (ListMode) -> Unit,
    onColumns: (Int) -> Unit,
    onBack: () -> Unit
) {
    val backDesc = stringResource(R.string.gallery_desc_back)
    val compactChips = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 520
    val titleStyle = TextStyle(
        fontSize = 16.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp
    )
    val groupShape = RoundedCornerShape(10.dp)
    val filterSegment: @Composable () -> Unit = {
        // 顶栏筛选项光学分段槽：全部 | 收藏 | 回收站（置于「媒体库」与「本应用」之间）
        Row(
            Modifier
                .height(32.dp)
                .clip(groupShape)
                .background(Color(0xFF141822))
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), groupShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            filterTabs.forEachIndexed { i, tab ->
                GallerySegmentItem(
                    label = tab.label,
                    selected = i == selectedFilterIndex,
                    accentSelected = true,
                    compact = compactChips,
                    onClick = { onSelectFilter(i, tab) }
                )
            }
        }
    }
    val tagManageButton: @Composable () -> Unit = {
        val shape = RoundedCornerShape(8.dp)
        val haptics = LocalHapticFeedback.current
        val bg = if (tagManageMode) Color(0xFF2563EB).copy(alpha = 0.34f) else Color.White.copy(alpha = 0.06f)
        val edge = if (tagManageMode) Color(0xFF60A5FA).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.14f)
        val ink = if (tagManageMode) Color(0xFFF8FAFC) else Color(0xFF94A3B8)
        Box(
            Modifier
                .height(32.dp)
                .clip(shape)
                .background(bg)
                .border(0.75.dp, edge, shape)
                .combinedClickable(
                    onClick = onTagManageClick,
                    onLongClick = {
                        if (tagManageMode) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTagManageLongClick()
                        }
                    }
                )
                .padding(horizontal = if (compactChips) 8.dp else 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.gallery_tag_manage),
                style = TextStyle(
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (tagManageMode) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = ink,
                maxLines = 1
            )
        }
    }
    val backButton: @Composable () -> Unit = {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .clickable(onClick = onBack)
                .semantics { contentDescription = backDesc },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = null,
                tint = Color(0xFFF1F5F9),
                modifier = Modifier.size(18.dp)
            )
        }
    }
    val chips: @Composable () -> Unit = {
        // 作用域光学分段槽：本应用 | 手机相册
        val groupShape = RoundedCornerShape(10.dp)
        Row(
            Modifier
                .height(32.dp)
                .clip(groupShape)
                .background(Color(0xFF141822))
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), groupShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            GallerySegmentItem(
                label = stringResource(R.string.gallery_scope_wota),
                selected = scope == MediaScope.WotaLibrary,
                accentSelected = true,
                compact = compactChips,
                onClick = { onScope(MediaScope.WotaLibrary) }
            )
            GallerySegmentItem(
                label = stringResource(R.string.gallery_scope_album),
                selected = scope == MediaScope.AllVideos,
                accentSelected = true,
                compact = compactChips,
                onClick = { onScope(MediaScope.AllVideos) }
            )
        }
        Spacer(Modifier.width(if (compactChips) 8.dp else 12.dp))
        // 列数微胶囊（仅网格且有多列可选时显示）
        if (mode == ListMode.Grid && maxColumns > 2) {
            val colShape = RoundedCornerShape(9.dp)
            Row(
                Modifier
                    .height(30.dp)
                    .clip(colShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), colShape)
                    .clickable { onColumns(nextGalleryColumnsWithin(gridColumns, maxColumns)) }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.GridView,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.gallery_cols_fmt, gridColumns),
                    style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFFDCE7F7),
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(if (compactChips) 8.dp else 10.dp))
        }
        // 视图模式光学分段槽：时间线 | 网格 | 全屏
        Row(
            Modifier
                .height(32.dp)
                .clip(groupShape)
                .background(Color(0xFF141822))
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), groupShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            GallerySegmentItem(
                label = stringResource(R.string.gallery_mode_timeline),
                selected = mode == ListMode.Timeline,
                accentSelected = false,
                compact = compactChips,
                onClick = { onMode(ListMode.Timeline) }
            )
            GallerySegmentItem(
                label = stringResource(R.string.gallery_mode_grid),
                selected = mode == ListMode.Grid,
                accentSelected = false,
                compact = compactChips,
                onClick = { onMode(ListMode.Grid) }
            )
            GallerySegmentItem(
                label = stringResource(R.string.gallery_mode_full),
                selected = mode == ListMode.Fullscreen,
                accentSelected = false,
                compact = compactChips,
                onClick = { onMode(ListMode.Fullscreen) }
            )
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1117))
    ) {
        val narrow = maxWidth < 520.dp
        Column(Modifier.fillMaxWidth()) {
            if (narrow) {
                Column(Modifier.fillMaxWidth().padding(cutoutPad)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        backButton()
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.gallery_title),
                            style = titleStyle,
                            color = Color(0xFFF8FAFC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filterSegment()
                            tagManageButton()
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        chips()
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(cutoutPad)
                        .height(52.dp)
                        .padding(start = 14.dp, end = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    backButton()
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = titleStyle,
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(14.dp))
                    Box(
                        Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            filterSegment()
                            Spacer(Modifier.width(8.dp))
                            tagManageButton()
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(contentAlignment = Alignment.CenterEnd) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            chips()
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.10f))
            )
        }
    }
}

@Composable
private fun GallerySegmentItem(
    label: String,
    selected: Boolean,
    accentSelected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val segShape = RoundedCornerShape(7.dp)
    val bg = when {
        selected && accentSelected -> Color(0xFF2563EB).copy(alpha = 0.28f)
        selected -> Color.White.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val borderColor = when {
        selected && accentSelected -> Color(0xFF60A5FA).copy(alpha = 0.85f)
        selected -> Color.White.copy(alpha = 0.22f)
        else -> Color.Transparent
    }
    val textColor = when {
        selected && accentSelected -> Color(0xFFF8FAFC)
        selected -> Color(0xFFF1F5F9)
        else -> Color(0xFF8B95A5)
    }
    Box(
        Modifier
            .fillMaxHeight()
            .clip(segShape)
            .background(bg)
            .then(
                if (selected) Modifier.border(0.75.dp, borderColor, segShape) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryTagStrip(
    tabs: List<GalleryTab>,
    selected: Int,
    cutoutPad: PaddingValues,
    manageMode: Boolean,
    onSelect: (Int, GalleryTab) -> Unit,
    onReorderTags: (before: List<String>, after: List<String>) -> Unit,
    onRenameTag: (String) -> Unit,
    onDeleteTag: (String) -> Unit
) {
    if (manageMode && tabs.isEmpty()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C0F14))
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(cutoutPad)
                    .height(38.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.gallery_tag_manage_empty),
                    style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp),
                    color = Color(0xFF94A3B8)
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
        }
        return
    }
    val customTags = remember(tabs) { tabs.mapNotNull { (it.filter as? ClipFilter.Tagged)?.tag } }
    val untaggedLabel = remember(tabs) { tabs.firstOrNull { it.filter is ClipFilter.Untagged }?.label ?: "" }
    val selectedFilter = remember(tabs, selected) { tabs.getOrNull(selected)?.filter }
    var draftCustomTags by remember { mutableStateOf(customTags) }
    var dragTag by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    val itemWidths = remember { mutableStateMapOf<String, Int>() }
    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 8.dp.toPx() } }
    val latestCustomTags by rememberUpdatedState(customTags)
    val latestOnReorderTags by rememberUpdatedState(onReorderTags)

    LaunchedEffect(customTags) {
        if (dragTag == null) draftCustomTags = customTags
    }

    val displayTabs = remember(draftCustomTags, untaggedLabel) {
        if (untaggedLabel.isNotEmpty()) GalleryTabs.buildTagTabs(draftCustomTags, untaggedLabel)
        else draftCustomTags.map { GalleryTab(ClipFilter.Tagged(it), it) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(selected, displayTabs.size) {
        if (selected in displayTabs.indices) {
            val outOfView = listState.layoutInfo.visibleItemsInfo.none { it.index == selected }
            if (outOfView) listState.animateScrollToItem(selected)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0F14))
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(cutoutPad)
                .height(38.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(
                items = displayTabs,
                key = { _, tab ->
                    when (val f = tab.filter) {
                        is ClipFilter.Tagged -> "tag:${f.tag}"
                        else -> "sys:${tab.label}"
                    }
                }
            ) { i, tab ->
                val isUntagged = tab.filter is ClipFilter.Untagged
                val tagName = (tab.filter as? ClipFilter.Tagged)?.tag
                val active = tab.filter == selectedFilter
                val isDragging = tagName != null && tagName == dragTag
                val disabledInManage = manageMode && isUntagged
                val chipShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .widthIn(max = 156.dp)
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else 0f
                            scaleX = if (isDragging) 1.04f else 1f
                            scaleY = if (isDragging) 1.04f else 1f
                        }
                        .onSizeChanged { if (tagName != null) itemWidths[tagName] = it.width }
                        .clip(chipShape)
                        .background(
                            when {
                                isDragging -> Color(0xFF2563EB).copy(alpha = 0.45f)
                                active -> Color(0xFF2563EB).copy(alpha = 0.28f)
                                else -> Color.White.copy(alpha = 0.05f)
                            }
                        )
                        .border(
                            0.75.dp,
                            when {
                                isDragging -> Color(0xFF93C5FD)
                                active -> Color(0xFF60A5FA).copy(alpha = 0.85f)
                                else -> Color.White.copy(alpha = 0.12f)
                            },
                            chipShape
                        )
                        .then(
                            if (disabledInManage) Modifier
                            else Modifier.combinedClickable(
                                onClick = {
                                    if (manageMode) {
                                        if (tagName != null) onRenameTag(tagName)
                                    } else {
                                        onSelect(i, tab)
                                    }
                                },
                                onLongClick = {
                                    if (manageMode && tagName != null) onDeleteTag(tagName)
                                }
                            )
                        )
                        .padding(start = if (manageMode && tagName != null) 4.dp else 10.dp, end = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (disabledInManage) Modifier.graphicsLayer { alpha = 0.42f } else Modifier
                    ) {
                        if (manageMode && tagName != null) {
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .pointerInput(tagName) {
                                        detectDragGestures(
                                            onDragStart = {
                                                dragTag = tagName
                                                dragOffsetX = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val currentList = draftCustomTags
                                                val curIdx = currentList.indexOf(tagName)
                                                if (curIdx < 0) return@detectDragGestures
                                                dragOffsetX += dragAmount.x
                                                val curW = itemWidths[tagName] ?: 200
                                                if (dragOffsetX > 0f && curIdx < currentList.lastIndex) {
                                                    val nextTag = currentList[curIdx + 1]
                                                    val nextW = itemWidths[nextTag] ?: 200
                                                    val step = ((curW + nextW) / 2f + spacingPx).coerceAtLeast(48f)
                                                    val threshold = step * 0.55f
                                                    if (dragOffsetX > threshold) {
                                                        val mutable = currentList.toMutableList()
                                                        mutable[curIdx] = nextTag
                                                        mutable[curIdx + 1] = tagName
                                                        draftCustomTags = mutable
                                                        dragOffsetX -= threshold
                                                    }
                                                } else if (dragOffsetX < 0f && curIdx > 0) {
                                                    val prevTag = currentList[curIdx - 1]
                                                    val prevW = itemWidths[prevTag] ?: 200
                                                    val step = ((curW + prevW) / 2f + spacingPx).coerceAtLeast(48f)
                                                    val threshold = step * 0.55f
                                                    if (dragOffsetX < -threshold) {
                                                        val mutable = currentList.toMutableList()
                                                        mutable[curIdx] = prevTag
                                                        mutable[curIdx - 1] = tagName
                                                        draftCustomTags = mutable
                                                        dragOffsetX += threshold
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                if (draftCustomTags != latestCustomTags) {
                                                    latestOnReorderTags(latestCustomTags, draftCustomTags)
                                                }
                                                dragTag = null
                                                dragOffsetX = 0f
                                            },
                                            onDragCancel = {
                                                draftCustomTags = latestCustomTags
                                                dragTag = null
                                                dragOffsetX = 0f
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DragIndicator,
                                    contentDescription = null,
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = tab.label,
                            style = TextStyle(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (active || isDragging) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (active || isDragging) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (manageMode && displayTabs.isNotEmpty()) {
                item(key = "manage_hint") {
                    Text(
                        text = stringResource(R.string.gallery_tag_manage_hint),
                        style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp),
                        color = Color(0xFF64748B),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}

// endregion

// region 多选操作条

/**
 * 长按卡片进入多选：批量分享（ACTION_SEND_MULTIPLE）/ 收藏 / 回收站 / 彻底删除。
 *
 * 整批都已在回收站里时（只有「回收站」页签会出现这种选择）动作要换向：给「还原」，
 * 不再摆那颗点了没意义的「移入回收站」。
 */
@Composable
private fun SelectionBar(
    count: Int,
    trashedOnly: Boolean,
    onShare: () -> Unit,
    onLike: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
    onClear: () -> Unit
) {
    // 画布 01 多选条：1536×60、r20、#1A1A1A 玻璃条 + brand 45% 1vp 边；动作由图标改文字操作。
    // r20 不在官方圆角阶梯，按规格默认值 [GallerySelectionCorner] 落地并登记冲突（§6-5）。
    // 宽屏保持单行（动作组横滚、计数常显）；<520dp 竖屏改两行：上行「已选 N 项 + 退出多选」，
    // 下行 4 枚动作均分 48dp 高命中，彻底删除/退出多选不再被右缘裁掉。
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth < 480.dp
        val glassShape = RoundedCornerShape(16.dp)
        val actions: @Composable () -> Unit = {
            GallerySelectionAction(
                label = stringResource(R.string.gallery_menu_share),
                icon = Icons.Outlined.Share,
                onClick = onShare
            )
            GallerySelectionAction(
                label = stringResource(R.string.gallery_select_like),
                icon = Icons.Outlined.FavoriteBorder,
                onClick = onLike
            )
            if (trashedOnly) {
                GallerySelectionAction(
                    label = stringResource(R.string.gallery_menu_restore),
                    icon = Icons.Outlined.Restore,
                    onClick = onRestore
                )
            } else {
                GallerySelectionAction(
                    label = stringResource(R.string.gallery_menu_trash),
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = onTrash
                )
            }
            GallerySelectionAction(
                label = stringResource(R.string.gallery_select_delete),
                icon = Icons.Outlined.Delete,
                color = Color(0xFFF87171),
                fontWeight = FontWeight.SemiBold,
                onClick = onPurge
            )
        }
        val countBadge: @Composable () -> Unit = {
            val badgeShape = RoundedCornerShape(8.dp)
            Box(
                Modifier
                    .clip(badgeShape)
                    .background(Color(0xFF2563EB).copy(alpha = 0.24f))
                    .border(0.75.dp, Color(0xFF60A5FA).copy(alpha = 0.70f), badgeShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.gallery_selected_count, count),
                    style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFE0F2FE),
                    maxLines = 1
                )
            }
        }
        if (narrow) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .wotaGlass(
                        tier = WotaGlass.regular,
                        shape = glassShape,
                        tint = Color(0xFF131720),
                        borderColor = Color(0xFF60A5FA),
                        borderAlpha = 0.45f,
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().height(42.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    countBadge()
                    Spacer(Modifier.weight(1f))
                    GallerySelectionAction(
                        label = stringResource(R.string.gallery_select_clear),
                        icon = Icons.Outlined.Close,
                        color = Color(0xFF94A3B8),
                        onClick = onClear
                    )
                }
                Row(
                    Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    actions()
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .wotaGlass(
                        tier = WotaGlass.regular,
                        shape = glassShape,
                        tint = Color(0xFF131720),
                        borderColor = Color(0xFF60A5FA),
                        borderAlpha = 0.45f,
                    )
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                countBadge()
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(
                        Modifier
                            .fillMaxHeight()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        actions()
                        Box(
                            Modifier
                                .width(0.5.dp)
                                .height(18.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        GallerySelectionAction(
                            label = stringResource(R.string.gallery_select_clear),
                            icon = Icons.Outlined.Close,
                            color = Color(0xFF94A3B8),
                            onClick = onClear
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GallerySelectionAction(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    color: Color = Color(0xFFF1F5F9),
    fontWeight: FontWeight = FontWeight.Medium
) {
    Row(
        Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = fontWeight),
            color = color,
            maxLines = 1
        )
    }
}

// endregion

// region 时间线

@Composable
private fun TimelineList(
    clips: List<VideoClip>,
    isTrash: Boolean,
    refreshing: Boolean,
    access: MediaAccessState?,
    listFailure: MediaListFailure?,
    loaded: Boolean,
    onOpen: (VideoClip) -> Unit,
    onMenu: (VideoClip) -> Unit,
    onToggleLike: (VideoClip) -> Unit
) {
    val app = LocalContext.current.applicationContext
    val listState = rememberLazyListState()
    val scrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    LaunchedEffect(scrolling) { ThumbLoader.paused = scrolling }
    DisposableEffect(Unit) { onDispose { ThumbLoader.paused = false } }
    val emptyState = galleryEmptyState(clips.isEmpty(), refreshing, access, listFailure, loaded)
    if (emptyState != GalleryEmptyState.LIST) {
        EmptySlot(emptyState, if (isTrash) R.string.gallery_trash_empty else R.string.gallery_empty)
        return
    }

    // 分段系列（#5 Step 4c）：同一次录制的多段折成一行，点开内联列出子项。
    // 折叠是**纯视觉**的 —— 不做任何媒体字节拼接（那要解码 + 重编码时间线，本仓没有这能力）。
    // 展开态只活在屏内 remember 里，不持久化。
    val entries = remember(clips) { SeriesGroup.galleryEntries(clips) }
    val entryByRep = remember(entries) { entries.associateBy { rowKeyOf(it.clip) } }
    var expandedSeries by remember { mutableStateOf(emptySet<Long>()) }

    // 每天只保留**代表段**那一行：组内其余成员已经在 parts 里，不许再单独出行
    // （否则一次录制会在列表里重复出现两遍）。这一步必须在 LazyColumn 之外算：
    // LazyListScope.forEach 的 lambda 不是 @Composable，里面调 remember 编译不过。
    val reps = remember(clips, entries) { clips.filter { entryByRep.containsKey(rowKeyOf(it)) } }
    val groups = remember(reps, app) { groupTimeline(reps, app) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        groups.forEach { g ->
            item(key = "d_${g.dayKey}") {
                Text(
                    g.label,
                    style = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
                    color = WotaColor.textMid,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            items(g.clips, key = { rowKeyOf(it) }) { clip ->
                val entry = entryByRep[rowKeyOf(clip)]
                val sid = entry?.seriesId
                val count = entry?.seriesCount
                val isSeries = count != null
                // 提到局部 val：seriesCount 是带自定义 getter 的属性，Kotlin 不会对它 smart cast，
                // 直接把 Int? 传给 stringResource 的 Any 形参编译不过。
                val open = sid != null && sid in expandedSeries
                Column {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                // 系列行：第一次点开内联展开，再点收起；单片行照旧去播放
                                if (sid != null) {
                                    expandedSeries =
                                        if (open) expandedSeries - sid else expandedSeries + sid
                                } else onOpen(clip)
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoThumbnail(
                            clip.uri,
                            Modifier
                                .size(width = 78.dp, height = 58.dp)
                                .clip(RoundedCornerShape(WotaShape.level3))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                // 组标题取代表段（首段）的名字，不发明新名
                                entry?.title ?: clip.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WotaColor.textHi
                            )
                            Text(
                                text = if (isSeries) {
                                    // 角标：共 N 段 · 总时长
                                    stringResource(R.string.gallery_series_count, count!!) +
                                        " · " + formatDuration(entry.totalDurationMs)
                                } else {
                                    "${formatDuration(clip.durationMs)} · ${formatSize(clip.sizeBytes)}"
                                },
                                style = MonoStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = WotaColor.textMid
                            )
                            TagPills(entry?.rep?.tags ?: clip.tags)
                        }
                        if (isSeries) {
                            Icon(
                                imageVector = if (open) Icons.Outlined.Close else Icons.Outlined.Add,
                                contentDescription = stringResource(
                                    if (open) R.string.gallery_desc_collapse_series
                                    else R.string.gallery_desc_expand_series
                                ),
                                tint = WotaColor.textMid,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val likeTarget = entry?.rep ?: clip
                        LikeHeart(
                            liked = likeTarget.liked,
                            onToggle = { onToggleLike(likeTarget) },
                            contentDescription = stringResource(
                                if (likeTarget.liked) R.string.gallery_desc_liked else R.string.gallery_desc_unliked
                            )
                        )
                        GalleryRowMenuIcon(
                            description = stringResource(R.string.gallery_desc_menu),
                            onClick = { onMenu(likeTarget) }
                        )
                    }
                    // 展开：子段内联缩进列出（网格不能套网格，故只有时间线走内联展开）
                    if (open && entry != null) {
                        entry.parts.drop(1).forEach { part -> TimelinePartRow(part, onOpen) }
                    }
                }
            }
        }
    }
}

/** 展开态下的子段行：缩进一档 + 前缀序号，视觉上明确是「属于上面那一次录制」 */
@Composable
private fun TimelinePartRow(part: VideoClip, onOpen: (VideoClip) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(part) }
            .padding(start = 44.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.gallery_part_prefix, part.partIndex ?: 0),
            style = MonoStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
            color = WotaColor.textMid
        )
        Spacer(Modifier.width(10.dp))
        VideoThumbnail(part.uri, Modifier.size(width = 52.dp, height = 38.dp).clip(RoundedCornerShape(WotaShape.level2)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                part.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = WotaColor.textHi
            )
            Text(
                "${formatDuration(part.durationMs)} · ${formatSize(part.sizeBytes)}",
                style = MonoStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = WotaColor.textMid
            )
        }
        if (part.liked) {
            Icon(
                Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.gallery_desc_liked),
                tint = WotaRec,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * 列表行/子段行的更多菜单钮：复用 P0 玻璃圆钮 [WotaIconButton]，外层再撑 48dp 命中区
 * （原私有 `ToolIcon` 的 r6 实底已移除，tmp/p1-gallery-spec.md §4）。
 */
@Composable
private fun GalleryRowMenuIcon(description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(WotaHit.min)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        WotaIconButton(
            image = Icons.Outlined.Tune,
            description = description,
            onClick = onClick,
            size = 38.dp,
            glyph = 18.dp
        )
    }
}

// endregion

// region 网格

@Composable
private fun ClipGrid(
    clips: List<VideoClip>,
    columns: Int,
    isTrash: Boolean,
    refreshing: Boolean,
    access: MediaAccessState?,
    listFailure: MediaListFailure?,
    loaded: Boolean,
    selectedKeys: Set<String>,
    onOpen: (VideoClip) -> Unit,
    onMenu: (VideoClip) -> Unit,
    onToggleLike: (VideoClip) -> Unit,
    onOpenSeries: (Long) -> Unit,
    onToggleSelect: (VideoClip) -> Unit
) {
    val gridState = rememberLazyGridState()
    val scrolling by remember { derivedStateOf { gridState.isScrollInProgress } }
    LaunchedEffect(scrolling) { ThumbLoader.paused = scrolling }
    DisposableEffect(Unit) { onDispose { ThumbLoader.paused = false } }
    val emptyState = galleryEmptyState(clips.isEmpty(), refreshing, access, listFailure, loaded)
    if (emptyState != GalleryEmptyState.LIST) {
        EmptySlot(emptyState, if (isTrash) R.string.gallery_trash_empty else R.string.gallery_empty)
        return
    }

    // 分段系列（#5 第 2 轮返修·乙）：网格与时间线**走同一条归组**（同一个 collapse 旋钮，
    // 不许各视图自己折一遍），折叠同样只是视觉折叠、不做任何媒体字节拼接。
    // 只保留代表段那一行：组内其余成员已经在 parts 里（网格里由子段弹层列出），不许再单独占格。
    // 归组算在 LazyVerticalGrid 之外：LazyGridScope.forEach 的 lambda 不是 @Composable，里面调 remember 编译不过。
    val entries = remember(clips) { SeriesGroup.galleryEntries(clips) }
    val entryByRep = remember(entries) { entries.associateBy { rowKeyOf(it.clip) } }
    val reps = remember(clips, entries) { clips.filter { entryByRep.containsKey(rowKeyOf(it)) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fontScale = LocalDensity.current.fontScale
        val metrics = galleryGridMetrics(maxWidth.value, columns, fontScale)
        LazyVerticalGrid(
            columns = GridCells.Fixed(metrics.columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            // 宽屏按画布 01：左右 32、首行 26、卡距 16、行距 28、底 24；
            // 竖屏窄宽按 metrics 收紧页边 16 / 卡距 12 / 行距 20，保证 2 列卡片清晰可读
            contentPadding = PaddingValues(
                start = metrics.pageMarginDp.dp,
                end = metrics.endMarginDp.dp,
                top = metrics.topPadDp.dp,
                bottom = metrics.bottomPadDp.dp
            ),
            verticalArrangement = Arrangement.spacedBy(metrics.rowGapDp.dp),
            horizontalArrangement = Arrangement.spacedBy(metrics.columnGapDp.dp)
        ) {
            items(reps, key = { rowKeyOf(it) }) { clip ->
                val entry = entryByRep[rowKeyOf(clip)]
                val sid = entry?.seriesId
                // seriesCount 是带自定义 getter 的属性，Kotlin 不会对它 smart cast ⇒ 提到局部 val
                val count = entry?.seriesCount
                val isGroup = entry != null && count != null
                ClipCard(
                    clip = clip,
                    title = entry?.title ?: clip.name,
                    selected = rowKeyOf(clip) in selectedKeys,
                    // 角标与时间线同一套令牌与文案（strings_gallery.xml 的 gallery_series_count）
                    seriesBadge = if (isGroup) {
                        stringResource(R.string.gallery_series_count, count!!)
                    } else null,
                    durationText = formatDuration(if (isGroup) entry!!.totalDurationMs else clip.durationMs),
                    metaText = galleryMetaText(clip),
                    cornerDp = metrics.cornerDp.dp,
                    compact = metrics.compact,
                    scrimHeightDp = metrics.scrimHeightDp.dp,
                    titleMaxLines = if (metrics.compact) 2 else 1,
                    onClick = {
                        if (selectedKeys.isNotEmpty()) onToggleSelect(clip)
                        // 组卡点开列子段（网格里没有内联展开的余地）；单片卡照旧去播放
                        else if (sid != null) onOpenSeries(sid) else onOpen(clip)
                    },
                    onLongClick = { onToggleSelect(clip) },
                    onToggleLike = { onToggleLike(entry?.rep ?: clip) },
                    onMenu = { onMenu(clip) }
                )
            }
        }
    }
}

/**
 * 画布 01 卡下元信息：`1080×1920 · 25.4 MB`（9sp Mono #A6A6A6）。
 * 画布上的 `25p` 来自 `VideoClip` 没有的 fps 字段（tmp/p1-gallery-spec.md §6-7）：
 * 本轮不为显示 fps 改数据层，宽高缺失（0）时回落为仅文件大小。
 */
private fun galleryMetaText(clip: VideoClip): String =
    if (clip.width > 0 && clip.height > 0) {
        "${clip.width}×${clip.height} · ${formatSize(clip.sizeBytes)}"
    } else {
        formatSize(clip.sizeBytes)
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipCard(
    clip: VideoClip,
    title: String,
    selected: Boolean,
    seriesBadge: String?,
    durationText: String,
    metaText: String,
    cornerDp: Dp = 16.dp,
    compact: Boolean = false,
    scrimHeightDp: Dp = 46.dp,
    titleMaxLines: Int = 1,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleLike: () -> Unit,
    onMenu: () -> Unit
) {
    // 专业监视器风格 16:9 封面卡：利落圆角 + 底部柔和垂直渐隐暗幕（去除生硬横线灰框）+ 微玻璃角标
    val cardShape = RoundedCornerShape(minOf(cornerDp, 12.dp))
    val borderWidth = if (selected) 2.dp else 0.75.dp
    val borderColor = if (selected) Color(0xFF3B82F6) else Color.White.copy(alpha = 0.12f)
    val menuDesc = stringResource(R.string.gallery_desc_menu)
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(cardShape)
                .background(Color(0xFF141822))
                .border(borderWidth, borderColor, cardShape)
        ) {
            VideoThumbnail(clip.uri, Modifier.fillMaxSize())
            // 底部柔和电影级渐隐暗幕（确保时长徽标在任何亮画面上都清晰且无生硬边框）
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(scrimHeightDp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            // 时长微标：深黑半透玻璃 + 0.5dp 细边 + Mono 亮白
            val pillShape = RoundedCornerShape(6.dp)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = if (compact) 6.dp else 8.dp, bottom = if (compact) 6.dp else 8.dp)
                    .clip(pillShape)
                    .background(Color(0xFF0A0D14).copy(alpha = 0.78f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), pillShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = durationText,
                    style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFFF8FAFC),
                    maxLines = 1
                )
            }
            // 选中角标：电影蓝实圆 + 精准矢量白勾
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 8.dp, top = 8.dp)
                        .size(22.dp)
                        .background(Color(0xFF2563EB), CircleShape)
                        .border(1.dp, Color(0xFF93C5FD), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            // 系列段数徽标：深黑微玻璃胶囊
            if (seriesBadge != null) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = if (selected) 36.dp else 8.dp, top = 8.dp)
                        .clip(pillShape)
                        .background(Color(0xFF0A0D14).copy(alpha = 0.76f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.16f), pillShape)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = seriesBadge,
                        style = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFF1F5F9),
                        maxLines = 1
                    )
                }
            }
            // 右上角微玻璃状态与菜单组（收藏心 + 回收站标 + 更多按钮，亮画面同样锐利）
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (clip.isTrashed) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0D14).copy(alpha = 0.65f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Restore,
                            contentDescription = stringResource(R.string.gallery_desc_trashed),
                            tint = Color(0xFFF1F5F9),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                CardLikeButton(
                    liked = clip.liked,
                    onToggle = onToggleLike
                )
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0D14).copy(alpha = 0.68f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable(onClick = onMenu)
                        .semantics { contentDescription = menuDesc },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = null,
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
            color = Color(0xFFF1F5F9),
            maxLines = titleMaxLines,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = metaText,
            style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
            color = Color(0xFF8B95A5),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TagPills(clip.tags)
    }
}

/** 网格卡片右上角即时收藏微玻璃圆钮（紧邻 `...` 菜单左侧，与设置页动画风格联动）。 */
@Composable
private fun CardLikeButton(liked: Boolean, onToggle: () -> Unit) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) motion.pressScale else 1f,
        motion.press,
        label = "cardLikePress"
    )
    val popScale = remember { Animatable(1f) }
    var prevLiked by remember { mutableStateOf(liked) }
    LaunchedEffect(liked, motion.mode, motion.magneticEnabled) {
        if (liked && !prevLiked && motion.mode != MotionMode.PLAIN && motion.magneticEnabled) {
            popScale.snapTo(0.76f)
            popScale.animateTo(1f, motion.float)
        } else if (!liked) {
            popScale.snapTo(1f)
        }
        prevLiked = liked
    }
    val likeDesc = stringResource(
        if (liked) R.string.gallery_desc_liked else R.string.gallery_desc_unliked
    )
    Box(
        Modifier
            .size(24.dp)
            .graphicsLayer {
                val s = pressScale * popScale.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(Color(0xFF0A0D14).copy(alpha = 0.68f))
            .border(
                0.5.dp,
                if (liked) Color(0xFFFB7185).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.16f),
                CircleShape
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onToggle
            )
            .semantics { contentDescription = likeDesc },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = if (liked) Color(0xFFFB7185) else Color(0xFFE2E8F0),
            modifier = Modifier.size(13.dp)
        )
    }
}

/**
 * 网格组卡的子段弹层（#5 第 2 轮返修·乙）。容器复用本仓既有的 [BottomPanel]（录制页/对比页同一枚
 * 自绘半模态，不新造）；本函数只管内容：**顶部一行动作是整组操作**，下面每段一行。
 *
 * 只钉 [seriesId] 进状态、不钉 [GalleryEntry] 快照，面板每次重组按**当前** [clips] 重新解析：
 * 整组被移入回收站 / 删除后这一组会从列表里消失，`visible` 随之落回 false，面板自己收起。
 *
 * 两条动作出口都不在这里展开，交给调用方（[GalleryScreen] 根部，与根级 [CardMenu] 共用）：
 * - [onGroupMenu] 收**代表段**，调用方经 [SeriesGroup.expandSeriesTargets] 扇出到整组；
 * - [onPartMenu] 收**该段**，调用方只包一层 `listOf` —— 子段的 [⋯] 只管它自己。
 */
@Composable
private fun SeriesSheet(
    seriesId: Long,
    clips: List<VideoClip>,
    onOpen: (VideoClip) -> Unit,
    onDismiss: () -> Unit,
    onPartMenu: (VideoClip) -> Unit,
    onGroupMenu: (VideoClip) -> Unit,
    onToggleLike: (VideoClip) -> Unit
) {
    val entry = remember(clips, seriesId) { SeriesGroup.galleryEntries(clips).firstOrNull { it.seriesId == seriesId } }
    val count = entry?.seriesCount
    // 副标题与网格组卡的角标同一套令牌与文案。判据写成 `entry != null && count != null` 而不是
    // 只判 count：seriesCount 有自己的 getter 语义，两者不等价，写在一起编译器才给得出两条 smart cast
    val badge = if (entry != null && count != null) {
        stringResource(R.string.gallery_series_count, count) + " · " + formatDuration(entry.totalDurationMs)
    } else null
    BottomPanel(
        visible = entry != null,
        onDismiss = onDismiss,
        title = entry?.title.orEmpty(),
        subtitle = badge
    ) {
        if (entry != null && count != null) {
            // 顶部：整组操作（与时间线大卡 [⋯] 同一串菜单，作用范围扩到全部段）
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onGroupMenu(entry.rep) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Tune, null, tint = WotaColor.textMid, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.gallery_group_ops, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WotaColor.textHi,
                    modifier = Modifier.weight(1f)
                )
            }
            DividerLine()
            entry.parts.forEach { part ->
                SeriesPartRow(
                    part = part,
                    onOpen = { onOpen(part) },
                    onMenu = { onPartMenu(part) },
                    onToggleLike = { onToggleLike(part) }
                )
            }
        }
    }
}

/** 弹层里的子段行：缩略图 / 名字 / 时长 + 这一段自己的 [⋯]（只管这一段，不扇出） */
@Composable
private fun SeriesPartRow(
    part: VideoClip,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
    onToggleLike: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumbnail(part.uri, Modifier.size(width = 52.dp, height = 38.dp).clip(RoundedCornerShape(WotaShape.level2)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.gallery_part_prefix, part.partIndex ?: 0) + " · " + part.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = WotaColor.textHi
            )
            Text(
                "${formatDuration(part.durationMs)} · ${formatSize(part.sizeBytes)}",
                style = MonoStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = WotaColor.textMid
            )
        }
        LikeHeart(
            liked = part.liked,
            onToggle = { onToggleLike() },
            contentDescription = stringResource(
                if (part.liked) R.string.gallery_desc_liked else R.string.gallery_desc_unliked
            )
        )
        GalleryRowMenuIcon(
            description = stringResource(R.string.gallery_desc_menu),
            onClick = onMenu
        )
    }
}

/**
 * 卡片操作：收藏 / 对比 / 分享 / 进回收站 / 还原 / 彻底删除 / tag / 重命名。
 *
 * [targets] 是**这次菜单真正要动到的片**：调用方已在入口处经 [SeriesGroup.expandSeriesTargets]
 * 展开成列表（组卡传整组、退化成单片与单段片的卡传单片），本函数只负责按目标列表发动作。
 * 分成两族的理由：
 * - **扇出到 [targets] 全部**：分享 / 移入回收站 / 还原 / 彻底删除。否则会出现「只把首段移进
 *   回收站、其余段还在原地」的半截状态；[MediaOps] 这四项本来就收 List，动作面零改动。
 * - **只作用在代表段** `targets.first()`：收藏是**取反**开关（对全组取反会给出互相矛盾的结果），
 *   对比 / 重命名 / 分类标签在 [MediaActions] 里都是单片签名，上一轮已裁决**不新增**批量重载。
 */
@Composable
private fun CardMenu(targets: List<VideoClip>, ops: MediaOps, onDismiss: () -> Unit, onCompare: () -> Unit) {
    // Y27：组卡的单片动作（收藏/标签/重命名/对比）必须落在代表段（首段），
    // 不能拿输入顺序第一个——媒体库是 DATE_ADDED DESC，那是较晚的一段。
    val clip = SeriesGroup.representativeOf(targets) ?: targets.first()
    val repo = rememberMediaRepo()
    var tagDialog by remember { mutableStateOf(false) }
    var renameDialog by remember { mutableStateOf(false) }
    var purgeDialog by remember { mutableStateOf(false) }

    // 紧凑菜单弹层替代 AlertDialog：后者 24dp 内边距把 8 项撑出屏幕，「分类标签/重命名/彻底删除」根本点不到。
    // 二级对话框打开时**不组合**菜单 Popup（状态仍留在本 CardMenu，菜单卸载不会带走对话框），
    // 否则 API<31 玻璃回退下整列菜单会透过对话框叠影；二级框关闭时同步 onDismiss 收起菜单。
    if (!tagDialog && !renameDialog && !purgeDialog) {
        WotaMenuPopup(
            onDismiss = onDismiss,
            title = clip.name,
            entries = listOf(
                // 收藏曾是菜单里唯一「点了没有可见反馈」的条目：菜单不关、setLike 成功也不出横幅，
                // 连点两次「收藏→取消收藏」净效果为零，观感就是「菜单项无响应」；若菜单开在批量
                // 收藏的重发时序窗里，快照还是旧的，两次全落成空写（2026-10-02 排查结论）。
                // 补 onDismiss 让第一次点击必有可见回应（菜单收起+卡片红心变化），语义对齐
                // compare/restore/trash 这组即时生效条目。**不**跟着关的另有两族且是有意的：
                // share 完留在原页等系统分享面板；tags/rename/purge 要先开二级弹窗——
                // 这里改由条件移除菜单 Popup（不卸载 CardMenu 状态）实现同样效果。
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_like),
                    icon = if (clip.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    accent = clip.liked
                ) { ops.setLike(clip, !clip.liked); onDismiss() },
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_compare),
                    icon = Icons.AutoMirrored.Outlined.CompareArrows
                ) { onDismiss(); onCompare() },
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_share),
                    icon = Icons.Outlined.Share
                ) { ops.share(targets) },
                if (clip.isTrashed) {
                    WotaMenuEntry(
                        label = stringResource(R.string.gallery_menu_restore),
                        icon = Icons.Outlined.Restore
                    ) { ops.restoreFromTrash(targets); onDismiss() }
                } else {
                    WotaMenuEntry(
                        label = stringResource(R.string.gallery_menu_trash),
                        icon = Icons.Outlined.DeleteOutline
                    ) { ops.moveToTrash(targets); onDismiss() }
                },
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_tags),
                    icon = Icons.Outlined.Tune
                ) { tagDialog = true },
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_rename),
                    icon = Icons.Outlined.Edit
                ) { renameDialog = true },
                WotaMenuEntry(
                    label = stringResource(R.string.gallery_menu_purge),
                    danger = true,
                    icon = Icons.Outlined.DeleteForever
                ) { purgeDialog = true }
            )
        )
    }

    if (tagDialog) {
        MediaTagDialog(clip = clip, ops = ops, onDismiss = { tagDialog = false; onDismiss() })
    }
    if (renameDialog) {
        RenameDialog(clip = clip, ops = ops, onDismiss = { renameDialog = false; onDismiss() })
    }
    if (purgeDialog) {
        // 整组删除时确认框必须报**条数**：沿用单片那句「彻底删除该视频？」会把 3 个文件
        // 的删除藏在一个片子的说法后面（复用多选条已有的 gallery_purge_title_many）
        PurgeDialog(
            title = if (targets.size > 1) stringResource(R.string.gallery_purge_title_many, targets.size)
            else stringResource(R.string.gallery_purge_title),
            fileName = if (targets.size == 1) clip.name else null,
            fileSize = if (targets.size == 1) formatSize(clip.sizeBytes) else null,
            onDismiss = { purgeDialog = false; onDismiss() },
            onConfirm = {
                purgeDialog = false
                onDismiss()
                ops.deleteForever(targets, pop = onDismiss, refresh = { repo.invalidate() })
            }
        )
    }
}

@Composable
private fun RenameDialog(clip: VideoClip, ops: MediaOps, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(clip.name.substringBeforeLast('.', clip.name)) }
    val submit = {
        ops.rename(clip, text)
        onDismiss()
    }
    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 248.dp, maxWidth = 296.dp) {
        GalleryDialogHeader(
            title = stringResource(R.string.gallery_rename_title),
            badge = null,
            onClose = onDismiss
        )
        Spacer(Modifier.height(10.dp))
        val inputShape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(38.dp)
                .clip(inputShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), inputShape)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, color = Color(0xFFF8FAFC)),
                singleLine = true,
                cursorBrush = SolidColor(Color(0xFF60A5FA)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
        }
        Spacer(Modifier.height(10.dp))
        GalleryDialogDivider()
        GalleryDialogActions(
            onCancel = onDismiss,
            onConfirm = submit
        )
    }
}

// region 相册弹窗壳与二级弹窗（统一液态玻璃小弹窗体系）

@Composable
internal fun GalleryGlassDialog(
    onDismiss: () -> Unit,
    minWidth: Dp = 240.dp,
    maxWidth: Dp = GalleryDialogWidth,
    content: @Composable ColumnScope.() -> Unit
) {
    WotaGlassDialog(
        onDismiss = onDismiss,
        minWidth = minWidth,
        maxWidth = maxWidth,
        content = content
    )
}

/** 弹窗标题行：13.5sp SemiBold 亮白 + 右侧冰蓝角标 + 小圆底矢量 × + 渐隐发丝分隔线 */
@Composable
internal fun GalleryDialogHeader(
    title: String,
    badge: String?,
    onClose: () -> Unit,
    badgeColor: Color = Color(0xFF93C5FD)
) {
    val closeDesc = stringResource(R.string.cancel)
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp
            ),
            color = Color(0xFFF8FAFC),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badge.isNullOrEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = badge,
                style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                color = badgeColor,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(onClick = onClose)
                .semantics { contentDescription = closeDesc },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
    GalleryDialogDivider()
}

@Composable
internal fun GalleryDialogDivider(alpha: Float = 0.26f) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(0.75.dp)
            .background(
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.12f to Color.White.copy(alpha = alpha),
                    0.88f to Color.White.copy(alpha = alpha),
                    1.0f to Color.Transparent
                )
            )
    )
}

/** 弹窗底部按钮行：次级光学玻璃「取消」+ 强调主钮「确定」（彻底删除支持警示红），接三档按压动效。 */
@Composable
internal fun GalleryDialogActions(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmColor: Color = Color(0xFF2563EB)
) {
    val motion = LocalMotion.current
    val cancelInteraction = remember { MutableInteractionSource() }
    val cancelPressed by cancelInteraction.collectIsPressedAsState()
    val cancelScale by animateFloatAsState(
        if (cancelPressed) motion.pressScale else 1f,
        motion.press,
        label = "dialogCancelPress"
    )
    val confirmInteraction = remember { MutableInteractionSource() }
    val confirmPressed by confirmInteraction.collectIsPressedAsState()
    val confirmScale by animateFloatAsState(
        if (confirmPressed && confirmEnabled) motion.pressScale else 1f,
        motion.press,
        label = "dialogConfirmPress"
    )
    val buttonShape = RoundedCornerShape(9.dp)
    val confirmEdge = if (confirmColor == Color(0xFFDC2626)) Color(0xFFF87171) else Color(0xFF60A5FA)
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        Box(
            Modifier
                .height(30.dp)
                .widthIn(min = 66.dp)
                .graphicsLayer {
                    scaleX = cancelScale
                    scaleY = cancelScale
                }
                .clip(buttonShape)
                .background(Color.White.copy(alpha = if (cancelPressed) 0.14f else 0.08f))
                .border(0.75.dp, Color.White.copy(alpha = 0.18f), buttonShape)
                .clickable(
                    interactionSource = cancelInteraction,
                    indication = null,
                    onClick = onCancel
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.cancel),
                style = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
                color = Color(0xFFE2E8F0)
            )
        }
        Box(
            Modifier
                .height(30.dp)
                .widthIn(min = 66.dp)
                .graphicsLayer {
                    scaleX = confirmScale
                    scaleY = confirmScale
                }
                .clip(buttonShape)
                .background(
                    if (confirmEnabled) confirmColor.copy(alpha = if (confirmPressed) 1f else 0.90f)
                    else confirmColor.copy(alpha = 0.35f)
                )
                .border(
                    0.75.dp,
                    if (confirmEnabled) confirmEdge else confirmEdge.copy(alpha = 0.30f),
                    buttonShape
                )
                .clickable(
                    enabled = confirmEnabled,
                    interactionSource = confirmInteraction,
                    indication = null,
                    onClick = onConfirm
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.ok),
                style = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = if (confirmEnabled) 1f else 0.55f)
            )
        }
    }
}

/** 彻底删除确认：不可逆高危动作默认采用警示红主按钮。 */
@Composable
internal fun PurgeDialog(
    title: String,
    fileName: String?,
    fileSize: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmColor: Color = Color(0xFFDC2626)
) {
    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 248.dp, maxWidth = 304.dp) {
        GalleryDialogHeader(
            title = title,
            badge = stringResource(R.string.gallery_purge_badge),
            onClose = onDismiss,
            badgeColor = Color(0xFFFCA5A5)
        )
        if (fileName != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = fileName,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFFF1F5F9),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (fileSize != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = fileSize,
                        style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                        color = Color(0xFF8B95A5),
                        maxLines = 1
                    )
                }
            }
            GalleryDialogDivider(alpha = 0.16f)
        }
        Text(
            text = stringResource(R.string.gallery_purge_body),
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = Color(0xFFCBD5E1),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
        GalleryDialogDivider()
        GalleryDialogActions(
            onCancel = onDismiss,
            onConfirm = onConfirm,
            confirmEnabled = confirmEnabled,
            confirmColor = confirmColor
        )
    }
}

// endregion

/** tag 增删（无数量限制 —— 需求 29 行） */
@Composable
fun MediaTagDialog(clip: VideoClip, ops: MediaOps, onDismiss: () -> Unit) {
    val repo = rememberMediaRepo()
    val pathKeys = remember(clip.uri, clip.dataPath, clip.isTrashed) { clip.tagPathKeys() }
    val tagRows by remember(repo, clip.id) { repo.db().tagDao().observeRowsOf(clip.id) }.collectState(null)
    val tags = tagRows?.let { tagsForRow(it, pathKeys) } ?: clip.tags
    var input by remember { mutableStateOf("") }
    val custom = tags.filter { TagSpace.isCustom(it) }
    val submit = {
        ops.addTag(clip, input)
        input = ""
    }
    val removeDesc = stringResource(R.string.gallery_tag_remove)
    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 256.dp, maxWidth = 312.dp) {
        GalleryDialogHeader(
            title = stringResource(R.string.gallery_tag_title),
            badge = stringResource(R.string.gallery_tag_count, custom.size),
            onClose = onDismiss
        )
        // 输入槽：暗玻璃输入框 + 添加矢量钮
        val inputShape = RoundedCornerShape(10.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .height(36.dp)
                .clip(inputShape)
                .background(Color.White.copy(alpha = 0.05f))
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), inputShape)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                            submit()
                            true
                        } else {
                            false
                        }
                    },
                textStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFFF8FAFC)),
                singleLine = true,
                cursorBrush = SolidColor(Color(0xFF60A5FA)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = stringResource(R.string.gallery_tag_input_hint),
                                style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = Color(0xFF64748B),
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                }
            )
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (input.isNotBlank()) Color(0xFF2563EB).copy(alpha = 0.30f)
                        else Color.White.copy(alpha = 0.06f)
                    )
                    .clickable(enabled = input.isNotBlank(), onClick = submit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (input.isNotBlank()) Color(0xFF93C5FD) else Color(0xFF64748B),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        // 标签列表
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = GalleryTagRowHeight * GALLERY_TAG_MAX_ROWS.toFloat())
                .verticalScroll(rememberScrollState())
        ) {
            if (custom.isEmpty()) {
                GalleryDialogDivider(alpha = 0.14f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(GalleryTagRowContentHeight)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = stringResource(R.string.gallery_tag_none),
                        style = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp),
                        color = Color(0xFF64748B),
                        maxLines = 1
                    )
                }
            } else {
                custom.forEach { tag ->
                    GalleryDialogDivider(alpha = 0.14f)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(GalleryTagRowContentHeight)
                            .padding(start = 14.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tag,
                            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                            color = Color(0xFFF1F5F9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable { ops.removeTag(clip, tag) }
                                .semantics { contentDescription = removeDesc },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.gallery_tag_hint),
            style = TextStyle(fontSize = 9.5.sp, lineHeight = 13.sp),
            color = Color(0xFF8B95A5),
            modifier = Modifier.padding(horizontal = Popups.paper.padding)
        )
        Spacer(Modifier.height(12.dp))
        GalleryDialogDivider(alpha = 0.10f)
        GalleryDialogActions(
            onCancel = onDismiss,
            onConfirm = onDismiss
        )
    }
}

// endregion

// region 全屏滑动

/**
 * 全屏滑动浏览（ViewPager2 形态）。
 * 离屏页也会 compose：自动播放必须比对 pagerState.currentPage 与自身 index，离屏只出缩略图、不绑播放器。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullscreenBrowse(
    clips: List<VideoClip>,
    refreshing: Boolean,
    access: MediaAccessState?,
    listFailure: MediaListFailure?,
    loaded: Boolean,
    onOpen: (VideoClip) -> Unit,
    onCompare: (VideoClip) -> Unit,
    ops: MediaOps
) {
    val emptyState = galleryEmptyState(clips.isEmpty(), refreshing, access, listFailure, loaded)
    if (emptyState != GalleryEmptyState.LIST) {
        EmptySlot(emptyState, R.string.gallery_empty)
        return
    }
    val engine = rememberPlayerEngine()
    // foundation 1.5.4：pageCount 只能由 PagerState 提供（HorizontalPager 的 pageCount 形参已升级为 error）
    val pagerState = rememberPagerState(pageCount = { clips.size })
    val page = pagerState.currentPage
    val playing by engine.isPlaying.collectState(false)
    val pos by engine.positionMs.collectState(0L)
    val dur by engine.durationMs.collectState(0L)

    // B08：键必须是**当前片的 URI**，不是整个 clips 列表。收藏/标签/删除都会 invalidate，
    // 以 clips 为键会在同一条片重发列表时重新 attach + softPause(false)——用户刚暂停的视频
    // 被重新拉起，进度回到 0。只有换页（当前 URI 变化）才该换源。
    val currentUri = clips.getOrNull(page)?.uri
    LaunchedEffect(currentUri) {
        val clip = clips.getOrNull(page) ?: return@LaunchedEffect
        engine.attach(clip.uri)
        engine.softPause(false)
    }
    DisposableEffect(Unit) { onDispose { engine.releasePlayer() } }

    // 页签滑动（可被手势连续打断的场景，2026-10-30 液态改版）：液态档把 Pager 的**吸附**规格
    // 换成工程内的弹簧语言（response/damping 口径，见 ui/anim/Motion.kt 的 LiquidSpring）——
    // 松手后从当前运动状态带着速度落位，形状由阻尼决定；其余档保持 PagerDefaults.defaultSnap
    // （速度驱动的既定手感，本改版不碰）。注意 PagerDefaults.flingBehavior 是 @Composable，
    // 只能在组合期直调；low/highVelocityAnimationSpec 是 decay 族，参数类型不收弹簧，保持默认。
    val motion = LocalMotion.current
    val pagerFling = if (motion.mode == MotionMode.LIQUID) {
        PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = motion.float
        )
    } else {
        PagerDefaults.flingBehavior(state = pagerState)
    }

    HorizontalPager(
        state = pagerState,
        flingBehavior = pagerFling,
        // Pager 的页键也必须是真实行 URI（Y27）：默认的 index 键在列表顺序变化时会错位，
        // 而跨卷同号的两条行若按 id 做键会重复（重复键直接崩）。
        key = { index -> clips.getOrNull(index)?.let { rowKeyOf(it) } ?: index },
        modifier = Modifier.fillMaxSize()
    ) { index ->
        val clip = clips.getOrNull(index) ?: return@HorizontalPager
        val isCurrent = page == index
        Box(
            Modifier
                .fillMaxSize()
                .background(WotaBg)
        ) {
            if (isCurrent) {
                WotaPlayerSurface(engine = engine, modifier = Modifier.fillMaxSize())
            } else {
                VideoThumbnail(clip.uri, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            if (isCurrent) {
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { engine.softPause(playing) }) {
                        Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.player_play_pause))
                    }
                    Text("${formatDuration(pos)} / ${formatDuration(dur)}", style = MonoStyle, color = WotaText)
                    Spacer(Modifier.width(6.dp))
                    // 收藏红心（2026-10-30 用户需求）：换用 Bencho "Like" 的红心动画
                    // （绽放环 + 七对彩点 + 红心弹出；**不含数字滚动**——本工程没有计数）。
                    // 标签跟着状态走：原来恒报「已收藏」，未收藏的成片读屏也说成已收藏
                    LikeHeart(
                        liked = clip.liked,
                        onToggle = { ops.setLike(clip, it) },
                        contentDescription = stringResource(
                            if (clip.liked) R.string.gallery_desc_liked else R.string.gallery_desc_unliked
                        )
                    )
                    IconButton(onClick = { ops.share(listOf(clip)) }) { Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.gallery_menu_share)) }
                    IconButton(onClick = { ops.moveToTrash(listOf(clip)) }) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.gallery_menu_trash)) }
                    if (clip.isTrashed) {
                        IconButton(onClick = { ops.restoreFromTrash(listOf(clip)) }) {
                            Icon(Icons.Outlined.Restore, contentDescription = stringResource(R.string.gallery_menu_restore))
                        }
                    }
                    IconButton(onClick = { onCompare(clip) }) { Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = stringResource(R.string.gallery_menu_compare)) }
                    IconButton(onClick = { onOpen(clip) }) { Icon(Icons.Outlined.Fullscreen, contentDescription = stringResource(R.string.gallery_open_player)) }
                }
            }
        }
    }
}

// endregion

// region 选择器（对比页右视频）

/**
 * 视频选择器：内置媒体库 / 手机相册两个 tab，网格缩略图，点选回 [VideoClip]。
 */
@Composable
fun ClipPickerDialog(title: String, onPick: (VideoClip) -> Unit, onDismiss: () -> Unit) {
    val repo = rememberMediaRepo()
    var scope by remember { mutableStateOf(MediaScope.WotaLibrary) }
    val wotaLabel = stringResource(R.string.gallery_scope_wota)
    val albumLabel = stringResource(R.string.gallery_scope_album)
    val tabLabels = listOf(wotaLabel, albumLabel)
    var tabIndex by remember { mutableIntStateOf(0) }
    val clips by repo.clips(scope, ClipFilter.All).collectState(emptyList())
    val gridState = rememberLazyGridState()
    val scrolling by remember { derivedStateOf { gridState.isScrollInProgress } }
    LaunchedEffect(scrolling) { ThumbLoader.paused = scrolling }
    DisposableEffect(Unit) { onDispose { ThumbLoader.paused = false } }

    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 300.dp, maxWidth = 380.dp) {
        GalleryDialogHeader(title = title, badge = "${clips.size}", onClose = onDismiss)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val groupShape = RoundedCornerShape(10.dp)
            Row(
                Modifier
                    .height(32.dp)
                    .clip(groupShape)
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.10f), groupShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                tabLabels.forEachIndexed { i, label ->
                    GallerySegmentItem(
                        label = label,
                        selected = i == tabIndex,
                        accentSelected = true,
                        compact = false,
                        onClick = {
                            tabIndex = i
                            scope = if (i == 0) MediaScope.WotaLibrary else MediaScope.AllVideos
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (clips.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.gallery_empty),
                        style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = Color(0xFF8B95A5)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(clips, key = { rowKeyOf(it) }) { clip ->
                        val thumbShape = RoundedCornerShape(8.dp)
                        Box(
                            Modifier
                                .clip(thumbShape)
                                .border(0.75.dp, Color.White.copy(alpha = 0.12f), thumbShape)
                                .clickable { onPick(clip) }
                        ) {
                            VideoThumbnail(clip.uri, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.70f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = formatDuration(clip.durationMs),
                                    style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 11.sp),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// endregion

// region 通用组件

/** tag 药丸：最多显示 max 个 + 计数（自定义 tag 本身无数量上限）。画布换肤：glassThin 胶囊 + 9sp textMid。 */
@Composable
fun TagPills(tags: Set<String>, max: Int = 2) {
    val custom = tags.filter { TagSpace.isCustom(it) }
    if (custom.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        custom.take(max).forEach { tag ->
            Box(
                Modifier
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = WotaShape.pill,
                        tint = WotaColor.surface,
                        borderAlpha = 0.12f,
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = tag,
                    style = TextStyle(fontSize = 9.sp, lineHeight = 12.sp),
                    color = WotaColor.textMid,
                    maxLines = 1
                )
            }
        }
        if (custom.size > max) {
            Text(
                text = "+${custom.size - max}",
                style = TextStyle(fontSize = 9.sp, lineHeight = 12.sp),
                color = WotaColor.textMid
            )
        }
    }
}

/**
 * 缩略图：ContentResolver.loadThumbnail 优先，失败回退 MediaMetadataRetriever（见 [ThumbLoader]）。
 * 并发限 2；列表滑动中暂停新请求。
 */
@Composable
fun VideoThumbnail(
    uri: Uri,
    modifier: Modifier = Modifier,
    px: Int = 512,
    contentScale: ContentScale = ContentScale.Crop
) {
    val app = LocalContext.current.applicationContext
    // 代数进组合键（Y26）：撤权后 ThumbLoader.invalidateAll 推进代数，屏内记忆的旧 Bitmap
    // 跟着换代重取——只清 LruCache 的话这里仍会显示已不可读的缩略图。
    val gen by ThumbLoader.generation.collectState(0)
    var bitmap by remember(uri, px, gen) { mutableStateOf(ThumbLoader.peek(uri, px)) }
    LaunchedEffect(uri, px, gen) {
        if (bitmap == null) bitmap = ThumbLoader.load(app, uri, px)
    }
    Box(modifier.background(WotaSurfaceAlt), contentAlignment = Alignment.Center) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(Modifier.size(18.dp), color = WotaAccent, strokeWidth = 2.dp)
        }
    }
}

/**
 * 内容区「空」那一刻的形态（**纯函数**，JVM 单测直接驱动，也是运行时的唯一判据）。
 *
 * 2026-10-02 真机观察项：播放器「彻底删除」的收尾是「关闸 → 清缓存 → 出栈 → 开闸 → 重查」，
 * 那 1.1s 里 [MediaRepo.listRefreshing] 为 true、列表**故意**不下发。返回的媒体库是一次新组合，
 * `collectAsState(emptyList())` 只有空列表可显示 ⇒ 照旧显示"这里还没有视频"就是让用户以为
 * 自己十三条视频没了（刺眼且误导）。闸门一开真实快照自然替换，所以那一刻的真相是"刷新中"。
 *
 * 2026-11-19（Y26）再拆四态：查询失败（[MediaListFailure]）、未授权/部分授权（[MediaAccessState]）、
 * 首查未回（[MediaRepo.listLoaded] == false）不再与"真空库"同形。优先级刻意写成：
 * 列表非空 → 刷新中 → 权限失败 → 未授权 → 查询失败 → 加载中 → 部分授权 → 真空。
 *
 * 边界：**列表不为空时一切空态标记都不参与**（返回 [GalleryEmptyState.LIST]）：闸门期内
 * `collectAsState` 保留的是**上一份**列表（媒体库内批量删除就是这一形态），不能被判成
 * "刷新中"而清空内容；权限横幅（[MediaAccessBanner]）在列表非空时另行说明受限。
 */
internal enum class GalleryEmptyState { LIST, LOADING, REFRESHING, EMPTY, LIMITED, PERMISSION, FAILURE }

internal fun galleryEmptyState(
    clipsEmpty: Boolean,
    listRefreshing: Boolean,
    access: MediaAccessState? = null,
    listFailure: MediaListFailure? = null,
    loaded: Boolean = true
): GalleryEmptyState = when {
    // 列表非空时一切状态标记都不参与（闸门期内保留的是上一份列表，不能判成刷新中而清空）
    !clipsEmpty -> GalleryEmptyState.LIST
    // 闸门押后与首查未回都是「等一下」，但一个来自删除编排、一个来自冷启
    listRefreshing -> GalleryEmptyState.REFRESHING
    // 查询失败要压过「授权正常」的猜测：SecurityException 已经是最直接的现场
    listFailure == MediaListFailure.PERMISSION -> GalleryEmptyState.PERMISSION
    access == MediaAccessState.NONE -> GalleryEmptyState.PERMISSION
    listFailure == MediaListFailure.QUERY -> GalleryEmptyState.FAILURE
    !loaded -> GalleryEmptyState.LOADING
    access == MediaAccessState.PARTIAL_READ -> GalleryEmptyState.LIMITED
    else -> GalleryEmptyState.EMPTY
}

/**
 * 空槽位：三个列表形态（时间线 / 网格 / 全屏滑动）共用的唯一出口（画布 17 四态）。
 * "闸门期不显示『这里还没有视频』"这条只在**这一处**成立，改漏一个形态不会静默分叉。
 * 守卫要求本节体内保留三个 `gallery_media_*` 文案引用，且 LOADING 不得落到旧 `EmptyHint`。
 */
@Composable
private fun EmptySlot(state: GalleryEmptyState, emptyTextRes: Int) {
    val repo = rememberMediaRepo()
    when (state) {
        GalleryEmptyState.LOADING -> RefreshHint()
        GalleryEmptyState.REFRESHING -> RefreshHint()
        GalleryEmptyState.EMPTY -> GalleryStatusMessage(
            icon = if (emptyTextRes == R.string.gallery_trash_empty) Icons.Outlined.DeleteOutline else Icons.Outlined.VideoLibrary,
            ringColor = Color.White.copy(alpha = 0.16f),
            glyphColor = Color(0xFF94A3B8),
            message = stringResource(emptyTextRes),
            subtitle = stringResource(
                if (emptyTextRes == R.string.gallery_trash_empty) R.string.gallery_trash_empty_sub
                else R.string.gallery_empty_sub
            )
        )
        GalleryEmptyState.LIMITED -> Box(
            Modifier
                .fillMaxSize()
                .padding(top = 24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            GalleryAccessBanner(text = stringResource(R.string.gallery_media_access_limited))
        }
        GalleryEmptyState.PERMISSION -> Box(
            Modifier
                .fillMaxSize()
                .padding(top = 24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            GalleryAccessBanner(text = stringResource(R.string.gallery_media_permission))
        }
        GalleryEmptyState.FAILURE -> GalleryStatusMessage(
            icon = Icons.Outlined.ErrorOutline,
            ringColor = WotaColor.warning.copy(alpha = 0.45f),
            glyphColor = WotaColor.warning,
            message = stringResource(R.string.gallery_media_query_failed),
            subtitle = null,
            onRetry = { repo.invalidate() }
        )
        GalleryEmptyState.LIST -> Unit
    }
}

@Composable
private fun GalleryStatusMessage(
    icon: ImageVector,
    ringColor: Color,
    glyphColor: Color,
    message: String,
    subtitle: String?,
    onRetry: (() -> Unit)? = null
) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, ringColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glyphColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = message,
                style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                color = Color(0xFFF1F5F9),
                textAlign = TextAlign.Center
            )
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = 10.sp, lineHeight = 14.sp),
                    color = Color(0xFF8B95A5),
                    textAlign = TextAlign.Center
                )
            }
            if (onRetry != null) {
                Spacer(Modifier.height(12.dp))
                val btnShape = RoundedCornerShape(9.dp)
                Box(
                    Modifier
                        .height(34.dp)
                        .widthIn(min = 84.dp)
                        .clip(btnShape)
                        .background(WotaColor.warning.copy(alpha = 0.22f))
                        .border(0.75.dp, WotaColor.warning.copy(alpha = 0.70f), btnShape)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFF8FAFC)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaAccessBanner(state: MediaAccessState) {
    val text = stringResource(
        if (state == MediaAccessState.NONE) R.string.gallery_media_permission
        else R.string.gallery_media_access_limited
    )
    GalleryAccessBanner(text = text, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

/** 权限受限横幅：光学黑玻璃琥珀光边条 + 右侧嵌入式次级按钮「去系统设置」。 */
@Composable
private fun GalleryAccessBanner(text: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .heightIn(min = 44.dp)
            .wotaGlass(
                tier = WotaGlass.regular,
                shape = RoundedCornerShape(12.dp),
                tint = Color(0xFF141822),
                borderColor = WotaColor.alert,
                borderAlpha = 0.45f,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).background(WotaColor.alert, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = TextStyle(fontSize = 10.5.sp, lineHeight = 15.sp),
            color = Color(0xFFE2E8F0),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        val btnShape = RoundedCornerShape(8.dp)
        Box(
            Modifier
                .clip(btnShape)
                .background(WotaColor.alert.copy(alpha = 0.18f))
                .border(0.75.dp, WotaColor.alert.copy(alpha = 0.65f), btnShape)
                .clickable { context.openAppSettings() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.gallery_banner_settings),
                style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFFFDE68A),
                maxLines = 1
            )
        }
    }
}

/**
 * 「刷新中」提示：一只转圈，**不写字**（画布 01 未另画，保留既有语义：转圈 = 等一下）。
 */
@Composable
private fun RefreshHint() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = WotaColor.brand, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
    }
}

/** Flow → State（屏内少写一遍初值类型） */
@Composable
private fun <T> Flow<T>.collectState(initial: T) = collectAsState(initial)

// endregion
