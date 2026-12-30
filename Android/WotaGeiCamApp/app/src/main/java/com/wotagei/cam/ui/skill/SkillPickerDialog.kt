package com.wotagei.cam.ui.skill

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.wotagei.cam.R
import com.wotagei.cam.skill.SelectedSkillRef
import com.wotagei.cam.skill.SkillRepository
import com.wotagei.cam.skill.SkillSource
import com.wotagei.cam.skill.SkillStoreState
import com.wotagei.cam.skill.WikiCategoryFetcher
import com.wotagei.cam.skill.WikiFetchOutcome
import com.wotagei.cam.skill.WikiSkillEntry
import com.wotagei.cam.skill.WikiSkillNameParser
import com.wotagei.cam.ui.anim.rememberWiggleDegrees
import com.wotagei.cam.ui.design.WotaGlassDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private enum class SkillPickerPage { WIKI, MY, SELECTED }

private val AccentBlue = Color(0xFF2563EB)
private val AccentBlueLight = Color(0xFF60A5FA)
private val DangerRed = Color(0xFFDC2626)
private val DangerText = Color(0xFFFCA5A5)
private val PrimaryText = Color(0xFFF8FAFC)
private val SecondaryText = Color(0xFFCBD5E1)
private val MutedText = Color(0xFF94A3B8)

/**
 * 「选择技」液态玻璃小弹窗：
 * - 顶行模糊搜索 + 关闭；主标签 Wiki / 我的 / 已选(N)；每视图动态工具栏；
 * - Wiki 拉取必须二次确认，遇人机验证才按需弹系统原生 WebView（不预加载、不常驻、不绕过）；
 * - Wiki 列表长按卡片内联弹出「存到我的 / 重命名」；重命名同步到已选且后续拉取保留；
 * - 我的列表可创建/多选删除/多选态轻微抖动并支持拖拽排序；
 * - 各「已选」视图保留全局 1-based 序号，支持长按进入多选、拖动重排与确认移除；
 * - 底部实时预览录制文件名前缀。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SkillPickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repo = remember(context) { SkillRepository.get(context) }
    val state by repo.state.collectAsState()
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val dialogHeight = (config.screenHeightDp * 0.84f).coerceIn(205f, 365f).dp

    var page by remember { mutableStateOf(SkillPickerPage.WIKI) }
    var query by remember { mutableStateOf("") }
    var wikiShowSelected by remember { mutableStateOf(false) }
    var myShowSelected by remember { mutableStateOf(false) }
    var multiMode by remember { mutableStateOf(false) }
    var multiChecked by remember { mutableStateOf(setOf<SelectedSkillRef>()) }
    var expandedWikiRaw by remember { mutableStateOf<String?>(null) }

    var fetchConfirmOpen by remember { mutableStateOf(false) }
    var fetching by remember { mutableStateOf(false) }
    var verifyWebUrl by remember { mutableStateOf<String?>(null) }
    var noticeText by remember { mutableStateOf<String?>(null) }
    var createDialogOpen by remember { mutableStateOf(false) }
    var renameWikiTarget by remember { mutableStateOf<WikiSkillEntry?>(null) }
    var deleteMyIds by remember { mutableStateOf<Set<String>?>(null) }
    var deleteSelectedRefs by remember { mutableStateOf<List<SelectedSkillRef>?>(null) }

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }

    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 4.dp.toPx() } }
    val fallbackRowPx = remember(density) { with(density) { 40.dp.toPx() } }
    val dragThresholdPx = remember(density) { with(density) { 8.dp.toPx() } }

    fun clearMulti() {
        multiMode = false
        multiChecked = emptySet()
        expandedWikiRaw = null
        draggingKey = null
        dragOffsetY = 0f
    }

    fun resetDrag() {
        draggingKey = null
        dragOffsetY = 0f
    }

    fun switchPage(target: SkillPickerPage) {
        if (target == page && multiMode) {
            clearMulti()
            return
        }
        page = target
        if (target == SkillPickerPage.WIKI) wikiShowSelected = false
        if (target == SkillPickerPage.MY) myShowSelected = false
        query = ""
        noticeText = null
        clearMulti()
    }

    fun launchFetch() {
        if (fetching) return
        fetchConfirmOpen = false
        fetching = true
        noticeText = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { WikiCategoryFetcher.fetchAll() }
            fetching = false
            when (outcome) {
                is WikiFetchOutcome.Success -> {
                    repo.mergeFetchedWikiTitles(outcome.rawTitles)
                    noticeText = if (outcome.rawTitles.isEmpty()) {
                        context.getString(R.string.skill_picker_fetch_empty)
                    } else {
                        context.getString(R.string.skill_picker_fetch_ok_fmt, outcome.rawTitles.size)
                    }
                }
                is WikiFetchOutcome.NeedsBrowserVerify -> {
                    verifyWebUrl = outcome.pageUrl
                }
                is WikiFetchOutcome.Failed -> {
                    noticeText = context.getString(R.string.skill_picker_fetch_failed_fmt, outcome.message)
                }
            }
        }
    }

    LaunchedEffect(noticeText) {
        if (noticeText != null) {
            delay(3200)
            noticeText = null
        }
    }

    // ---- 列表数据准备 ----
    val wikiFiltered: List<WikiSkillEntry> = remember(state, query) {
        SkillRepository.filterWiki(state, query)
    }
    val wikiAllRefs: List<SelectedSkillRef> = remember(state.wikiEntries) {
        state.wikiEntries.map { SelectedSkillRef(SkillSource.WIKI, it.rawTitle) }
    }
    val wikiSelectedRefs: List<SelectedSkillRef> = remember(state.selectedRefs, state.wikiEntries, query) {
        state.selectedRefs.filter { it.source == SkillSource.WIKI }.filter { ref ->
            val entry = state.wikiEntries.firstOrNull { it.rawTitle == ref.key }
            if (entry == null) false else WikiSkillNameParser.matchesSkillQuery(query, entry.displayName, entry.rawTitle)
        }
    }
    val myFiltered = remember(state, query) {
        SkillRepository.filterMy(state, query)
    }
    val myAllRefs: List<SelectedSkillRef> = remember(state.myEntries) {
        state.myEntries.map { SelectedSkillRef(SkillSource.MY, it.id) }
    }
    val mySelectedRefs: List<SelectedSkillRef> = remember(state.selectedRefs, state.myEntries, query) {
        state.selectedRefs.filter { it.source == SkillSource.MY }.filter { ref ->
            val entry = state.myEntries.firstOrNull { it.id == ref.key }
            if (entry == null) false else WikiSkillNameParser.matchesSkillQuery(query, entry.name)
        }
    }
    val rootSelectedRefs: List<SelectedSkillRef> = remember(state.selectedRefs, state.wikiEntries, state.myEntries, query) {
        state.selectedRefs.filter { ref ->
            val name = repo.resolveDisplayName(state, ref) ?: return@filter false
            val raw = if (ref.source == SkillSource.WIKI) ref.key else null
            WikiSkillNameParser.matchesSkillQuery(query, name, raw)
        }
    }
    val globalIdx: Map<SelectedSkillRef, Int> = remember(state.selectedRefs) {
        repo.globalIndices(state)
    }

    val selectedCount = state.selectedRefs.size
    val showRootDeleteBtn = page == SkillPickerPage.SELECTED && multiMode

    WotaGlassDialog(
        onDismiss = onDismiss,
        minWidth = 340.dp,
        maxWidth = 500.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(dialogHeight)
        ) {
            // 顶行：搜索框 + 清除 + 关闭
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(start = 10.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val searchShape = RoundedCornerShape(9.dp)
                Row(
                    Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(searchShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), searchShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(14.dp)
                    )
                    Box(
                        Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.skill_picker_search_hint),
                                style = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp),
                                color = MutedText.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it; expandedWikiRaw = null },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, color = PrimaryText),
                            cursorBrush = SolidColor(AccentBlueLight)
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.skill_picker_desc_clear),
                                tint = SecondaryText,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(13.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.skill_picker_desc_close),
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // 第二行：主标签切换 + 当前视图动态工具栏
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showRootDeleteBtn) {
                    val checkedInRoot = multiChecked.filter { it in state.selectedRefs }
                    SkillActionButton(
                        label = stringResource(R.string.skill_picker_btn_delete),
                        enabled = checkedInRoot.isNotEmpty(),
                        accent = false,
                        danger = true,
                        onClick = { deleteSelectedRefs = checkedInRoot }
                    )
                } else {
                    SkillTabButton(
                        label = stringResource(R.string.skill_picker_tab_wiki),
                        active = page == SkillPickerPage.WIKI,
                        onClick = { switchPage(SkillPickerPage.WIKI) }
                    )
                }
                SkillTabButton(
                    label = stringResource(R.string.skill_picker_tab_my),
                    active = page == SkillPickerPage.MY,
                    onClick = { switchPage(SkillPickerPage.MY) }
                )
                SkillTabButton(
                    label = stringResource(R.string.skill_picker_tab_selected_fmt, selectedCount),
                    active = page == SkillPickerPage.SELECTED,
                    onClick = { switchPage(SkillPickerPage.SELECTED) }
                )
                Spacer(Modifier.weight(1f))

                when {
                    page == SkillPickerPage.WIKI && !wikiShowSelected -> {
                        if (multiMode) {
                            val checkedWiki = multiChecked.filter { it.source == SkillSource.WIKI && it in wikiAllRefs }
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_save_to_my),
                                enabled = checkedWiki.isNotEmpty(),
                                accent = true,
                                danger = false,
                                onClick = {
                                    val rawTitles = checkedWiki.map { it.key }
                                    val added = repo.saveWikiToMy(rawTitles)
                                    noticeText = if (added > 0) {
                                        context.getString(R.string.skill_picker_saved_to_my_fmt, added)
                                    } else {
                                        context.getString(R.string.skill_picker_already_in_my)
                                    }
                                    clearMulti()
                                }
                            )
                        } else {
                            SkillActionButton(
                                label = stringResource(
                                    if (fetching) R.string.skill_picker_btn_fetching else R.string.skill_picker_btn_fetch
                                ),
                                enabled = !fetching,
                                accent = true,
                                danger = false,
                                onClick = { fetchConfirmOpen = true }
                            )
                        }
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_multi),
                            enabled = wikiFiltered.isNotEmpty(),
                            accent = multiMode,
                            danger = false,
                            onClick = {
                                multiMode = !multiMode
                                multiChecked = emptySet()
                                expandedWikiRaw = null
                            }
                        )
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_selected_page),
                            enabled = true,
                            accent = false,
                            danger = false,
                            onClick = {
                                wikiShowSelected = true
                                query = ""
                                clearMulti()
                            }
                        )
                    }

                    page == SkillPickerPage.WIKI && wikiShowSelected -> {
                        if (multiMode) {
                            val checked = multiChecked.filter { it.source == SkillSource.WIKI && it in state.selectedRefs }
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_delete),
                                enabled = checked.isNotEmpty(),
                                accent = false,
                                danger = true,
                                onClick = { deleteSelectedRefs = checked }
                            )
                        } else {
                            SkillActionButton(
                                label = stringResource(
                                    if (fetching) R.string.skill_picker_btn_fetching else R.string.skill_picker_btn_fetch
                                ),
                                enabled = !fetching,
                                accent = false,
                                danger = false,
                                onClick = { fetchConfirmOpen = true }
                            )
                        }
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_multi),
                            enabled = wikiSelectedRefs.isNotEmpty(),
                            accent = multiMode,
                            danger = false,
                            onClick = {
                                multiMode = !multiMode
                                multiChecked = emptySet()
                            }
                        )
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_selected_page),
                            enabled = true,
                            accent = true,
                            danger = false,
                            onClick = {
                                if (multiMode) {
                                    clearMulti()
                                } else {
                                    wikiShowSelected = false
                                    query = ""
                                    clearMulti()
                                }
                            }
                        )
                    }

                    page == SkillPickerPage.MY && !myShowSelected -> {
                        if (multiMode) {
                            val checkedMy = multiChecked
                                .filter { it.source == SkillSource.MY && it in myAllRefs }
                                .map { it.key }
                                .toSet()
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_delete),
                                enabled = checkedMy.isNotEmpty(),
                                accent = false,
                                danger = true,
                                onClick = { deleteMyIds = checkedMy }
                            )
                        } else {
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_create),
                                enabled = true,
                                accent = true,
                                danger = false,
                                onClick = { createDialogOpen = true }
                            )
                        }
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_multi),
                            enabled = myFiltered.isNotEmpty(),
                            accent = multiMode,
                            danger = false,
                            onClick = {
                                multiMode = !multiMode
                                multiChecked = emptySet()
                            }
                        )
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_selected_page),
                            enabled = true,
                            accent = false,
                            danger = false,
                            onClick = {
                                myShowSelected = true
                                query = ""
                                clearMulti()
                            }
                        )
                    }

                    page == SkillPickerPage.MY && myShowSelected -> {
                        if (multiMode) {
                            val checked = multiChecked.filter { it.source == SkillSource.MY && it in state.selectedRefs }
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_delete),
                                enabled = checked.isNotEmpty(),
                                accent = false,
                                danger = true,
                                onClick = { deleteSelectedRefs = checked }
                            )
                        } else {
                            SkillActionButton(
                                label = stringResource(R.string.skill_picker_btn_create),
                                enabled = true,
                                accent = true,
                                danger = false,
                                onClick = { createDialogOpen = true }
                            )
                        }
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_multi),
                            enabled = mySelectedRefs.isNotEmpty(),
                            accent = multiMode,
                            danger = false,
                            onClick = {
                                multiMode = !multiMode
                                multiChecked = emptySet()
                            }
                        )
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_selected_page),
                            enabled = true,
                            accent = true,
                            danger = false,
                            onClick = {
                                if (multiMode) {
                                    clearMulti()
                                } else {
                                    myShowSelected = false
                                    query = ""
                                    clearMulti()
                                }
                            }
                        )
                    }

                    else -> {
                        // 根「已选」：多选态主按钮 Wiki 已变成删除；右侧提供多选/退出多选
                        SkillActionButton(
                            label = stringResource(R.string.skill_picker_btn_multi),
                            enabled = rootSelectedRefs.isNotEmpty() || multiMode,
                            accent = multiMode,
                            danger = false,
                            onClick = {
                                multiMode = !multiMode
                                multiChecked = emptySet()
                            }
                        )
                    }
                }
            }

            // 列表主区域
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                when {
                    page == SkillPickerPage.WIKI && !wikiShowSelected -> {
                        WikiListTemplate(
                            state = state,
                            filtered = wikiFiltered,
                            query = query,
                            multiMode = multiMode,
                            multiChecked = multiChecked,
                            expandedWikiRaw = expandedWikiRaw,
                            globalIdx = globalIdx,
                            onToggleCheck = { ref -> multiChecked = multiChecked.toggle(ref) },
                            onToggleSelect = { ref -> expandedWikiRaw = null; repo.toggleSelect(ref) },
                            onToggleExpand = { raw -> expandedWikiRaw = if (expandedWikiRaw == raw) null else raw },
                            onSaveToMy = { entry ->
                                expandedWikiRaw = null
                                val added = repo.saveWikiToMy(listOf(entry.rawTitle))
                                noticeText = if (added > 0) {
                                    context.getString(R.string.skill_picker_saved_to_my_fmt, added)
                                } else {
                                    context.getString(R.string.skill_picker_already_in_my)
                                }
                            },
                            onRename = { entry ->
                                expandedWikiRaw = null
                                renameWikiTarget = entry
                            }
                        )
                    }

                    page == SkillPickerPage.WIKI && wikiShowSelected -> {
                        val items = wikiSelectedRefs
                        val keys = remember(items) { items.map { "wsel_${it.source.name}_${it.key}" } }
                        if (items.isEmpty()) {
                            EmptyHint(
                                text = stringResource(
                                    if (query.isNotBlank()) R.string.skill_picker_empty_selected_query
                                    else R.string.skill_picker_empty_source_selected,
                                    query
                                )
                            )
                        } else {
                            SkillReorderList(
                                items = items,
                                keys = keys,
                                canReorder = true,
                                multiMode = multiMode,
                                draggingKey = draggingKey,
                                dragOffsetY = dragOffsetY,
                                rowHeights = rowHeights,
                                onDragStart = { k -> draggingKey = k; dragOffsetY = 0f },
                                onDrag = { dy -> dragOffsetY += dy },
                                onDragCancel = { resetDrag() },
                                onDragEnd = {
                                    commitReorderIfNeeded(
                                        keys = keys,
                                        draggingKey = draggingKey,
                                        dragOffsetY = dragOffsetY,
                                        rowHeights = rowHeights,
                                        fallbackPx = fallbackRowPx,
                                        spacingPx = spacingPx,
                                        thresholdPx = dragThresholdPx
                                    ) { oldKeys, newKeys ->
                                        val before = oldKeys.mapNotNull { k ->
                                            state.selectedRefs.firstOrNull { "wsel_${it.source.name}_${it.key}" == k }
                                        }
                                        val after = newKeys.mapNotNull { k ->
                                            state.selectedRefs.firstOrNull { "wsel_${it.source.name}_${it.key}" == k }
                                        }
                                        val allWikiSel = state.selectedRefs.filter { it.source == SkillSource.WIKI }
                                        val merged = mergeFilteredReorder(allWikiSel, before, after)
                                        repo.reorderSourceSelected(SkillSource.WIKI, merged)
                                    }
                                    resetDrag()
                                }
                            ) { _, ref, dragMod, handleMod, isDragging ->
                                val name = repo.resolveDisplayName(state, ref).orEmpty()
                                val idx = globalIdx[ref] ?: 0
                                val checked = multiMode && ref in multiChecked
                                SkillRowCard(
                                    modifier = dragMod,
                                    isDragging = isDragging,
                                    highlighted = multiMode && checked,
                                    longClickEnabled = !multiMode,
                                    onClick = {
                                        if (multiMode) multiChecked = multiChecked.toggle(ref)
                                    },
                                    onLongClick = {
                                        if (!multiMode) {
                                            clearMulti()
                                            multiMode = true
                                            multiChecked = setOf(ref)
                                        }
                                    }
                                ) {
                                    if (multiMode) {
                                        SkillCheckBox(checked = checked)
                                        Spacer(Modifier.width(4.dp))
                                        SkillIndexBadge(index = idx, selected = true)
                                    } else {
                                        SkillIndexBadge(index = idx, selected = true)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = name,
                                        style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                        color = PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SourceChip(
                                        label = stringResource(R.string.skill_picker_source_wiki),
                                        color = AccentBlueLight
                                    )
                                    if (multiMode) {
                                        Spacer(Modifier.width(4.dp))
                                        DragHandleBox(handleMod, isDragging)
                                    }
                                }
                            }
                        }
                    }

                    page == SkillPickerPage.MY && !myShowSelected -> {
                        val items = myFiltered
                        val keys = remember(items) { items.map { "my_${it.id}" } }
                        if (items.isEmpty()) {
                            EmptyHint(
                                text = if (query.isNotBlank()) {
                                    stringResource(R.string.skill_picker_empty_my_query, query)
                                } else {
                                    stringResource(R.string.skill_picker_empty_my)
                                }
                            )
                        } else {
                            SkillReorderList(
                                items = items,
                                keys = keys,
                                canReorder = true,
                                multiMode = multiMode,
                                draggingKey = draggingKey,
                                dragOffsetY = dragOffsetY,
                                rowHeights = rowHeights,
                                onDragStart = { k -> draggingKey = k; dragOffsetY = 0f },
                                onDrag = { dy -> dragOffsetY += dy },
                                onDragCancel = { resetDrag() },
                                onDragEnd = {
                                    commitReorderIfNeeded(
                                        keys = keys,
                                        draggingKey = draggingKey,
                                        dragOffsetY = dragOffsetY,
                                        rowHeights = rowHeights,
                                        fallbackPx = fallbackRowPx,
                                        spacingPx = spacingPx,
                                        thresholdPx = dragThresholdPx
                                    ) { oldKeys, newKeys ->
                                        val byKey = state.myEntries.associateBy { "my_${it.id}" }
                                        val before = oldKeys.mapNotNull { byKey[it]?.id }
                                        val after = newKeys.mapNotNull { byKey[it]?.id }
                                        val allIds = state.myEntries.map { it.id }
                                        repo.reorderMyEntries(mergeFilteredReorder(allIds, before, after))
                                    }
                                    resetDrag()
                                }
                            ) { idx, entry, dragMod, handleMod, isDragging ->
                                val ref = SelectedSkillRef(SkillSource.MY, entry.id)
                                val selected = ref in state.selectedRefs
                                val checked = multiMode && ref in multiChecked
                                val wiggle = rememberWiggleDegrees(
                                    active = multiMode && !isDragging,
                                    phaseSeed = idx
                                )
                                SkillRowCard(
                                    modifier = dragMod.graphicsLayer { rotationZ = wiggle },
                                    isDragging = isDragging,
                                    highlighted = !multiMode && selected,
                                    longClickEnabled = !multiMode,
                                    onClick = {
                                        if (multiMode) multiChecked = multiChecked.toggle(ref)
                                        else repo.toggleSelect(ref)
                                    },
                                    onLongClick = {
                                        if (!multiMode) {
                                            multiMode = true
                                            multiChecked = setOf(ref)
                                        }
                                    }
                                ) {
                                    if (multiMode) {
                                        SkillCheckBox(checked = checked)
                                    } else {
                                        SkillIndexBadge(index = globalIdx[ref], selected = selected)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = entry.name,
                                        style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                        color = PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (multiMode) {
                                        DragHandleBox(handleMod, isDragging)
                                    }
                                }
                            }
                        }
                    }

                    page == SkillPickerPage.MY && myShowSelected -> {
                        val items = mySelectedRefs
                        val keys = remember(items) { items.map { "msel_${it.source.name}_${it.key}" } }
                        if (items.isEmpty()) {
                            EmptyHint(
                                text = stringResource(
                                    if (query.isNotBlank()) R.string.skill_picker_empty_selected_query
                                    else R.string.skill_picker_empty_source_selected,
                                    query
                                )
                            )
                        } else {
                            SkillReorderList(
                                items = items,
                                keys = keys,
                                canReorder = true,
                                multiMode = multiMode,
                                draggingKey = draggingKey,
                                dragOffsetY = dragOffsetY,
                                rowHeights = rowHeights,
                                onDragStart = { k -> draggingKey = k; dragOffsetY = 0f },
                                onDrag = { dy -> dragOffsetY += dy },
                                onDragCancel = { resetDrag() },
                                onDragEnd = {
                                    commitReorderIfNeeded(
                                        keys = keys,
                                        draggingKey = draggingKey,
                                        dragOffsetY = dragOffsetY,
                                        rowHeights = rowHeights,
                                        fallbackPx = fallbackRowPx,
                                        spacingPx = spacingPx,
                                        thresholdPx = dragThresholdPx
                                    ) { oldKeys, newKeys ->
                                        val before = oldKeys.mapNotNull { k ->
                                            state.selectedRefs.firstOrNull { "msel_${it.source.name}_${it.key}" == k }
                                        }
                                        val after = newKeys.mapNotNull { k ->
                                            state.selectedRefs.firstOrNull { "msel_${it.source.name}_${it.key}" == k }
                                        }
                                        val allMySel = state.selectedRefs.filter { it.source == SkillSource.MY }
                                        val merged = mergeFilteredReorder(allMySel, before, after)
                                        repo.reorderSourceSelected(SkillSource.MY, merged)
                                    }
                                    resetDrag()
                                }
                            ) { _, ref, dragMod, handleMod, isDragging ->
                                val name = repo.resolveDisplayName(state, ref).orEmpty()
                                val idx = globalIdx[ref] ?: 0
                                val checked = multiMode && ref in multiChecked
                                SkillRowCard(
                                    modifier = dragMod,
                                    isDragging = isDragging,
                                    highlighted = multiMode && checked,
                                    longClickEnabled = !multiMode,
                                    onClick = {
                                        if (multiMode) multiChecked = multiChecked.toggle(ref)
                                    },
                                    onLongClick = {
                                        if (!multiMode) {
                                            clearMulti()
                                            multiMode = true
                                            multiChecked = setOf(ref)
                                        }
                                    }
                                ) {
                                    if (multiMode) {
                                        SkillCheckBox(checked = checked)
                                        Spacer(Modifier.width(4.dp))
                                        SkillIndexBadge(index = idx, selected = true)
                                    } else {
                                        SkillIndexBadge(index = idx, selected = true)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = name,
                                        style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                        color = PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SourceChip(
                                        label = stringResource(R.string.skill_picker_source_my),
                                        color = Color(0xFF86EFAC)
                                    )
                                    if (multiMode) {
                                        Spacer(Modifier.width(4.dp))
                                        DragHandleBox(handleMod, isDragging)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // 根「已选」
                        val items = rootSelectedRefs
                        val keys = remember(items) { items.map { "sel_${it.source.name}_${it.key}" } }
                        if (items.isEmpty()) {
                            EmptyHint(
                                text = stringResource(
                                    if (query.isNotBlank()) R.string.skill_picker_empty_selected_query
                                    else R.string.skill_picker_empty_selected,
                                    query
                                )
                            )
                        } else {
                            SkillReorderList(
                                items = items,
                                keys = keys,
                                canReorder = true,
                                multiMode = multiMode,
                                draggingKey = draggingKey,
                                dragOffsetY = dragOffsetY,
                                rowHeights = rowHeights,
                                onDragStart = { k -> draggingKey = k; dragOffsetY = 0f },
                                onDrag = { dy -> dragOffsetY += dy },
                                onDragCancel = { resetDrag() },
                                onDragEnd = {
                                    commitReorderIfNeeded(
                                        keys = keys,
                                        draggingKey = draggingKey,
                                        dragOffsetY = dragOffsetY,
                                        rowHeights = rowHeights,
                                        fallbackPx = fallbackRowPx,
                                        spacingPx = spacingPx,
                                        thresholdPx = dragThresholdPx
                                    ) { oldKeys, newKeys ->
                                        val byKey = state.selectedRefs.associateBy { "sel_${it.source.name}_${it.key}" }
                                        val before = oldKeys.mapNotNull { byKey[it] }
                                        val after = newKeys.mapNotNull { byKey[it] }
                                        repo.reorderGlobalSelected(mergeFilteredReorder(state.selectedRefs, before, after))
                                    }
                                    resetDrag()
                                }
                            ) { _, ref, dragMod, handleMod, isDragging ->
                                val name = repo.resolveDisplayName(state, ref).orEmpty()
                                val idx = globalIdx[ref] ?: 0
                                val checked = multiMode && ref in multiChecked
                                SkillRowCard(
                                    modifier = dragMod,
                                    isDragging = isDragging,
                                    highlighted = multiMode && checked,
                                    longClickEnabled = !multiMode,
                                    onClick = {
                                        if (multiMode) multiChecked = multiChecked.toggle(ref)
                                    },
                                    onLongClick = {
                                        if (!multiMode) {
                                            clearMulti()
                                            multiMode = true
                                            multiChecked = setOf(ref)
                                        }
                                    }
                                ) {
                                    if (multiMode) {
                                        SkillCheckBox(checked = checked)
                                        Spacer(Modifier.width(4.dp))
                                        SkillIndexBadge(index = idx, selected = true)
                                    } else {
                                        SkillIndexBadge(index = idx, selected = true)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = name,
                                        style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                        color = PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SourceChip(
                                        label = stringResource(
                                            if (ref.source == SkillSource.WIKI) R.string.skill_picker_source_wiki
                                            else R.string.skill_picker_source_my
                                        ),
                                        color = if (ref.source == SkillSource.WIKI) AccentBlueLight else Color(0xFF86EFAC)
                                    )
                                    if (multiMode) {
                                        Spacer(Modifier.width(4.dp))
                                        DragHandleBox(handleMod, isDragging)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 底部单行预览条 / 临时提示
            val prefix = remember(state) { repo.currentFileNamePrefix() }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val notice = noticeText
                if (notice != null) {
                    Text(
                        text = notice,
                        style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
                        color = AccentBlueLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = if (prefix.isNotEmpty()) {
                            stringResource(R.string.skill_picker_prefix_preview_fmt, prefix)
                        } else {
                            stringResource(R.string.skill_picker_prefix_empty)
                        },
                        style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp),
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // ---- 二级弹窗 ----

    if (fetchConfirmOpen) {
        SkillConfirmDialog(
            title = stringResource(R.string.skill_picker_fetch_title),
            message = stringResource(R.string.skill_picker_fetch_confirm),
            confirmLabel = stringResource(R.string.skill_picker_btn_agree),
            cancelLabel = stringResource(R.string.skill_picker_btn_reject),
            danger = false,
            onDismiss = { fetchConfirmOpen = false },
            onConfirm = { launchFetch() }
        )
    }

    if (createDialogOpen) {
        SkillNameInputDialog(
            title = stringResource(R.string.skill_picker_create_title),
            hint = stringResource(R.string.skill_picker_create_hint),
            initialText = "",
            existingNames = state.myEntries.map { it.name },
            onDismiss = { createDialogOpen = false },
            onConfirm = { name ->
                val created = repo.createMyEntry(name)
                createDialogOpen = false
                if (created != null) {
                    noticeText = context.getString(R.string.skill_picker_created_fmt, created.name)
                    if (myShowSelected) {
                        myShowSelected = false
                        query = ""
                        clearMulti()
                    }
                }
            }
        )
    }

    renameWikiTarget?.let { target ->
        SkillNameInputDialog(
            title = stringResource(R.string.skill_picker_rename_title),
            hint = stringResource(R.string.skill_picker_rename_hint),
            initialText = target.displayName,
            existingNames = emptyList(),
            maxLength = 60,
            onDismiss = { renameWikiTarget = null },
            onConfirm = { newName ->
                repo.renameWikiEntry(target.rawTitle, newName)
                renameWikiTarget = null
            }
        )
    }

    deleteMyIds?.let { ids ->
        if (ids.isEmpty()) {
            deleteMyIds = null
        } else {
            val names = state.myEntries.filter { it.id in ids }.map { it.name }
            val msg = if (names.size == 1) {
                stringResource(R.string.skill_picker_delete_my_msg_one, names.single())
            } else {
                stringResource(R.string.skill_picker_delete_my_msg_many, names.size)
            }
            SkillConfirmDialog(
                title = stringResource(R.string.skill_picker_delete_my_title),
                message = msg,
                confirmLabel = stringResource(R.string.skill_picker_btn_delete),
                cancelLabel = stringResource(R.string.skill_picker_btn_cancel),
                danger = true,
                onDismiss = { deleteMyIds = null },
                onConfirm = {
                    repo.deleteMyEntries(ids)
                    deleteMyIds = null
                    clearMulti()
                }
            )
        }
    }

    deleteSelectedRefs?.let { refs ->
        val valid = refs.filter { it in state.selectedRefs }
        if (valid.isEmpty()) {
            deleteSelectedRefs = null
        } else {
            val names = valid.mapNotNull { repo.resolveDisplayName(state, it) }
            val msg = if (names.size == 1) {
                stringResource(R.string.skill_picker_delete_selected_msg_one, names.single())
            } else {
                stringResource(R.string.skill_picker_delete_selected_msg_many, names.size)
            }
            SkillConfirmDialog(
                title = stringResource(R.string.skill_picker_delete_selected_title),
                message = msg,
                confirmLabel = stringResource(R.string.skill_picker_btn_confirm),
                cancelLabel = stringResource(R.string.skill_picker_btn_cancel),
                danger = true,
                onDismiss = { deleteSelectedRefs = null },
                onConfirm = {
                    repo.removeFromSelected(valid)
                    deleteSelectedRefs = null
                    clearMulti()
                }
            )
        }
    }

    verifyWebUrl?.let { url ->
        WikiVerifyWebViewPanel(
            startUrl = url,
            onDismiss = { verifyWebUrl = null },
            onTitlesExtracted = { titles ->
                repo.mergeFetchedWikiTitles(titles)
                noticeText = if (titles.isEmpty()) {
                    context.getString(R.string.skill_picker_fetch_empty)
                } else {
                    context.getString(R.string.skill_picker_fetch_ok_fmt, titles.size)
                }
                verifyWebUrl = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WikiListTemplate(
    state: SkillStoreState,
    filtered: List<WikiSkillEntry>,
    query: String,
    multiMode: Boolean,
    multiChecked: Set<SelectedSkillRef>,
    expandedWikiRaw: String?,
    globalIdx: Map<SelectedSkillRef, Int>,
    onToggleCheck: (SelectedSkillRef) -> Unit,
    onToggleSelect: (SelectedSkillRef) -> Unit,
    onToggleExpand: (String) -> Unit,
    onSaveToMy: (WikiSkillEntry) -> Unit,
    onRename: (WikiSkillEntry) -> Unit
) {
    if (!state.wikiFetched) {
        if (query.isBlank()) {
            EmptyHint(stringResource(R.string.skill_picker_empty_wiki_unfetched))
            return
        }
        val myMatches = SkillRepository.filterMy(state, query)
        if (myMatches.isEmpty()) {
            EmptyHint(stringResource(R.string.skill_picker_empty_my_query, query))
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(myMatches, key = { _, item -> "wiki_fallback_${item.id}" }) { _, entry ->
                val ref = SelectedSkillRef(SkillSource.MY, entry.id)
                val selected = ref in state.selectedRefs
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selected) AccentBlue.copy(alpha = 0.10f)
                            else Color.White.copy(alpha = 0.04f)
                        )
                        .border(
                            0.75.dp,
                            if (selected) AccentBlueLight.copy(alpha = 0.35f)
                            else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(9.dp)
                        )
                        .clickable { onToggleSelect(ref) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkillIndexBadge(index = globalIdx[ref], selected = selected)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = entry.name,
                        style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                        color = PrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    SourceChip(
                        label = stringResource(R.string.skill_picker_source_my),
                        color = Color(0xFF86EFAC)
                    )
                }
            }
        }
        return
    }
    if (filtered.isEmpty()) {
        EmptyHint(
            text = if (query.isNotBlank()) {
                stringResource(R.string.skill_picker_empty_wiki_query, query)
            } else {
                stringResource(R.string.skill_picker_empty_wiki)
            }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        itemsIndexed(filtered, key = { _, item -> item.rawTitle }) { _, entry ->
            val ref = SelectedSkillRef(SkillSource.WIKI, entry.rawTitle)
            val selected = ref in state.selectedRefs
            val checked = multiMode && ref in multiChecked
            val expanded = !multiMode && expandedWikiRaw == entry.rawTitle
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            expanded -> AccentBlue.copy(alpha = 0.16f)
                            multiMode && checked -> AccentBlue.copy(alpha = 0.16f)
                            selected -> AccentBlue.copy(alpha = 0.10f)
                            else -> Color.White.copy(alpha = 0.04f)
                        }
                    )
                    .border(
                        0.75.dp,
                        when {
                            expanded -> AccentBlueLight.copy(alpha = 0.55f)
                            multiMode && checked -> AccentBlueLight.copy(alpha = 0.55f)
                            selected -> AccentBlueLight.copy(alpha = 0.35f)
                            else -> Color.White.copy(alpha = 0.08f)
                        },
                        RoundedCornerShape(9.dp)
                    )
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (multiMode) onToggleCheck(ref) else onToggleSelect(ref)
                            },
                            onLongClick = {
                                if (!multiMode) onToggleExpand(entry.rawTitle)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (multiMode) {
                        SkillCheckBox(checked = checked)
                    } else {
                        SkillIndexBadge(index = globalIdx[ref], selected = selected)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = entry.displayName,
                            style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                            color = PrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.rawTitle != entry.displayName) {
                            Text(
                                text = entry.rawTitle,
                                style = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp),
                                color = MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (expanded) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, bottom = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.weight(1f))
                        SquareInlineButton(
                            label = stringResource(R.string.skill_picker_btn_save_to_my),
                            accent = true,
                            onClick = { onSaveToMy(entry) }
                        )
                        SquareInlineButton(
                            label = stringResource(R.string.skill_picker_btn_rename),
                            accent = false,
                            onClick = { onRename(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SkillReorderList(
    items: List<T>,
    keys: List<String>,
    canReorder: Boolean,
    multiMode: Boolean,
    draggingKey: String?,
    dragOffsetY: Float,
    rowHeights: MutableMap<String, Int>,
    onDragStart: (String) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    itemContent: @Composable (
        index: Int,
        item: T,
        dragModifier: Modifier,
        handleModifier: Modifier,
        isDragging: Boolean
    ) -> Unit
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        itemsIndexed(items, key = { index, _ -> keys.getOrElse(index) { index.toString() } }) { idx, item ->
            val key = keys.getOrElse(idx) { idx.toString() }
            val isDragging = draggingKey == key
            val dragModifier = if (canReorder && multiMode) {
                Modifier.pointerInput(key, keys) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { latestOnDragStart(key) },
                        onDrag = { change, amount ->
                            change.consume()
                            latestOnDrag(amount.y)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragCancel() }
                    )
                }
            } else Modifier
            val handleModifier = if (canReorder && multiMode) {
                Modifier.pointerInput(key, keys) {
                    detectDragGestures(
                        onDragStart = { latestOnDragStart(key) },
                        onDrag = { change, amount ->
                            change.consume()
                            latestOnDrag(amount.y)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragCancel() }
                    )
                }
            } else Modifier
            Box(
                Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 2f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = if (isDragging) 1.02f else 1f
                        scaleY = if (isDragging) 1.02f else 1f
                    }
                    .onSizeChanged { rowHeights[key] = it.height }
            ) {
                itemContent(idx, item, dragModifier, handleModifier, isDragging)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SkillRowCard(
    modifier: Modifier,
    isDragging: Boolean,
    highlighted: Boolean,
    longClickEnabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val clickModifier = if (longClickEnabled) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    isDragging -> AccentBlue.copy(alpha = 0.28f)
                    highlighted -> AccentBlue.copy(alpha = 0.14f)
                    else -> Color.White.copy(alpha = 0.04f)
                }
            )
            .border(
                0.75.dp,
                when {
                    isDragging -> AccentBlueLight.copy(alpha = 0.85f)
                    highlighted -> AccentBlueLight.copy(alpha = 0.48f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                shape
            )
            .then(clickModifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun SkillCheckBox(checked: Boolean) {
    Box(
        Modifier
            .size(20.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) AccentBlue else Color.Transparent)
            .border(
                1.dp,
                if (checked) AccentBlueLight else Color.White.copy(alpha = 0.35f),
                RoundedCornerShape(5.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun SkillIndexBadge(index: Int?, selected: Boolean) {
    Box(
        Modifier
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) AccentBlue else Color.Transparent)
            .border(
                1.dp,
                if (selected) AccentBlueLight else Color.White.copy(alpha = 0.35f),
                RoundedCornerShape(6.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected && index != null && index > 0) {
            Text(
                text = index.toString(),
                style = TextStyle(fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SourceChip(label: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.75.dp, color.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun DragHandleBox(modifier: Modifier, isDragging: Boolean) {
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isDragging) AccentBlue.copy(alpha = 0.34f)
                else Color.White.copy(alpha = 0.06f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.DragIndicator,
            contentDescription = stringResource(R.string.skill_picker_desc_drag),
            tint = if (isDragging) Color(0xFFBFDBFE) else MutedText,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 30.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp),
            color = MutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SkillTabButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .height(26.dp)
            .clip(shape)
            .background(if (active) AccentBlue.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(
                0.75.dp,
                if (active) AccentBlueLight.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (active) Color(0xFFDBEAFE) else SecondaryText,
            maxLines = 1
        )
    }
}

@Composable
private fun SkillActionButton(
    label: String,
    enabled: Boolean,
    accent: Boolean,
    danger: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val textColor = when {
        !enabled -> Color.White.copy(alpha = 0.28f)
        danger -> DangerText
        accent -> Color(0xFFBFDBFE)
        else -> Color(0xFFE2E8F0)
    }
    val bg = when {
        !enabled -> Color.White.copy(alpha = 0.03f)
        danger -> DangerRed.copy(alpha = 0.26f)
        accent -> AccentBlue.copy(alpha = 0.30f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val edge = when {
        !enabled -> Color.White.copy(alpha = 0.08f)
        danger -> Color(0xFFF87171).copy(alpha = 0.55f)
        accent -> AccentBlueLight.copy(alpha = 0.62f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    Box(
        Modifier
            .height(26.dp)
            .clip(shape)
            .background(bg)
            .border(0.75.dp, edge, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SquareInlineButton(
    label: String,
    accent: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .height(28.dp)
            .clip(shape)
            .background(if (accent) AccentBlue.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.10f))
            .border(
                0.75.dp,
                if (accent) AccentBlueLight.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.20f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
            color = if (accent) Color(0xFFDBEAFE) else Color(0xFFE2E8F0),
            maxLines = 1
        )
    }
}

@Composable
private fun SkillNameInputDialog(
    title: String,
    hint: String,
    initialText: String,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    maxLength: Int = 40
) {
    var input by remember(initialText) { mutableStateOf(initialText) }
    val trimmed = input.trim()
    val tooLongOrEmpty = trimmed.isEmpty() || trimmed.length > maxLength
    val duplicate = existingNames.any { it.equals(trimmed, ignoreCase = true) } && trimmed != initialText.trim()
    val showInvalid = input.isNotEmpty() && tooLongOrEmpty
    val showExists = trimmed.isNotEmpty() && !tooLongOrEmpty && duplicate
    val canConfirm = !tooLongOrEmpty && !duplicate

    WotaGlassDialog(onDismiss = onDismiss, minWidth = 250.dp, maxWidth = 310.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.skill_picker_desc_close),
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        val inputShape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(36.dp)
                .clip(inputShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(
                    0.75.dp,
                    if (showInvalid || showExists) Color(0xFFF87171) else Color.White.copy(alpha = 0.16f),
                    inputShape
                )
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (input.isEmpty()) {
                Text(
                    text = hint,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp),
                    color = MutedText.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, color = PrimaryText),
                cursorBrush = SolidColor(AccentBlueLight),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm(trimmed) })
            )
        }
        if (showInvalid || showExists) {
            Text(
                text = if (showInvalid) {
                    stringResource(R.string.skill_picker_name_invalid_fmt, maxLength)
                } else {
                    stringResource(R.string.skill_picker_name_exists)
                },
                style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp),
                color = DangerText,
                modifier = Modifier.padding(start = 16.dp, top = 5.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkillActionButton(
                label = stringResource(R.string.skill_picker_btn_cancel),
                enabled = true,
                accent = false,
                danger = false,
                onClick = onDismiss
            )
            SkillActionButton(
                label = stringResource(R.string.skill_picker_btn_confirm),
                enabled = canConfirm,
                accent = true,
                danger = false,
                onClick = { onConfirm(trimmed) }
            )
        }
    }
}

@Composable
private fun SkillConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    danger: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    WotaGlassDialog(onDismiss = onDismiss, minWidth = 260.dp, maxWidth = 320.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.skill_picker_desc_close),
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Text(
            text = message,
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = SecondaryText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkillActionButton(
                label = cancelLabel,
                enabled = true,
                accent = false,
                danger = false,
                onClick = onDismiss
            )
            SkillActionButton(
                label = confirmLabel,
                enabled = true,
                accent = !danger,
                danger = danger,
                onClick = onConfirm
            )
        }
    }
}

private fun Set<SelectedSkillRef>.toggle(ref: SelectedSkillRef): Set<SelectedSkillRef> =
    if (ref in this) this - ref else this + ref

/**
 * 根据当前可见键顺序 [oldKeys] 与拖拽后目标键顺序 [newKeys]，计算是否需要提交重排。
 */
private fun commitReorderIfNeeded(
    keys: List<String>,
    draggingKey: String?,
    dragOffsetY: Float,
    rowHeights: Map<String, Int>,
    fallbackPx: Float,
    spacingPx: Float,
    thresholdPx: Float,
    onCommit: (oldKeys: List<String>, newKeys: List<String>) -> Unit
) {
    val dragged = draggingKey ?: return
    if (abs(dragOffsetY) < thresholdPx) return
    val draggedIdx = keys.indexOf(dragged)
    if (draggedIdx < 0) return

    fun topOf(idx: Int): Float {
        var y = 0f
        for (i in 0 until idx) {
            y += (rowHeights[keys[i]] ?: fallbackPx).toFloat() + spacingPx
        }
        return y
    }

    val draggedHeight = (rowHeights[dragged] ?: fallbackPx).toFloat()
    val draggedCenter = topOf(draggedIdx) + draggedHeight / 2f + dragOffsetY
    var slot = 0
    for (i in keys.indices) {
        if (i == draggedIdx) continue
        val center = topOf(i) + (rowHeights[keys[i]] ?: fallbackPx).toFloat() / 2f
        if (draggedCenter > center) slot++ else break
    }
    val remaining = keys.filterIndexed { index, _ -> index != draggedIdx }.toMutableList()
    remaining.add(slot.coerceIn(0, remaining.size), dragged)
    if (remaining != keys) {
        onCommit(keys, remaining)
    }
}

/**
 * 有搜索过滤时的保槽重排：按 [filteredBefore] 在全量 [full] 中占据的原槽位，
 * 依次填入重排后的 [filteredAfter]，未过滤项位置与顺序不变。
 */
internal fun <T> mergeFilteredReorder(
    full: List<T>,
    filteredBefore: List<T>,
    filteredAfter: List<T>
): List<T> {
    if (filteredBefore.isEmpty() || filteredAfter.isEmpty()) return full
    val slotIndices = full.indices.filter { full[it] in filteredBefore }
    if (slotIndices.size != filteredAfter.size) return full
    val result = full.toMutableList()
    slotIndices.forEachIndexed { i, fullIdx ->
        result[fullIdx] = filteredAfter[i]
    }
    return result
}
