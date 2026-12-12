package com.algolia.api

import com.algolia.api.model.ItemResponse
import com.algolia.api.model.SearchResponse
import com.networking.ApiResult
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AlgoliaService {

    @GET("search")
    suspend fun getFrontPage(
        @Query("tags") tags: String = "front_page",
        @Query("hitsPerPage") hitsPerPage: Int = 20,
    ): ApiResult<SearchResponse>

    @GET("items/{id}")
    suspend fun getThread(
        @Path("id") threadId: Long,
    ): ApiResult<ItemResponse>
}
