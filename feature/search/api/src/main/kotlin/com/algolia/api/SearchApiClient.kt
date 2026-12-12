package com.algolia.api

import com.algolia.api.model.ItemResponse
import com.algolia.api.model.SearchResponse
import com.networking.ApiResult
import javax.inject.Inject

interface SearchApiClient {
    suspend fun getFrontPage(
        tags: String = "front_page",
        hitsPerPage: Int = 20,
    ): ApiResult<SearchResponse>

    suspend fun getThread(threadId: Long): ApiResult<ItemResponse>
}

class SearchApiClientImpl @Inject constructor(
    private val service: AlgoliaService,
) : SearchApiClient {

    override suspend fun getFrontPage(
        tags: String,
        hitsPerPage: Int,
    ): ApiResult<SearchResponse> {
        return service.getFrontPage(
            tags = tags,
            hitsPerPage = hitsPerPage,
        )
    }

    override suspend fun getThread(threadId: Long): ApiResult<ItemResponse> {
        return service.getThread(threadId = threadId)
    }
}
