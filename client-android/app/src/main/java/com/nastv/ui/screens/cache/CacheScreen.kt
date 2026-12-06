package com.nastv.ui.screens.cache

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nastv.data.model.CachedVideo
import com.nastv.data.model.Video
import com.nastv.ui.components.TVVideoCard
import com.nastv.ui.components.VideoCard
import com.nastv.ui.config.GridDefaults
import com.nastv.ui.theme.LocalIsTv
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurfaceLight
import com.nastv.ui.theme.NasTVTextPrimary
import com.nastv.ui.theme.NasTVTextSecondary
import android.util.Log
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CacheScreen(
    onNavigateToPlay: (String, String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: CacheViewModel = hiltViewModel()
) {
    val isTv = LocalIsTv.current
    val sections by viewModel.sections.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val selectedGroupKey by viewModel.selectedGroupKey.collectAsState()
    val hasGroups by viewModel.hasGroups.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val sourceNameMap by viewModel.sourceNameMap.collectAsState()

    // 是否显示分组标题（仅在「全部」视图下按组分区展示）
    val showSectionHeaders = hasGroups && selectedGroupKey == CacheViewModel.FILTER_ALL

    // TV端遥控器退出键返回
    BackHandler { onNavigateBack() }

    LaunchedEffect(Unit) {
        viewModel.loadCachedVideos()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("已缓存") },
                navigationIcon = {
                    if (!isTv) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 分组筛选（分组定义全部来自服务端；无分组时不显示）
            if (hasGroups && filters.isNotEmpty()) {
                GroupFilterRow(
                    filters = filters,
                    selectedKey = selectedGroupKey,
                    isTv = isTv,
                    onSelect = { viewModel.selectGroup(it) }
                )
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                sections.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (selectedGroupKey == CacheViewModel.FILTER_ALL) "暂无缓存剧集"
                            else "该分组暂无缓存内容"
                        )
                    }
                }

                isTv -> {
                    TvCacheGrid(
                        sections = sections,
                        showHeaders = showSectionHeaders,
                        sourceNameMap = sourceNameMap,
                        viewModel = viewModel,
                        onNavigateToPlay = onNavigateToPlay
                    )
                }

                else -> {
                    PhoneCacheGrid(
                        sections = sections,
                        showHeaders = showSectionHeaders,
                        sourceNameMap = sourceNameMap,
                        onNavigateToPlay = onNavigateToPlay
                    )
                }
            }
        }
    }
}

// ──────────────────────── 分组筛选 ────────────────────────

/**
 * 分组筛选行：全部 / 服务端返回的每个视频组 / 未分组。
 * 分组名、数量、顺序都来自服务端数据，客户端不做推断。
 */
@Composable
private fun GroupFilterRow(
    filters: List<CacheGroupFilter>,
    selectedKey: String,
    isTv: Boolean,
    onSelect: (String) -> Unit
) {
    val listState = rememberLazyListState()

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = if (isTv) 24.dp else 12.dp,
            vertical = if (isTv) 12.dp else 8.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 8.dp)
    ) {
        items(items = filters, key = { it.key }) { filter ->
            GroupChip(
                filter = filter,
                selected = filter.key == selectedKey,
                isTv = isTv,
                onClick = { onSelect(filter.key) }
            )
        }
    }
}

@Composable
private fun GroupChip(
    filter: CacheGroupFilter,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (isTv) 8.dp else 20.dp)

    val background = when {
        focused && selected -> NasTVPrimaryGold.copy(alpha = 0.32f)
        focused -> NasTVPrimaryGold.copy(alpha = 0.18f)
        selected -> NasTVPrimaryGold.copy(alpha = 0.16f)
        else -> NasTVSurfaceLight
    }
    val borderColor = when {
        focused -> NasTVPrimaryGold
        selected -> NasTVPrimaryGold.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val labelColor = if (focused || selected) NasTVPrimaryGold else NasTVTextPrimary

    Row(
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(background, shape)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(
                horizontal = if (isTv) 18.dp else 14.dp,
                vertical = if (isTv) 9.dp else 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = filter.label,
            color = labelColor,
            fontSize = if (isTv) 16.sp else 13.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = filter.count.toString(),
            color = if (focused || selected) NasTVPrimaryGold.copy(alpha = 0.75f) else NasTVTextSecondary,
            fontSize = if (isTv) 14.sp else 12.sp
        )
    }
}

// ──────────────────────── 分区标题 ────────────────────────

@Composable
private fun SectionHeader(title: String, count: Int, isTv: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isTv) 4.dp else 2.dp,
                top = if (isTv) 10.dp else 8.dp,
                bottom = if (isTv) 2.dp else 0.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (isTv) 4.dp else 3.dp)
                .height(if (isTv) 20.dp else 15.dp)
                .background(NasTVPrimaryGold, RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            color = NasTVTextPrimary,
            fontSize = if (isTv) 20.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$count 部",
            color = NasTVTextSecondary,
            fontSize = if (isTv) 14.sp else 12.sp
        )
    }
}

// ──────────────────────── 缓存集数角标 ────────────────────────

@Composable
private fun CachedCountBadge(count: Int, isTv: Boolean) {
    if (count <= 0) return
    Box(
        modifier = Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCCFF0000))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${count}集",
            color = Color.White,
            fontSize = if (isTv) 14.sp else 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ──────────────────────── TV 网格（分区 + 手动行） ────────────────────────

private sealed interface CacheEntry {
    data class Header(val sectionKey: String, val title: String, val count: Int) : CacheEntry
    data class Row(val sectionKey: String, val videos: List<CachedVideo>, val index: Int) : CacheEntry
}

@Composable
private fun TvCacheGrid(
    sections: List<CacheSection>,
    showHeaders: Boolean,
    sourceNameMap: Map<String, String>,
    viewModel: CacheViewModel,
    onNavigateToPlay: (String, String) -> Unit
) {
    val columns = GridDefaults.TV_COLUMNS
    val spacing = GridDefaults.TV_SPACING

    val entries = remember(sections, showHeaders, columns) {
        buildList {
            sections.forEach { section ->
                if (showHeaders) {
                    add(CacheEntry.Header(section.key, section.title, section.videos.size))
                }
                section.videos.chunked(columns).forEachIndexed { rowIndex, rowVideos ->
                    add(CacheEntry.Row(section.key, rowVideos, rowIndex))
                }
            }
        }
    }

    val listState = rememberLazyListState()

    // 焦点恢复目标（条目索引 + 列）
    var focusTargetIndex by remember { mutableIntStateOf(-1) }
    var focusTargetColumn by remember { mutableIntStateOf(0) }
    var isRestoringScroll by remember { mutableStateOf(false) }
    var lastFocusedEntry by remember { mutableIntStateOf(-1) }
    var lastFocusedColumn by remember { mutableIntStateOf(0) }

    // 保存滚动位置（恢复期间跳过）
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { entryIndex ->
            if (!isRestoringScroll) {
                viewModel.saveScrollState(entryIndex, lastFocusedColumn)
            }
        }
    }

    // 从播放页返回后：先滚动到目标条目，再触发焦点恢复
    val savedIndex = viewModel.savedScrollIndex
    val savedColumn = viewModel.savedColumn
    LaunchedEffect(Unit) {
        if (savedIndex > 0 && savedIndex < entries.size) {
            isRestoringScroll = true
            delay(100)
            listState.scrollToItem(savedIndex)
            delay(300)
            listState.scrollToItem(savedIndex)
            delay(200)
            isRestoringScroll = false
            focusTargetIndex = savedIndex
            focusTargetColumn = savedColumn
        }
    }

    // 焦点条目居中滚动
    LaunchedEffect(lastFocusedEntry) {
        if (lastFocusedEntry >= 0) {
            try {
                if (lastFocusedEntry == 0) {
                    listState.animateScrollToItem(0)
                } else {
                    delay(100)
                    val info = listState.layoutInfo
                    val item = info.visibleItemsInfo.find { it.index == lastFocusedEntry }
                    if (item != null) {
                        val vpHeight = info.viewportEndOffset - info.viewportStartOffset
                        val itemTopInVp = item.offset - info.viewportStartOffset
                        val targetTop = (vpHeight - item.size) / 2f
                        val delta = itemTopInVp - targetTop
                        if (abs(delta) > 10f) {
                            listState.animateScrollBy(delta)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("CacheScreen", "居中异常", e)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        itemsIndexed(
            items = entries,
            key = { entryIndex, entry ->
                when (entry) {
                    is CacheEntry.Header -> "cache_header_${entry.sectionKey}"
                    is CacheEntry.Row -> "cache_row_${entry.sectionKey}_${entry.index}_$entryIndex"
                }
            }
        ) { entryIndex, entry ->
            when (entry) {
                is CacheEntry.Header -> SectionHeader(
                    title = entry.title,
                    count = entry.count,
                    isTv = true
                )

                is CacheEntry.Row -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    entry.videos.forEachIndexed { colIndex, cachedVideo ->
                        val video = Video(
                            id = cachedVideo.videoId,
                            name = cachedVideo.title,
                            pic = cachedVideo.picUrl,
                            sourceId = cachedVideo.sourceId
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            TVVideoCard(
                                video = video,
                                onClick = {
                                    viewModel.saveScrollState(entryIndex, colIndex)
                                    onNavigateToPlay(cachedVideo.sourceId, cachedVideo.videoId)
                                },
                                shouldAutoFocus = entryIndex == focusTargetIndex &&
                                    colIndex == focusTargetColumn,
                                sourceName = sourceNameMap[cachedVideo.sourceId],
                                onFocusGained = {
                                    if (entryIndex != lastFocusedEntry) {
                                        lastFocusedEntry = entryIndex
                                    }
                                    lastFocusedColumn = colIndex
                                    viewModel.saveScrollState(entryIndex, colIndex)
                                }
                            )
                            Box(modifier = Modifier.align(Alignment.TopStart)) {
                                CachedCountBadge(count = cachedVideo.cachedCount, isTv = true)
                            }
                        }
                    }
                    // 填充剩余空间
                    val remaining = columns - entry.videos.size
                    if (remaining > 0) {
                        repeat(remaining) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ──────────────────────── 手机网格（分区标题跨列） ────────────────────────

@Composable
private fun PhoneCacheGrid(
    sections: List<CacheSection>,
    showHeaders: Boolean,
    sourceNameMap: Map<String, String>,
    onNavigateToPlay: (String, String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sections.forEach { section ->
            if (showHeaders) {
                item(
                    key = "cache_header_${section.key}",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    SectionHeader(title = section.title, count = section.videos.size, isTv = false)
                }
            }

            items(
                items = section.videos,
                key = { "${it.sourceId}:${it.videoId}" }
            ) { cachedVideo ->
                val video = Video(
                    id = cachedVideo.videoId,
                    name = cachedVideo.title,
                    pic = cachedVideo.picUrl,
                    sourceId = cachedVideo.sourceId
                )
                Box {
                    VideoCard(
                        video = video,
                        onClick = { onNavigateToPlay(cachedVideo.sourceId, cachedVideo.videoId) },
                        sourceName = sourceNameMap[cachedVideo.sourceId]
                    )
                    Box(modifier = Modifier.align(Alignment.TopStart)) {
                        CachedCountBadge(count = cachedVideo.cachedCount, isTv = false)
                    }
                }
            }
        }
    }
}
