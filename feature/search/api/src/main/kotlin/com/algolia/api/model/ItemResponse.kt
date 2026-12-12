package com.algolia.api.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ItemResponse(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "parent_id") val parentId: Long? = null,
    @Json(name = "story_id") val storyId: Long? = null,
    @Json(name="author") val author: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "text") val text: String? = null,
    @Json(name = "created_at_i") val createdAtEpochSec: Long? = null,
    @Json(name = "children") val children: List<ItemResponse>? = null
)
