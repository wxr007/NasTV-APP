package com.nastv.ui.screens.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nastv.data.local.PreferencesRepository
import com.nastv.data.model.CacheStatusResponse
import com.nastv.data.model.Episode
import com.nastv.data.model.VideoDetail
import com.nastv.data.repository.PlayRepository
import com.nastv.data.repository.Result
import com.nastv.data.repository.SourceRepository
import com.nastv.data.repository.UserDataRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 单集缓存状态（服务端下载）。
 * state 取值与服务端一致：idle / caching / completed / failed
 */
data class EpisodeCacheState(
    val state: String,
    val progress: Int = 0,
    val error: String? = null
) {
    val isCompleted: Boolean get() = state == "completed"
    val isCaching: Boolean get() = state == "caching"
    val isFailed: Boolean get() = state == "failed"
}

@HiltViewModel
class PlayViewModel @Inject constructor(
    private val playRepository: PlayRepository,
    private val userDataRepository: UserDataRepository,
    private val preferencesRepository: PreferencesRepository,
    private val sourceRepository: SourceRepository
) : ViewModel() {

    private val _videoDetail = MutableStateFlow<VideoDetail?>(null)
    val videoDetail: StateFlow<VideoDetail?> = _videoDetail.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _selectedLine = MutableStateFlow(0)
    val selectedLine: StateFlow<Int> = _selectedLine.asStateFlow()

    private val _currentEpisodeUrl = MutableStateFlow<String?>(null)
    val currentEpisodeUrl: StateFlow<String?> = _currentEpisodeUrl.asStateFlow()

    private val _currentEpisodeName = MutableStateFlow<String?>(null)
    val currentEpisodeName: StateFlow<String?> = _currentEpisodeName.asStateFlow()

    private val _isFavorite = MutableStateFlow(false)
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    private val _proxyUrl = MutableStateFlow<String?>(null)
    val proxyUrl: StateFlow<String?> = _proxyUrl.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _restorePosition = MutableStateFlow<Long?>(null)
    val restorePosition: StateFlow<Long?> = _restorePosition.asStateFlow()

    private val _seekDuration = MutableStateFlow(10)
    val seekDuration: StateFlow<Int> = _seekDuration.asStateFlow()

    private val _bufferMaxDuration = MutableStateFlow(100)
    val bufferMaxDuration: StateFlow<Int> = _bufferMaxDuration.asStateFlow()

    private val _bufferMinDuration = MutableStateFlow(50)
    val bufferMinDuration: StateFlow<Int> = _bufferMinDuration.asStateFlow()

    private val _cachedEpisodeIndices = MutableStateFlow<Set<Int>>(emptySet())
    val cachedEpisodeIndices: StateFlow<Set<Int>> = _cachedEpisodeIndices.asStateFlow()

    /** 每集缓存状态（含缓存中进度、失败原因），key = 剧集在当前线路中的下标 */
    private val _cacheStates = MutableStateFlow<Map<Int, EpisodeCacheState>>(emptyMap())
    val cacheStates: StateFlow<Map<Int, EpisodeCacheState>> = _cacheStates.asStateFlow()

    private var cachePollJob: Job? = null

    private val _sourceName = MutableStateFlow<String?>(null)
    val sourceName: StateFlow<String?> = _sourceName.asStateFlow()

    private val _adBlockEnabled = MutableStateFlow(false)
    val adBlockEnabled: StateFlow<Boolean> = _adBlockEnabled.asStateFlow()

    /** 全屏按钮是否放在进度条那一行的左侧（设置项：全屏按钮位置） */
    private val _fullscreenButtonOnLeft = MutableStateFlow(false)
    val fullscreenButtonOnLeft: StateFlow<Boolean> = _fullscreenButtonOnLeft.asStateFlow()

    private val _adBlockStrings = MutableStateFlow<List<String>>(emptyList())
    val adBlockStrings: StateFlow<List<String>> = _adBlockStrings.asStateFlow()

    init {
        viewModelScope.launch {
            _seekDuration.value = preferencesRepository.seekDurationFlow.first()
            _bufferMaxDuration.value = preferencesRepository.bufferMaxDurationFlow.first()
            _bufferMinDuration.value = preferencesRepository.bufferMinDurationFlow.first()
        }
        // 持续监听广告屏蔽设置变化
        viewModelScope.launch {
            preferencesRepository.adBlockEnabledFlow.collect { enabled ->
                _adBlockEnabled.value = enabled
            }
        }
        // 持续监听全屏按钮位置（在设置页改完返回播放页也立即生效）
        viewModelScope.launch {
            preferencesRepository.fullscreenButtonSideFlow.collect { side ->
                _fullscreenButtonOnLeft.value = side == "left"
            }
        }
        loadAdBlockStrings()
    }

    fun isAdBlockEnabled(): Boolean = _adBlockEnabled.value

    fun setAdBlockEnabled(enabled: Boolean) {
        _adBlockEnabled.value = enabled
        viewModelScope.launch {
            preferencesRepository.saveAdBlockEnabled(enabled)
        }
    }

    fun setSeekDuration(seconds: Int) {
        _seekDuration.value = seconds
        viewModelScope.launch {
            preferencesRepository.saveSeekDuration(seconds)
        }
    }

    fun getAdBlockStrings(): List<String> = _adBlockStrings.value

    fun loadAdBlockStrings() {
        viewModelScope.launch {
            when (val result = playRepository.getAdBlockStrings()) {
                is Result.Success -> {
                    _adBlockStrings.value = result.data
                }
                is Result.Error -> {
                    android.util.Log.e("PlayViewModel", "获取广告屏蔽字符串失败", result.exception)
                }
                else -> {}
            }
        }
    }

    fun loadVideoDetail(sourceId: String, videoId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _restorePosition.value = null

            // 加载源名称
            when (val sourcesResult = sourceRepository.getSources()) {
                is Result.Success -> {
                    _sourceName.value = sourcesResult.data.find { it.id == sourceId }?.name
                }
                else -> {
                    _sourceName.value = null
                }
            }

            // First, check if there's play progress to restore
            val progressResult = userDataRepository.getPlayProgress(sourceId, videoId)
            val progressData = if (progressResult is Result.Success) progressResult.data else null
            val savedProgress: Float? = progressData?.progress
            val savedLine = progressData?.activeSource ?: 0
            val savedEpisodeIndex = progressData?.activeEpisodeIndex
            val savedEpisodeName = progressData?.episode

            when (val result = playRepository.getVideoDetail(sourceId, videoId)) {
                is Result.Success -> {
                    _videoDetail.value = result.data
                    _isLoading.value = false

                    val episodes = result.data.episodes

                    // Restore line selection from history
                    if (episodes.isNotEmpty()) {
                        val restoredLine = savedLine.coerceIn(0, episodes.size - 1)
                        _selectedLine.value = restoredLine

                        val lineEpisodes = episodes[restoredLine]
                        if (lineEpisodes.isNotEmpty()) {
                            // Restore episode selection from history
                            // 优先用记录的索引；索引缺失或失效（剧集列表变化）时用剧集名兜底匹配
                            val restoredEpisodeIndex = resolveRestoredEpisodeIndex(
                                episodes = lineEpisodes,
                                savedIndex = savedEpisodeIndex,
                                savedName = savedEpisodeName
                            )
                            val restoredEpisode = lineEpisodes[restoredEpisodeIndex]
                            _currentEpisodeUrl.value = restoredEpisode.url
                            _currentEpisodeName.value = restoredEpisode.name
                            // 播放进度只在“进度属于当前恢复的这一集”时才恢复，避免跳错位置
                            if (savedProgress != null && savedProgress > 0f &&
                                (savedEpisodeName.isNullOrBlank() || savedEpisodeName == restoredEpisode.name)
                            ) {
                                _restorePosition.value = (savedProgress * 1000).toLong() // Convert seconds to ms
                            }
                            // 异步加载缓存状态后尝试缓存播放
                            loadCacheStatus(sourceId, videoId, onReady = {
                                playEpisode(restoredEpisode)
                            })
                        } else {
                            loadCacheStatus(sourceId, videoId)
                        }
                    } else {
                        loadCacheStatus(sourceId, videoId)
                    }

                    checkFavoriteStatus(sourceId, videoId)
                }
                is Result.Error -> {
                    _errorMessage.value = result.exception.message
                    _isLoading.value = false
                }
                else -> {}
            }
        }
    }

    /**
     * 计算进入播放页时要恢复的剧集下标：
     * 1. 历史记录的索引有效且（有剧集名时）与名称一致 → 用索引
     * 2. 否则按剧集名在当前线路中匹配 → 用匹配到的下标记
     * 3. 都找不到 → 第一集
     */
    private fun resolveRestoredEpisodeIndex(
        episodes: List<Episode>,
        savedIndex: Int?,
        savedName: String?
    ): Int {
        if (savedIndex != null && savedIndex in episodes.indices) {
            val nameMatches = savedName.isNullOrBlank() || episodes[savedIndex].name == savedName
            if (nameMatches) return savedIndex
        }
        if (!savedName.isNullOrBlank()) {
            val byName = episodes.indexOfFirst { it.name == savedName }
            if (byName >= 0) return byName
        }
        return 0
    }

    private fun checkFavoriteStatus(sourceId: String, videoId: String) {
        viewModelScope.launch {
            val result = userDataRepository.getFavorites()
            if (result is Result.Success) {
                val key = "$sourceId:$videoId"
                _isFavorite.value = result.data.containsKey(key)
            }
        }
    }

    private fun loadCacheStatus(sourceId: String, videoId: String, onReady: (() -> Unit)? = null) {
        viewModelScope.launch {
            val result = playRepository.getCacheStatus(sourceId, videoId)
            if (result is Result.Success) {
                applyCacheStatus(result.data)
                // 有正在缓存的任务（可能是 App 启动前就开始的）→ 继续轮询进度
                if (_cacheStates.value.values.any { it.isCaching }) {
                    startCachePolling(sourceId, videoId)
                }
            }
            onReady?.invoke()
        }
    }

    /**
     * 把服务端返回的缓存状态写入本地状态（用于选集角标与缓存按钮）
     */
    private fun applyCacheStatus(response: CacheStatusResponse) {
        val states = HashMap<Int, EpisodeCacheState>()
        response.episodes.forEach { (key, status) ->
            val index = key.toIntOrNull() ?: return@forEach
            if (status.state == "idle") return@forEach
            states[index] = EpisodeCacheState(
                state = status.state,
                progress = status.progress,
                error = status.error
            )
        }
        _cacheStates.value = states
        _cachedEpisodeIndices.value = states.filterValues { it.isCompleted }.keys
    }

    /**
     * 服务端下载：请求服务端自己抓取该集的分片。
     * 服务端后台执行，这里只负责发起 + 轮询进度。
     */
    fun startServerCache(episode: Episode) {
        val detail = _videoDetail.value ?: return
        val episodes = detail.episodes.getOrNull(_selectedLine.value) ?: return
        val episodeIndex = episodes.indexOfFirst { it.url == episode.url }
        if (episodeIndex < 0) return

        val current = _cacheStates.value[episodeIndex]
        if (current?.isCompleted == true || current?.isCaching == true) return

        // 先乐观置为缓存中，避免重复点击
        _cacheStates.value = _cacheStates.value + (episodeIndex to EpisodeCacheState("caching", 0))

        viewModelScope.launch {
            val result = playRepository.startServerCache(
                sourceId = detail.sourceId,
                videoId = detail.id,
                episodeIndex = episodeIndex,
                url = episode.url,
                title = detail.name,
                episodeUrl = episode.url,
                picUrl = detail.pic
            )
            if (result is Result.Error) {
                _cacheStates.value = _cacheStates.value + (
                    episodeIndex to EpisodeCacheState("failed", 0, result.exception.message)
                    )
                return@launch
            }
            startCachePolling(detail.sourceId, detail.id)
        }
    }

    /**
     * 轮询缓存进度，直到没有任何「缓存中」的任务
     */
    private fun startCachePolling(sourceId: String, videoId: String) {
        if (cachePollJob?.isActive == true) return
        cachePollJob = viewModelScope.launch {
            while (isActive) {
                delay(2000)
                val result = playRepository.getCacheStatus(sourceId, videoId)
                if (result is Result.Success) {
                    applyCacheStatus(result.data)
                    if (_cacheStates.value.values.none { it.isCaching }) break
                }
            }
        }
    }

    fun toggleFavorite() {
        val detail = _videoDetail.value ?: return
        viewModelScope.launch {
            if (_isFavorite.value) {
                val result = userDataRepository.removeFavorite(detail.sourceId, detail.id)
                if (result is Result.Success) {
                    _isFavorite.value = false
                } else if (result is Result.Error) {
                    _errorMessage.value = "取消收藏失败: ${result.exception.message}"
                }
            } else {
                val result = userDataRepository.addFavorite(
                    sourceId = detail.sourceId,
                    videoId = detail.id,
                    name = detail.name,
                    pic = detail.pic,
                    remark = detail.type
                )
                if (result is Result.Success) {
                    _isFavorite.value = true
                } else if (result is Result.Error) {
                    _errorMessage.value = "收藏失败: ${result.exception.message}"
                }
            }
        }
    }

    fun selectLine(lineIndex: Int) {
        val oldLine = _selectedLine.value
        _selectedLine.value = lineIndex
        val detail = _videoDetail.value ?: return
        if (lineIndex >= detail.episodes.size) return

        val newLineEpisodes = detail.episodes[lineIndex]
        if (newLineEpisodes.isEmpty()) return

        // 按位置匹配：用当前剧集在旧线路中的位置选新线路对应位置的剧集
        val oldLineEpisodes = detail.episodes.getOrNull(oldLine) ?: emptyList()
        val currentIdx = oldLineEpisodes.indexOfFirst { it.url == _currentEpisodeUrl.value }
        val targetIdx = if (currentIdx >= 0) currentIdx.coerceIn(0, newLineEpisodes.size - 1) else 0
        val episode = newLineEpisodes[targetIdx]

        _currentEpisodeUrl.value = episode.url
        _currentEpisodeName.value = episode.name
        playEpisode(episode)
    }

    fun playEpisode(episode: Episode) {
        _currentEpisodeName.value = episode.name
        _currentEpisodeUrl.value = episode.url
        viewModelScope.launch {
            val detail = _videoDetail.value
            val episodes = detail?.episodes?.getOrNull(_selectedLine.value) ?: emptyList()
            val episodeIndex = episodes.indexOfFirst { it.url == episode.url }

            android.util.Log.d("PlayViewModel", "playEpisode: idx=$episodeIndex, cached=${_cachedEpisodeIndices.value}, url=${episode.url}")

            // 已缓存则使用本地缓存播放
            if (episodeIndex >= 0 && episodeIndex in _cachedEpisodeIndices.value) {
                val baseUrl = preferencesRepository.getServerUrl()
                val cacheUrl = "$baseUrl/api/cache/${detail!!.sourceId}/${detail.id}/$episodeIndex.m3u8"
                android.util.Log.d("PlayViewModel", "Using cache: $cacheUrl")
                _proxyUrl.value = cacheUrl
                return@launch
            }

            android.util.Log.d("PlayViewModel", "Using resolve API for: ${episode.url}")
            // 未缓存则通过 resolve 接口获取播放地址
            when (val result = playRepository.resolvePlayUrl(episode.url)) {
                is Result.Success -> {
                    _proxyUrl.value = result.data
                }
                is Result.Error -> {
                    _proxyUrl.value = null
                    _currentEpisodeUrl.value = episode.url
                }
                else -> {}
            }
        }
    }

    fun toggleFullscreen() {
        _isFullscreen.value = !_isFullscreen.value
    }

    fun updateBufferSettings(minDuration: Int, maxDuration: Int) {
        _bufferMinDuration.value = minDuration
        _bufferMaxDuration.value = maxDuration
        viewModelScope.launch {
            preferencesRepository.saveBufferMinDuration(minDuration)
            preferencesRepository.saveBufferMaxDuration(maxDuration)
        }
    }

    fun recordPlayHistory(
        sourceId: String,
        videoId: String,
        episode: String,
        videoName: String,
        pic: String? = null,
        progress: Float = 0f,
        duration: Float? = null,
        totalEpisodes: Int? = null,
        activeSource: Int? = null,
        activeEpisodeIndex: Int? = null
    ) {
        viewModelScope.launch {
            userDataRepository.updatePlayProgress(
                sourceId = sourceId,
                videoId = videoId,
                progress = progress,
                episode = episode,
                name = videoName,
                pic = pic,
                duration = duration,
                totalEpisodes = totalEpisodes,
                activeSource = activeSource,
                activeEpisodeIndex = activeEpisodeIndex
            )
        }
    }
}
