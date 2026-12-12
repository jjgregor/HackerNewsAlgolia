package com.algolia.api.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass


@JsonClass(generateAdapter = true)
data class SearchResponse(
    @Json(name = "hits")
    val hits: List<SearchHitDto>? = emptyList(),
    @Json(name = "page")
    val page: Int = 0,
    @Json(name = "nbPages")
    val nbPages: Int = 0
)

@JsonClass(generateAdapter = true)
data class SearchHitDto(
    @Json(name = "objectID")
    val objectId: String,
    @Json(name = "title")
    val title: String? = null,
    @Json(name = "author")
    val author: String? = null,
    @Json(name = "points")
    val points: Int? = null,
    @Json(name = "num_comments")
    val numComments: Int? = null,
    @Json(name = "created_at_i")
    val createdAtEpochSec: Long? = null,
)