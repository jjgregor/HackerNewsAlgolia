package com.algolia.api

import com.algolia.api.model.ItemResponse
import com.algolia.api.model.SearchResponse
import com.networking.ApiResult

class FakeAlgoliaService(
    var frontPageResult: ApiResult<SearchResponse> = ApiResult.Success(SearchResponse()),
    var threadResult: ApiResult<ItemResponse> = ApiResult.Success(ItemResponse()),
) : AlgoliaService {

    var lastTags: String? = null
        private set
    var lastHitsPerPage: Int? = null
        private set
    var lastThreadId: Long? = null
        private set

    override suspend fun getFrontPage(
        tags: String,
        hitsPerPage: Int,
    ): ApiResult<SearchResponse> {
        lastTags = tags
        lastHitsPerPage = hitsPerPage
        return frontPageResult
    }

    override suspend fun getThread(threadId: Long): ApiResult<ItemResponse> {
        lastThreadId = threadId
        return threadResult
    }
}
