package com.nastv.ui.screens.cache

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nastv.data.model.CachedVideo
import com.nastv.data.model.CachedVideoGroup
import com.nastv.data.repository.Result
import com.nastv.data.repository.SourceRepository
import com.nastv.data.repository.UserDataRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 缓存页的一个分区：对应服务端返回的一个视频组，或「未分组」。
 */
data class CacheSection(
    val key: String,
    /** 分组名（「未分组」也由客户端给出标题）；无需显示标题时为空串 */
    val title: String,
    val videos: List<CachedVideo>
)

/**
 * 缓存页顶部的分组筛选项。
 */
data class CacheGroupFilter(
    val key: String,
    val label: String,
    val count: Int
)

@HiltViewModel
class CacheViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val sourceRepository: SourceRepository
) : ViewModel() {

    companion object {
        /** 筛选项：「全部」 */
        const val FILTER_ALL = "__all__"

        /** 筛选项 / 分区 key：「未分组」 */
        const val FILTER_NONE = "__none__"

        const val UNGROUPED_TITLE = "未分组"
    }

    private val _sourceNameMap = MutableStateFlow<Map<String, String>>(emptyMap())
    val sourceNameMap: StateFlow<Map<String, String>> = _sourceNameMap.asStateFlow()

    init {
        loadSources()
    }

    private fun loadSources() {
        viewModelScope.launch {
            when (val result = sourceRepository.getSources()) {
                is Result.Success -> {
                    _sourceNameMap.value = result.data.associate { it.id to it.name }
                }
                is Result.Error -> {
                    // Silently fail
                }
                else -> {}
            }
        }
    }

    private val _videos = MutableStateFlow<List<CachedVideo>>(emptyList())

    /** 服务端定义的视频组（顺序即服务端顺序） */
    private val _groups = MutableStateFlow<List<CachedVideoGroup>>(emptyList())
    val groups: StateFlow<List<CachedVideoGroup>> = _groups.asStateFlow()

    /** 当前选中的分组筛选 key：FILTER_ALL / FILTER_NONE / 视频组 ID */
    private val _selectedGroupKey = MutableStateFlow(FILTER_ALL)
    val selectedGroupKey: StateFlow<String> = _selectedGroupKey.asStateFlow()

    private val _sections = MutableStateFlow<List<CacheSection>>(emptyList())
    val sections: StateFlow<List<CacheSection>> = _sections.asStateFlow()

    private val _filters = MutableStateFlow<List<CacheGroupFilter>>(emptyList())
    val filters: StateFlow<List<CacheGroupFilter>> = _filters.asStateFlow()

    private val _hasGroups = MutableStateFlow(false)
    val hasGroups: StateFlow<Boolean> = _hasGroups.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // 滚动/焦点位置保存（导航到播放页后恢复）
    var savedScrollIndex: Int = 0
        private set
    var savedColumn: Int = 0
        private set

    fun saveScrollState(index: Int, column: Int = 0) {
        savedScrollIndex = index
        savedColumn = column
    }

    fun selectGroup(key: String) {
        if (_selectedGroupKey.value == key) return
        _selectedGroupKey.value = key
        savedScrollIndex = 0
        savedColumn = 0
        rebuildSections()
    }

    fun loadCachedVideos() {
        viewModelScope.launch {
            _isLoading.value = _videos.value.isEmpty()
            _errorMessage.value = null

            val videosDeferred = async { userDataRepository.getCachedVideos() }
            val groupsDeferred = async { userDataRepository.getCachedVideoGroups() }
            val videosResult = videosDeferred.await()
            val groupsResult = groupsDeferred.await()

            when (videosResult) {
                is Result.Success -> {
                    _videos.value = videosResult.data
                    when (groupsResult) {
                        is Result.Success -> _groups.value = groupsResult.data
                        // 分组接口失败不影响视频展示，沿用上一次的分组结果
                        else -> {}
                    }
                    rebuildSections()
                }
                is Result.Error -> {
                    _errorMessage.value = videosResult.exception.message
                }
                else -> {}
            }
            _isLoading.value = false
        }
    }

    /**
     * 依据服务端返回的分组规则重建分区列表与筛选项。
     *
     * 规则（全部来自服务端，客户端不自造）：
     * - 分组定义与顺序：`GET /api/cache/groups`
     * - 视频归属：`CachedVideo.groupId`（未分组为 null）
     * - 组内按 updatedAt 倒序；`groupId` 指向未返回的组（被删除/无权限）时按未分组处理
     */
    private fun rebuildSections() {
        val groups = _groups.value
        val sorted = _videos.value.sortedByDescending { it.updatedAt ?: "" }

        _hasGroups.value = groups.isNotEmpty()

        // 服务端没有分组配置：不显示分组，直接平铺
        if (groups.isEmpty()) {
            _selectedGroupKey.value = FILTER_ALL
            _filters.value = emptyList()
            _sections.value =
                if (sorted.isEmpty()) emptyList()
                else listOf(CacheSection(FILTER_ALL, "", sorted))
            return
        }

        val knownIds = groups.map { it.id }.toSet()

        fun groupIdOf(video: CachedVideo): String? =
            video.groupId?.takeIf { it.isNotBlank() && it in knownIds }

        val selected = _selectedGroupKey.value
        // 选中的组已不存在（被删除 / 权限变化）→ 回退到「全部」
        if (selected != FILTER_ALL && selected != FILTER_NONE && selected !in knownIds) {
            _selectedGroupKey.value = FILTER_ALL
        }

        val activeKey = _selectedGroupKey.value
        val sections = ArrayList<CacheSection>()

        when (activeKey) {
            FILTER_NONE -> {
                val ungrouped = sorted.filter { groupIdOf(it) == null }
                if (ungrouped.isNotEmpty()) {
                    sections += CacheSection(FILTER_NONE, UNGROUPED_TITLE, ungrouped)
                }
            }

            FILTER_ALL -> {
                groups.forEach { group ->
                    val videos = sorted.filter { groupIdOf(it) == group.id }
                    if (videos.isNotEmpty()) {
                        sections += CacheSection(group.id, group.name, videos)
                    }
                }
                val ungrouped = sorted.filter { groupIdOf(it) == null }
                if (ungrouped.isNotEmpty()) {
                    sections += CacheSection(FILTER_NONE, UNGROUPED_TITLE, ungrouped)
                }
            }

            else -> {
                val group = groups.firstOrNull { it.id == activeKey }
                if (group != null) {
                    val videos = sorted.filter { groupIdOf(it) == group.id }
                    if (videos.isNotEmpty()) {
                        sections += CacheSection(group.id, group.name, videos)
                    }
                }
            }
        }

        _sections.value = sections
        _filters.value = buildFilters(groups, sorted) { groupIdOf(it) }
    }

    private fun buildFilters(
        groups: List<CachedVideoGroup>,
        videos: List<CachedVideo>,
        groupIdOf: (CachedVideo) -> String?
    ): List<CacheGroupFilter> {
        val filters = ArrayList<CacheGroupFilter>(groups.size + 2)
        filters += CacheGroupFilter(FILTER_ALL, "全部", videos.size)
        groups.forEach { group ->
            filters += CacheGroupFilter(
                group.id,
                group.name,
                videos.count { groupIdOf(it) == group.id }
            )
        }
        filters += CacheGroupFilter(
            FILTER_NONE,
            UNGROUPED_TITLE,
            videos.count { groupIdOf(it) == null }
        )
        return filters
    }
}
