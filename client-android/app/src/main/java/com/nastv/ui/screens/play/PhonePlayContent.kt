package com.nastv.ui.screens.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.Toast
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.nastv.data.model.VideoDetail

/**
 * 手机端播放页布局（竖屏，触摸操作）
 */
@Composable
fun PhonePlayContent(
    detail: VideoDetail,
    exoPlayer: ExoPlayer,
    gestureModifier: Modifier,
    seekIndicatorText: String?,
    controlsVisible: Boolean,
    isPlaying: Boolean,
    currentPosition: Long,
    bufferedPosition: Long,
    totalDuration: Long,
    isSeeking: Boolean,
    seekPosition: Float,
    isFullscreen: Boolean,
    selectedLine: Int,
    currentEpisodeName: String?,
    isFavorite: Boolean,
    cachedEpisodeIndices: Set<Int>,
    cacheStates: Map<Int, EpisodeCacheState> = emptyMap(),
    isBuffering: Boolean,
    downloadSpeed: Long,
    speedBoost: Float,
    sourceName: String?,
    onToggleFavorite: () -> Unit,
    onSelectLine: (Int) -> Unit,
    onPlayEpisode: (com.nastv.data.model.Episode) -> Unit,
    onCacheEpisode: (com.nastv.data.model.Episode) -> Unit = {},
    onToggleFullscreen: () -> Unit,
    onSeekFinished: (Long) -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekStart: () -> Unit,
    onPlayPause: () -> Unit,
    paddingValues: androidx.compose.foundation.layout.PaddingValues,
    /** 全屏按钮放在进度条行的左侧（设置项「全屏按钮位置」），默认右侧 */
    fullscreenButtonOnLeft: Boolean = false,
) {
    var episodesExpanded by remember { mutableStateOf(false) }
    var sortAscending by remember { mutableStateOf(true) }
    var detailExpanded by remember { mutableStateOf(false) }

    // 选集网格状态：进入播放页（或切换线路）时定位到历史播放的那一集
    val episodeGridState = rememberLazyGridState()
    var episodeAutoLocated by remember(detail.id, selectedLine) { mutableStateOf(false) }
    val currentLineEpisodes = detail.episodes.getOrNull(selectedLine) ?: emptyList()
    val currentSortedEpisodes = if (sortAscending) currentLineEpisodes else currentLineEpisodes.reversed()
    LaunchedEffect(currentEpisodeName, selectedLine, currentSortedEpisodes.size) {
        if (!episodeAutoLocated && !currentEpisodeName.isNullOrBlank() && currentSortedEpisodes.isNotEmpty()) {
            val idx = currentSortedEpisodes.indexOfFirst { it.name == currentEpisodeName }
            if (idx >= 0) {
                episodeGridState.scrollToItem(idx)
                episodeAutoLocated = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
    ) {
        // 播放器区域（固定，不在 LazyColumn 中）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Box(modifier = Modifier.fillMaxSize().then(gestureModifier))

            if (!seekIndicatorText.isNullOrBlank()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = seekIndicatorText ?: "",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // 倍速指示器（顶部居中）
            if (speedBoost > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "%.1fx".format(speedBoost),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
            }

            // 右上角始终显示下载速度
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formatSpeed(downloadSpeed).also { android.util.Log.d("SpeedDebugUI", "PhonePlayContent speed: $it, raw=$downloadSpeed") },
                    color = Color.White,
                    fontSize = 11.sp
                )
            }

            // 缓冲时显示加载动画 + 速度
            if (isBuffering) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = formatSpeed(downloadSpeed),
                            color = Color.White,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // 居中播放/暂停按钮
            if (!isBuffering) {
                if (!isPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(80.dp)
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }

        // 进度条区域（播放器下方，始终可见）
        val bgColor = MaterialTheme.colorScheme.background
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val pinkColor = Color(0xFFFF4081)
            VideoSeekBar(
                value = if (isSeeking) seekPosition
                    else if (totalDuration > 0) currentPosition.toFloat() / totalDuration.toFloat()
                    else 0f,
                bufferedValue = if (totalDuration > 0) bufferedPosition.toFloat() / totalDuration.toFloat() else 0f,
                onValueChange = {
                    onSeekStart()
                    onSeekChange(it)
                },
                onValueChangeFinished = { v ->
                    onSeekFinished((v * totalDuration).toLong())
                },
                modifier = Modifier.fillMaxWidth(),
                playedColor = pinkColor,
                bufferedColor = Color(0xFF81C784),
                unplayedColor = Color.Gray.copy(alpha = 0.3f),
                thumbColor = pinkColor
            )

            // 全屏按钮：位置由设置决定（左/右），两侧共用同一份实现
            val fullscreenButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { onToggleFullscreen() },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Fullscreen,
                        contentDescription = "全屏",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (fullscreenButtonOnLeft) {
                    fullscreenButton()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = formatTime(currentPosition),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatTime(totalDuration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (!fullscreenButtonOnLeft) {
                    Spacer(modifier = Modifier.width(8.dp))
                    fullscreenButton()
                }
            }
        }

        // 内容区域（可滚动）
        LazyColumn(
            modifier = Modifier.fillMaxWidth()
        ) {
            // 视频信息和详情
            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Title row with favorite button
                    val clipboardManager = LocalClipboardManager.current
                    val context = LocalContext.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = detail.name,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(detail.name))
                                    Toast.makeText(context, "已复制标题", Toast.LENGTH_SHORT).show()
                                }
                        )
                        IconButton(onClick = { onToggleFavorite() }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "收藏",
                                tint = if (isFavorite) Color(0xFFFF4081) else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 缓存到服务器（服务端下载当前集）
                        val currentEpIndex = currentLineEpisodes.indexOfFirst { it.name == currentEpisodeName }
                        val curCacheState = cacheStates[currentEpIndex]
                        val cacheDone = curCacheState?.isCompleted == true
                        val cacheBusy = curCacheState?.isCaching == true
                        IconButton(
                            onClick = {
                                currentLineEpisodes.getOrNull(currentEpIndex)?.let { onCacheEpisode(it) }
                            },
                            enabled = currentEpIndex >= 0 && !cacheDone && !cacheBusy
                        ) {
                            if (cacheBusy) {
                                CircularProgressIndicator(
                                    progress = { (curCacheState?.progress ?: 0) / 100f },
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = if (cacheDone) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                                    contentDescription = "缓存到服务器",
                                    tint = when {
                                        cacheDone -> Color(0xFF4CAF50)
                                        curCacheState?.isFailed == true -> Color(0xFFFF7043)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }

                    // Meta info row
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            detail.area?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
                            detail.year?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
                            detail.type?.let {
                                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4CAF50))
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = sourceName ?: detail.sourceId,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            text = if (detailExpanded) "收起详情" else "展开详情",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { detailExpanded = !detailExpanded }
                        )
                    }

                    // 服务端缓存进度 / 失败提示
                    val activeCacheState = cacheStates[currentLineEpisodes.indexOfFirst { it.name == currentEpisodeName }]
                    if (activeCacheState?.isCaching == true || activeCacheState?.isFailed == true) {
                        Text(
                            text = if (activeCacheState.isCaching) {
                                "正在缓存到服务器 ${activeCacheState.progress}%"
                            } else {
                                "缓存失败，点右上角下载图标重试"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeCacheState.isCaching) MaterialTheme.colorScheme.primary else Color(0xFFFF7043),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    // Description
                    detail.content?.let { desc ->
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (detailExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(bottom = 16.dp)
                                .clickable { detailExpanded = !detailExpanded }
                        )
                    }

                    // Line selector
                    if (detail.playFrom.size > 1) {
                        Text(text = "播放线路", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(items = detail.playWithIndex) { (index, name) ->
                                FilterChip(
                                    selected = index == selectedLine,
                                    onClick = { onSelectLine(index) },
                                    label = { Text(name) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Episode section header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "选集", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.clickable { sortAscending = !sortAscending },
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (sortAscending) "正序" else "倒序",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = Icons.Default.SwapVert,
                                    contentDescription = "排序",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.clickable { episodesExpanded = !episodesExpanded },
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (episodesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (episodesExpanded) "收起" else "展开",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (episodesExpanded) "收起" else "展开",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Episode grid
            item {
                val episodes = detail.episodes.getOrNull(selectedLine) ?: emptyList()
                val sortedEpisodes = if (sortAscending) episodes else episodes.reversed()
                if (sortedEpisodes.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        state = episodeGridState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(
                                min = if (episodesExpanded) 0.dp else 60.dp,
                                max = if (episodesExpanded) 300.dp else 60.dp
                            )
                    ) {
                        itemsIndexed(items = sortedEpisodes) { index, episode ->
                            val isCurrentEpisode = episode.name == currentEpisodeName
                            val originalIndex = if (sortAscending) index else episodes.size - 1 - index
                            val isCached = originalIndex in cachedEpisodeIndices
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.5f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCurrentEpisode)
                                        Color(0xFF4CAF50).copy(alpha = 0.15f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (isCurrentEpisode)
                                        androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF4CAF50))
                                    else
                                        null,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onPlayEpisode(episode) }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = episode.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCurrentEpisode) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                // Cached indicator dot
                                if (isCached) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(8.dp)
                                            .background(
                                                color = Color(0xFFFFD700),
                                                shape = CircleShape
                                            )
                                    )
                                } else {
                                    val epCacheState = cacheStates[originalIndex]
                                    if (epCacheState?.isCaching == true) {
                                        Text(
                                            text = "${epCacheState.progress}%",
                                            color = Color(0xFFFFD700),
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
