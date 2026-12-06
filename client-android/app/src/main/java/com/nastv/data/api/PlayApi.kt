package com.nastv.data.api

import com.nastv.data.model.ApiResponse
import com.nastv.data.model.CacheStatusResponse
import com.nastv.data.model.VideoDetail
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = false)
data class ResolveResponse(val url: String)

/**
 * 服务端下载请求体（对应 POST /api/cache/start）
 * url：剧集播放地址（服务端会自行处理 share 页跳转与 master playlist）
 */
@JsonClass(generateAdapter = true)
data class StartServerCacheRequest(
    @Json(name = "sourceId")
    val sourceId: String,

    @Json(name = "videoId")
    val videoId: String,

    @Json(name = "episodeIndex")
    val episodeIndex: Int,

    @Json(name = "url")
    val url: String,

    @Json(name = "title")
    val title: String? = null,

    @Json(name = "episodeUrl")
    val episodeUrl: String? = null,

    @Json(name = "picUrl")
    val picUrl: String? = null
)

interface PlayApi {

    /**
     * GET /api/play/detail?sourceId=&id=
     * Get video detail with episodes.
     */
    @GET("api/play/detail")
    suspend fun getVideoDetail(
        @Query("sourceId") sourceId: String,
        @Query("id") videoId: String
    ): ApiResponse<VideoDetail>

    /**
     * GET /api/play/resolve?url=
     * Resolve playback URL to real m3u8 address.
     */
    @GET("api/play/resolve")
    suspend fun resolvePlayUrl(
        @Query("url") url: String
    ): ApiResponse<ResolveResponse>

    /**
     * GET /api/cache/status/:sourceId/:videoId
     * Get cache status for a video.
     */
    @GET("api/cache/status/{sourceId}/{videoId}")
    suspend fun getCacheStatus(
        @Path("sourceId") sourceId: String,
        @Path("videoId") videoId: String
    ): ApiResponse<CacheStatusResponse>

    /**
     * POST /api/cache/start
     * 服务端下载：让服务端自己抓取 m3u8 与 TS 分片完成缓存（auth required）。
     * 返回后需轮询 [getCacheStatus] 获取进度。
     */
    @POST("api/cache/start")
    suspend fun startServerCache(
        @Body request: StartServerCacheRequest
    ): ApiResponse<Map<String, Any?>>

    /**
     * GET /api/adblock/strings
     * 获取所有广告屏蔽字符串及其备注，用于播放页的广告分片过滤。
     */
    @GET("api/adblock/strings")
    suspend fun getAdBlockStrings(): AdBlockStringsResponse
}

data class AdBlockStringsResponse(
    @Json(name = "code")
    val code: Int = 0,

    @Json(name = "data")
    val data: List<AdBlockString>? = null,

    @Json(name = "message")
    val message: String? = null
) {
    val isSuccess: Boolean get() = code == 0
}

data class AdBlockString(
    @Json(name = "string")
    val string: String = "",

    @Json(name = "note")
    val note: String? = null
)
