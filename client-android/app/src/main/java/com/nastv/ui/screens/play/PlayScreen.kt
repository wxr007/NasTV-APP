package com.nastv.ui.screens.play

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.ui.PlayerView
import com.nastv.MainActivity
import com.nastv.data.repository.AdBlockDataSourceFactory
import com.nastv.ui.theme.LocalIsTv
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(
    sourceId: String,
    videoId: String,
    onNavigateBack: () -> Unit,
    viewModel: PlayViewModel = hiltViewModel()
) {
    val isTv = LocalIsTv.current
    val videoDetail by viewModel.videoDetail.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val selectedLine by viewModel.selectedLine.collectAsState()
    val currentEpisodeUrl by viewModel.currentEpisodeUrl.collectAsState()
    val currentEpisodeName by viewModel.currentEpisodeName.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val proxyUrl by viewModel.proxyUrl.collectAsState()
    val isFullscreen by viewModel.isFullscreen.collectAsState()
    val restorePosition by viewModel.restorePosition.collectAsState()
    val seekDuration by viewModel.seekDuration.collectAsState()
    val cachedEpisodeIndices by viewModel.cachedEpisodeIndices.collectAsState()
    val cacheStates by viewModel.cacheStates.collectAsState()
    val bufferMaxDuration by viewModel.bufferMaxDuration.collectAsState()
    val bufferMinDuration by viewModel.bufferMinDuration.collectAsState()
    val sourceName by viewModel.sourceName.collectAsState()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsState()
    val fullscreenButtonOnLeft by viewModel.fullscreenButtonOnLeft.collectAsState()

    // Player state for custom controls
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableStateOf(0L) }
    var bufferedPosition by remember { mutableStateOf(0L) }
    var totalDuration by remember { mutableStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableStateOf(0f) }
    var isBuffering by remember { mutableStateOf(false) }
    var downloadSpeed by remember { mutableStateOf(0L) }
    var switchingEpisode by remember { mutableStateOf(false) }

    // Video portrait/landscape detection
    var isPortraitVideo by remember { mutableStateOf(false) }

    // Seek indicator
    var seekIndicatorText by remember { mutableStateOf<String?>(null) }
    var indicatorJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    fun showSeekIndicator(text: String?) {
        indicatorJob?.cancel()
        seekIndicatorText = text
        if (text != null) {
            indicatorJob = coroutineScope.launch {
                delay(1000)
                seekIndicatorText = null
            }
        }
    }

    // Drag seek state
    var isDragSeeking by remember { mutableStateOf(false) }
    var dragWasPlayingBefore by remember { mutableStateOf(false) }

    // Long press speed boost
    var speedBoost by remember { mutableFloatStateOf(0f) }
    var speedBeforeBoost by remember { mutableFloatStateOf(1f) }
    var dragStartPosition by remember { mutableLongStateOf(0L) }
    var dragSeekPosition by remember { mutableLongStateOf(0L) }

    // Player width for double-tap position detection
    var playerWidth by remember { mutableFloatStateOf(0f) }

    val activity = LocalContext.current as? ComponentActivity

    LaunchedEffect(sourceId, videoId) {
        viewModel.loadVideoDetail(sourceId, videoId)
    }

    // Handle fullscreen orientation & system bars
    LaunchedEffect(isFullscreen, isTv, isPortraitVideo) {
        activity?.let { act ->
            if (isFullscreen && !isPortraitVideo) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val controller = WindowInsetsControllerCompat(act.window, act.window.decorView)
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else if (isFullscreen && isPortraitVideo) {
                // 竖屏视频全屏时不强制旋转，只隐藏系统栏
                val controller = WindowInsetsControllerCompat(act.window, act.window.decorView)
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else if (isTv) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val controller = WindowInsetsControllerCompat(act.window, act.window.decorView)
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                val controller = WindowInsetsControllerCompat(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Keep screen on during video playback
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // 设置菜单键回调
    DisposableEffect(activity) {
        (activity as? MainActivity)?.onMenuKeyPressed = {
            controlsVisible = !controlsVisible
        }
        onDispose {
            (activity as? MainActivity)?.onMenuKeyPressed = null
        }
    }

    // 全屏时按返回键退出全屏而不是退出页面
    androidx.activity.compose.BackHandler(enabled = isFullscreen) {
        viewModel.toggleFullscreen()
    }

    // Auto-hide controls when playing
    LaunchedEffect(isPlaying, controlsVisible, isSeeking) {
        if (isPlaying && controlsVisible && !isSeeking) {
            delay(3000)
            controlsVisible = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = errorMessage ?: "", color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onNavigateBack) { Text("返回") }
                    }
                }
            }
            videoDetail != null -> {
                videoDetail?.let { detail ->
                        val context = LocalContext.current

                        val bandwidthMeter = remember {
                            DefaultBandwidthMeter.Builder(context).build()
                        }

                        var transferredBytes by remember { mutableLongStateOf(0L) }
                        var lastSpeedTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        var lastTransferredBytes by remember { mutableLongStateOf(0L) }

                        val transferListener = object : TransferListener {
                            override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
                                android.util.Log.d("SpeedDebug", "onTransferInitializing: isNetwork=$isNetwork, source=${source.javaClass.simpleName}")
                            }
                            override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
                                android.util.Log.d("SpeedDebug", "onTransferStart: isNetwork=$isNetwork, source=${source.javaClass.simpleName}")
                            }
                            override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
                                if (isNetwork) {
                                    transferredBytes += bytesTransferred.toLong()
                                }
                                android.util.Log.d("SpeedDebug", "onBytesTransferred: isNetwork=$isNetwork, bytes=$bytesTransferred, total=$transferredBytes")
                            }
                            override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
                                android.util.Log.d("SpeedDebug", "onTransferEnd: isNetwork=$isNetwork")
                            }
                        }

                        val loadControl = DefaultLoadControl.Builder()
                            .setBufferDurationsMs(
                                50 * 1000,  // minBuffer (固定50秒)
                                bufferMaxDuration * 1000,  // maxBuffer
                                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
                                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
                            )
                            .build()

                        val exoPlayerRef = remember { mutableStateOf<ExoPlayer?>(null) }
                        // 保存重建前的播放位置，在 setMediaItem 后恢复
                        val savedPositionForRestore = remember(bufferMaxDuration) {
                            exoPlayerRef.value?.currentPosition ?: 0L
                        }
                        // 磁盘缓存，300MB 上限，LRU 策略自动驱逐旧数据
                        // 安全初始化：上次退出时如果数据库损坏，清理重建
                        val cacheDir = java.io.File(context.cacheDir, "exoplayer_cache")
                        val cache: SimpleCache? = remember(cacheDir) {
                            try {
                                SimpleCache(
                                    cacheDir,
                                    LeastRecentlyUsedCacheEvictor(300 * 1024 * 1024),
                                    StandaloneDatabaseProvider(context)
                                )
                            } catch (e: Exception) {
                                android.util.Log.e("PlayScreen", "缓存初始化失败，清理后重试", e)
                                cacheDir.deleteRecursively()
                                try {
                                    SimpleCache(
                                        cacheDir,
                                        LeastRecentlyUsedCacheEvictor(300 * 1024 * 1024),
                                        StandaloneDatabaseProvider(context)
                                    )
                                } catch (e2: Exception) {
                                    android.util.Log.e("PlayScreen", "缓存初始化再次失败，禁用磁盘缓存", e2)
                                    null
                                }
                            }
                        }
                        // 退出页面时释放缓存，关闭数据库连接，防止下次进入时锁冲突
                        DisposableEffect(cache) {
                            onDispose {
                                cache?.release()
                            }
                        }

                        val exoPlayer = remember(bufferMaxDuration, adBlockEnabled) {
                            // 每次重建时重新创建 DataSource 工厂，确保广告屏蔽设置生效
                            val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                                .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                                .setAllowCrossProtocolRedirects(true)
                                .setDefaultRequestProperties(mapOf("Referer" to "https://v.didibo2.com/"))

                            val finalHttpFactory = if (adBlockEnabled) {
                                AdBlockDataSourceFactory(
                                    baseFactory = httpDataSourceFactory,
                                    isEnabled = { viewModel.isAdBlockEnabled() },
                                    adBlockStrings = { viewModel.getAdBlockStrings() }
                                )
                            } else {
                                httpDataSourceFactory
                            }

                            // 用 CacheDataSource 包装，实现本地磁盘缓存（cache 为 null 时退化为纯网络）
                            val dataSourceFactory = if (cache != null) {
                                val cacheDsFactory = CacheDataSource.Factory()
                                    .setCache(cache)
                                    .setUpstreamDataSourceFactory(finalHttpFactory)
                                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                                DefaultDataSource.Factory(context, cacheDsFactory)
                                    .setTransferListener(transferListener)
                            } else {
                                DefaultDataSource.Factory(context, finalHttpFactory)
                                    .setTransferListener(transferListener)
                            }

                            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
                            val oldPlayer = exoPlayerRef.value
                            // 保存旧播放器的播放状态
                            val savedIsPlaying = oldPlayer?.isPlaying ?: true
                            // 释放旧的 ExoPlayer，防止两个播放器同时播放
                            oldPlayer?.release()
                            val player = ExoPlayer.Builder(context)
                                .setMediaSourceFactory(mediaSourceFactory)
                                .setBandwidthMeter(bandwidthMeter)
                                .setLoadControl(loadControl)
                                .build()
                            // 首次进入自动播放，重建时保持之前的播放/暂停状态
                            player.playWhenReady = if (oldPlayer == null) true else savedIsPlaying
                            player.addListener(object : Player.Listener {
                                override fun onIsPlayingChanged(playing: Boolean) {
                                    android.util.Log.d("ExoPlayer", "onIsPlayingChanged: $playing")
                                    isPlaying = playing
                                }
                                override fun onPlaybackStateChanged(state: Int) {
                                    val stateStr = when (state) {
                                        Player.STATE_IDLE -> "IDLE"
                                        Player.STATE_BUFFERING -> "BUFFERING"
                                        Player.STATE_READY -> "READY"
                                        Player.STATE_ENDED -> "ENDED"
                                        else -> "UNKNOWN"
                                    }
                                    android.util.Log.d("ExoPlayer", "onPlaybackStateChanged: $stateStr, duration=${player.duration}")
                                    if (state == Player.STATE_READY) totalDuration = player.duration
                                    isBuffering = state == Player.STATE_BUFFERING
                                }
                                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                                    android.util.Log.e("ExoPlayer", "onPlayerError: ${error.errorCodeName}, ${error.message}", error)
                                }
                                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                                    isPortraitVideo = videoSize.width > 0 && videoSize.height > 0 && videoSize.width < videoSize.height
                                }
                            })
                            exoPlayerRef.value = player
                            player
                        }

                        // 使用 TransferListener 统计的字节数计算瞬时速度
                        LaunchedEffect(exoPlayer) {
                            while (true) {
                                delay(1000)
                                val now = System.currentTimeMillis()
                                val elapsed = (now - lastSpeedTime) / 1000f
                                val bytesDelta = transferredBytes - lastTransferredBytes
                                if (elapsed > 0) {
                                    downloadSpeed = (bytesDelta / elapsed).toLong()
                                }
                                lastTransferredBytes = transferredBytes
                                lastSpeedTime = now
                            }
                        }

                    // Update player state
                    LaunchedEffect(exoPlayer) {
                        while (true) {
                            if (!isSeeking) {
                                currentPosition = exoPlayer.currentPosition
                                bufferedPosition = exoPlayer.bufferedPosition
                                totalDuration = exoPlayer.duration.coerceAtLeast(0)
                            }
                            delay(500)
                        }
                    }

                    val playUrl = proxyUrl ?: currentEpisodeUrl

                    LaunchedEffect(playUrl, exoPlayer) {
                        playUrl?.let { url ->
                            // 在 setMediaItem 之前保存当前播放位置
                            val positionBeforeSwitch = exoPlayer.currentPosition
                            val mediaItem = MediaItem.fromUri(url)
                            exoPlayer.setMediaItem(mediaItem)
                            exoPlayer.prepare()
                            if (!switchingEpisode) {
                                // 优先使用切换前位置（切换线路），否则使用缓冲重建保存的位置
                                val restorePos = if (positionBeforeSwitch > 0) positionBeforeSwitch else savedPositionForRestore
                                if (restorePos > 0) {
                                    var attempts = 0
                                    while (exoPlayer.duration <= 0 && attempts < 20) { delay(300); attempts++ }
                                    if (exoPlayer.duration > 0) {
                                        exoPlayer.seekTo(restorePos.coerceAtMost(exoPlayer.duration))
                                    }
                                }
                            }
                            switchingEpisode = false
                        }
                    }

                    // Restore play position from history
                    var positionRestored by remember { mutableStateOf(false) }
                    LaunchedEffect(restorePosition, exoPlayer) {
                        restorePosition?.let { pos ->
                            if (!positionRestored) {
                                var attempts = 0
                                while (exoPlayer.duration <= 0 && attempts < 10) { delay(500); attempts++ }
                                if (exoPlayer.duration > 0) {
                                    exoPlayer.seekTo(pos.coerceAtMost(exoPlayer.duration))
                                    positionRestored = true
                                }
                            }
                        }
                    }

                    // Record play history when episode changes
                    LaunchedEffect(currentEpisodeName, detail.id) {
                        currentEpisodeName?.let { name ->
                            viewModel.recordPlayHistory(
                                sourceId = detail.sourceId, videoId = detail.id, episode = name,
                                videoName = detail.name, pic = detail.pic, progress = 0f, duration = null,
                                totalEpisodes = detail.episodes.getOrNull(selectedLine)?.size,
                                activeSource = selectedLine,
                                activeEpisodeIndex = detail.episodes.getOrNull(selectedLine)
                                    ?.indexOfFirst { it.name == name }?.takeIf { it >= 0 }
                            )
                        }
                    }

                    // Periodically update play progress
                    LaunchedEffect(currentEpisodeName, detail.id) {
                        while (true) {
                            if (isPlaying && totalDuration > 0) {
                                viewModel.recordPlayHistory(
                                    sourceId = detail.sourceId, videoId = detail.id,
                                    episode = currentEpisodeName ?: "", videoName = detail.name,
                                    pic = detail.pic,
                                    progress = currentPosition.toFloat() / 1000f,
                                    duration = totalDuration.toFloat() / 1000f,
                                    totalEpisodes = detail.episodes.getOrNull(selectedLine)?.size,
                                    activeSource = selectedLine,
                                    activeEpisodeIndex = detail.episodes.getOrNull(selectedLine)
                                        ?.indexOfFirst { it.name == currentEpisodeName }?.takeIf { it >= 0 }
                                )
                            }
                            delay(10000)
                        }
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            // 释放最新的播放器，防止退出后仍在播放
                            exoPlayerRef.value?.release()
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }

                    // Common gesture handler
                    val gestureModifier = Modifier
                        .onSizeChanged { playerWidth = it.width.toFloat() }
                        .pointerInput(seekDuration) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val width = size.width.toFloat()
                                val xFraction = down.position.x / width
                                val longPressMs = viewConfiguration.longPressTimeoutMillis

                                val up = withTimeoutOrNull(longPressMs) {
                                    waitForUpOrCancellation()
                                }

                                if (up != null) {
                                    // 在长按超时前抬起 → 判断单击/双击
                                    val secondDown = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                                        awaitFirstDown(requireUnconsumed = false)
                                    }
                                    if (secondDown != null) {
                                        // 双击
                                        val xFraction2 = secondDown.position.x / width
                                        waitForUpOrCancellation()
                                        val fraction = if (playerWidth > 0) xFraction2 else 0.5f
                                        when {
                                            fraction < 0.2f -> {
                                                val durMs = seekDuration * 1000L
                                                exoPlayer.seekTo((exoPlayer.currentPosition - durMs).coerceAtLeast(0))
                                                showSeekIndicator("◀◀ ${seekDuration}s")
                                            }
                                            fraction > 0.8f -> {
                                                val durMs = seekDuration * 1000L
                                                exoPlayer.seekTo((exoPlayer.currentPosition + durMs).coerceAtMost(exoPlayer.duration))
                                                showSeekIndicator("${seekDuration}s ▶▶")
                                            }
                                            else -> {
                                                if (exoPlayer.isPlaying) {
                                                    exoPlayer.pause()
                                                    showSeekIndicator("")
                                                } else {
                                                    exoPlayer.play()
                                                    showSeekIndicator("")
                                                }
                                            }
                                        }
                                    } else {
                                        // 单击
                                        if (!isDragSeeking) controlsVisible = !controlsVisible
                                    }
                                } else {
                                    // 长按 → 倍速播放，可上下滑动调节速率
                                    if (exoPlayer.isPlaying) {
                                        speedBeforeBoost = exoPlayer.playbackParameters.speed
                                        var currentSpeed = 2.0f
                                        exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(currentSpeed)
                                        speedBoost = currentSpeed
                                        val startY = down.position.y
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val released = event.changes.all { !it.pressed }
                                            if (released) break
                                            val y = event.changes.firstOrNull()?.position?.y ?: startY
                                            val deltaY = (startY - y) / size.height.toFloat()
                                            val newSpeed = (2.0f + deltaY * 5.0f).coerceIn(1.5f, 4.0f)
                                            if (kotlin.math.abs(newSpeed - currentSpeed) >= 0.1f) {
                                                currentSpeed = newSpeed
                                                exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(currentSpeed)
                                                speedBoost = currentSpeed
                                            }
                                        }
                                        exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(speedBeforeBoost)
                                        speedBoost = 0f
                                    }
                                }
                            }
                        }
                        // 水平拖动 seek（手机端）
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    if (speedBoost > 0f) return@detectHorizontalDragGestures
                                    dragStartPosition = exoPlayer.currentPosition
                                    dragSeekPosition = dragStartPosition
                                    dragWasPlayingBefore = exoPlayer.isPlaying
                                    isDragSeeking = true
                                    if (exoPlayer.isPlaying) exoPlayer.pause()
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    if (speedBoost > 0f) return@detectHorizontalDragGestures
                                    if (playerWidth > 0 && totalDuration > 0) {
                                        // 屏幕宽度映射到总时长，累加到当前拖拽位置
                                        val deltaMs = (dragAmount / playerWidth * totalDuration).toLong()
                                        dragSeekPosition = (dragSeekPosition + deltaMs)
                                            .coerceIn(0, totalDuration)
                                        seekIndicatorText = "${formatTime(dragSeekPosition)} / ${formatTime(totalDuration)}"
                                    }
                                },
                                onDragEnd = {
                                    if (speedBoost > 0f) return@detectHorizontalDragGestures
                                    isDragSeeking = false
                                    exoPlayer.seekTo(dragSeekPosition)
                                    seekIndicatorText = null
                                    if (dragWasPlayingBefore) exoPlayer.play()
                                },
                                onDragCancel = {
                                    if (speedBoost > 0f) return@detectHorizontalDragGestures
                                    isDragSeeking = false
                                    exoPlayer.seekTo(dragStartPosition)
                                    seekIndicatorText = null
                                    if (dragWasPlayingBefore) exoPlayer.play()
                                }
                            )
                        }

                    if (isFullscreen) {
                        // Fullscreen mode (shared between TV and phone)
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.Black)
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
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!seekIndicatorText.isNullOrBlank()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = seekIndicatorText ?: "", color = Color.White, fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            // 全屏居中播放按钮
                            if (!isBuffering && !isPlaying) {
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

                            if (controlsVisible) {
                                IconButton(
                                    onClick = { viewModel.toggleFullscreen() },
                                    modifier = Modifier
                                        // 与竖屏进度条行的全屏按钮保持一致：设置里选左就靠左上角
                                        .align(if (fullscreenButtonOnLeft) Alignment.TopStart else Alignment.TopEnd)
                                        .padding(16.dp)
                                        .size(40.dp)
                                        .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                ) {
                                    Icon(
                                        Icons.Default.FullscreenExit,
                                        contentDescription = "退出全屏",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 32.dp)
                                ) {
                                    VideoSeekBar(
                                        value = if (isSeeking) seekPosition
                                            else if (totalDuration > 0) currentPosition.toFloat() / totalDuration.toFloat() else 0f,
                                        bufferedValue = if (totalDuration > 0) bufferedPosition.toFloat() / totalDuration.toFloat() else 0f,
                                        onValueChange = { seekPosition = it; isSeeking = true },
                                        onValueChangeFinished = { v ->
                                            exoPlayer.seekTo((v * totalDuration).toLong())
                                            currentPosition = (v * totalDuration).toLong()
                                            isSeeking = false
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        playedColor = Color(0xFFFF4081),
                                        bufferedColor = Color(0xFF81C784),
                                        unplayedColor = Color.Gray.copy(alpha = 0.3f),
                                        thumbColor = Color(0xFFFF4081)
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(text = formatTime(currentPosition), style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        Text(text = formatTime(totalDuration), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    } else if (isTv) {
                        // TV 端布局
                        TvPlayContent(
                            detail = detail,
                            exoPlayer = exoPlayer,
                            gestureModifier = Modifier,  // TV模式不使用触屏手势
                            seekIndicatorText = seekIndicatorText,
                            controlsVisible = controlsVisible,
                            isPlaying = isPlaying,
                            currentPosition = currentPosition,
                            bufferedPosition = bufferedPosition,
                            totalDuration = totalDuration,
                            isSeeking = isSeeking,
                            seekPosition = seekPosition,
                            isFullscreen = isFullscreen,
                            selectedLine = selectedLine,
                            currentEpisodeName = currentEpisodeName,
                            isFavorite = isFavorite,
                            cachedEpisodeIndices = cachedEpisodeIndices,
                            cacheStates = cacheStates,
                            isBuffering = isBuffering,
                            downloadSpeed = downloadSpeed,
                            bufferMaxDuration = bufferMaxDuration,
                            bufferMinDuration = bufferMinDuration,
                            sourceName = sourceName,
                            onToggleFavorite = { viewModel.toggleFavorite() },
                            onCacheEpisode = { viewModel.startServerCache(it) },
                            onSelectLine = { viewModel.selectLine(it) },
                            onPlayEpisode = { episode ->
                                switchingEpisode = true
                                viewModel.playEpisode(episode)
                            },
                            onToggleFullscreen = { viewModel.toggleFullscreen() },
                            onSeekFinished = { pos ->
                                exoPlayer.seekTo(pos)
                                currentPosition = pos
                                isSeeking = false
                            },
                            onSeekChange = { seekPosition = it },
                            onSeekStart = { isSeeking = true },
                            onPlayPause = {
                                if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onUpdateBufferSettings = { min, max -> viewModel.updateBufferSettings(min, max) },
                            onSeekIndicator = { text -> showSeekIndicator(text) },
                            adBlockEnabled = adBlockEnabled,
                            onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                            seekDuration = seekDuration,
                            onUpdateSeekDuration = { viewModel.setSeekDuration(it) },
                        )
                    } else {
                        // 手机端布局
                        PhonePlayContent(
                            detail = detail,
                            exoPlayer = exoPlayer,
                            gestureModifier = gestureModifier,
                            seekIndicatorText = seekIndicatorText,
                            controlsVisible = controlsVisible,
                            isPlaying = isPlaying,
                            currentPosition = currentPosition,
                            bufferedPosition = bufferedPosition,
                            totalDuration = totalDuration,
                            isSeeking = isSeeking,
                            seekPosition = seekPosition,
                            isFullscreen = isFullscreen,
                            selectedLine = selectedLine,
                            currentEpisodeName = currentEpisodeName,
                            isFavorite = isFavorite,
                            cachedEpisodeIndices = cachedEpisodeIndices,
                            cacheStates = cacheStates,
                            isBuffering = isBuffering,
                            downloadSpeed = downloadSpeed,
                            speedBoost = speedBoost,
                            sourceName = sourceName,
                            onToggleFavorite = { viewModel.toggleFavorite() },
                            onCacheEpisode = { viewModel.startServerCache(it) },
                            onSelectLine = { viewModel.selectLine(it) },
                            onPlayEpisode = { episode ->
                                switchingEpisode = true
                                viewModel.playEpisode(episode)
                            },
                            onToggleFullscreen = { viewModel.toggleFullscreen() },
                            onSeekFinished = { pos ->
                                exoPlayer.seekTo(pos)
                                currentPosition = pos
                                isSeeking = false
                            },
                            onSeekChange = { 
                                seekPosition = it
                                isSeeking = true
                            },
                            onSeekStart = { isSeeking = true },
                            onPlayPause = {
                                if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            fullscreenButtonOnLeft = fullscreenButtonOnLeft,
                            paddingValues = paddingValues,
                        )
                    }
                }
            }
        }
    }
}

fun formatSpeed(bytesPerSecond: Long): String {
    return when {
        bytesPerSecond >= 1_000_000 -> String.format("%.1f MB/s", bytesPerSecond / 1_000_000.0)
        bytesPerSecond >= 1_000 -> String.format("%.1f KB/s", bytesPerSecond / 1_000.0)
        else -> "$bytesPerSecond B/s"
    }
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
