package com.nastv.data.repository

import com.nastv.data.api.PlayApi
import com.nastv.data.api.StartServerCacheRequest
import com.nastv.data.model.CacheStatusResponse
import com.nastv.data.model.VideoDetail
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayRepository @Inject constructor(
    private val playApi: PlayApi
) {

    suspend fun getVideoDetail(sourceId: String, videoId: String): Result<VideoDetail> {
        return safeApiCall {
            val response = playApi.getVideoDetail(sourceId, videoId)
            if (response.isSuccess && response.data != null) {
                response.data
            } else {
                throw ApiException(response.message ?: "Failed to get video detail")
            }
        }
    }

    suspend fun resolvePlayUrl(url: String): Result<String> {
        return safeApiCall {
            val response = playApi.resolvePlayUrl(url)
            if (response.isSuccess && response.data != null) {
                response.data.url
            } else {
                throw ApiException(response.message ?: "Failed to resolve play url")
            }
        }
    }

    suspend fun getCacheStatus(sourceId: String, videoId: String): Result<CacheStatusResponse> {
        return safeApiCall {
            val response = playApi.getCacheStatus(sourceId, videoId)
            if (response.isSuccess && response.data != null) {
                response.data
            } else {
                throw ApiException(response.message ?: "Failed to get cache status")
            }
        }
    }

    /**
     * 服务端下载：请求服务端自行抓取并缓存某一集。
     * 服务端在后台下载，进度需要用 [getCacheStatus] 轮询。
     */
    suspend fun startServerCache(
        sourceId: String,
        videoId: String,
        episodeIndex: Int,
        url: String,
        title: String? = null,
        episodeUrl: String? = null,
        picUrl: String? = null
    ): Result<Unit> {
        return safeApiCall {
            val response = playApi.startServerCache(
                StartServerCacheRequest(
                    sourceId = sourceId,
                    videoId = videoId,
                    episodeIndex = episodeIndex,
                    url = url,
                    title = title,
                    episodeUrl = episodeUrl ?: url,
                    picUrl = picUrl
                )
            )
            if (response.isSuccess) {
                Unit
            } else {
                throw ApiException(response.message ?: "Failed to start server cache")
            }
        }
    }

    suspend fun getAdBlockStrings(): Result<List<String>> {
        return safeApiCall {
            val response = playApi.getAdBlockStrings()
            if (response.isSuccess && response.data != null) {
                response.data.map { it.string }
            } else {
                throw ApiException(response.message ?: "Failed to get ad block strings")
            }
        }
    }
}
