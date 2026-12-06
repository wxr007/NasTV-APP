package com.nastv.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * 视频组（服务端定义的分组规则）
 * 对应 GET /api/cache/groups 的响应项。
 *
 * 服务端行为：
 * - 管理员 / 未登录：返回全部视频组
 * - 普通用户：只返回其可访问组，未配置访问组时返回空数组
 *
 * 客户端不做任何本地分组推断，只按返回顺序渲染。
 */
@JsonClass(generateAdapter = true)
data class CachedVideoGroup(
    @Json(name = "id")
    val id: String,

    @Json(name = "name")
    val name: String
)
