package com.networking

import java.io.IOException

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    sealed interface Error : ApiResult<Nothing>

    data class HttpError(
        val code: Int,
        val message: String?,
        val errorBody: String? = null,
    ) : Error

    data class NetworkError(
        val exception: IOException,
    ) : Error

    data class UnexpectedError(
        val throwable: Throwable,
    ) : Error
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Error -> this
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.data
