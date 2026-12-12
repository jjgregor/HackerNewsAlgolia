package com.networking.adapter

import com.networking.ApiResult
import com.squareup.moshi.JsonEncodingException
import okhttp3.Request
import okio.Timeout
import retrofit2.Call
import retrofit2.CallAdapter
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import java.io.IOException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import kotlin.coroutines.cancellation.CancellationException

class ApiResultCallAdapterFactory private constructor() : CallAdapter.Factory() {

    override fun get(
        returnType: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): CallAdapter<*, *>? {
        if (getRawType(returnType) != Call::class.java) return null
        if (returnType !is ParameterizedType) return null

        val callInnerType = getParameterUpperBound(0, returnType)
        if (getRawType(callInnerType) != ApiResult::class.java) return null
        check(callInnerType is ParameterizedType) {
            "ApiResult return type must be parameterized as ApiResult<Foo> or ApiResult<out Foo>"
        }

        val successType = getParameterUpperBound(0, callInnerType)
        return ApiResultCallAdapter<Any>(successType)
    }

    companion object {
        fun create(): ApiResultCallAdapterFactory = ApiResultCallAdapterFactory()
    }
}

private class ApiResultCallAdapter<T>(
    private val successType: Type,
) : CallAdapter<T, Call<ApiResult<T>>> {

    override fun responseType(): Type = successType

    override fun adapt(call: Call<T>): Call<ApiResult<T>> = ApiResultCall(call, successType)
}

private class ApiResultCall<T>(
    private val delegate: Call<T>,
    private val successType: Type,
) : Call<ApiResult<T>> {

    override fun enqueue(callback: Callback<ApiResult<T>>) {
        delegate.enqueue(object : Callback<T> {
            override fun onResponse(call: Call<T>, response: Response<T>) {
                val result = response.toApiResult(successType)
                callback.onResponse(this@ApiResultCall, Response.success(result))
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                if (call.isCanceled || t is CancellationException) {
                    callback.onFailure(this@ApiResultCall, t)
                    return
                }
                val result: ApiResult<T> = when (t) {
                    is JsonEncodingException -> ApiResult.UnexpectedError(t)
                    is IOException -> ApiResult.NetworkError(t)
                    else -> ApiResult.UnexpectedError(t)
                }
                callback.onResponse(this@ApiResultCall, Response.success(result))
            }
        })
    }

    override fun execute(): Response<ApiResult<T>> {
        val result: ApiResult<T> = try {
            delegate.execute().toApiResult(successType)
        } catch (e: CancellationException) {
            throw e
        } catch (e: JsonEncodingException) {
            if (delegate.isCanceled) throw e
            ApiResult.UnexpectedError(e)
        } catch (e: IOException) {
            if (delegate.isCanceled) throw e
            ApiResult.NetworkError(e)
        } catch (t: Throwable) {
            if (delegate.isCanceled) throw t
            ApiResult.UnexpectedError(t)
        }
        return Response.success(result)
    }

    override fun clone(): Call<ApiResult<T>> = ApiResultCall(delegate.clone(), successType)

    override fun isExecuted(): Boolean = delegate.isExecuted

    override fun cancel() = delegate.cancel()

    override fun isCanceled(): Boolean = delegate.isCanceled

    override fun request(): Request = delegate.request()

    override fun timeout(): Timeout = delegate.timeout()
}

private fun <T> Response<T>.toApiResult(successType: Type): ApiResult<T> {
    if (isSuccessful) {
        val body = body()
        return when {
            body != null -> ApiResult.Success(body)
            successType == Unit::class.java -> {
                @Suppress("UNCHECKED_CAST")
                ApiResult.Success(Unit as T)
            }
            else -> ApiResult.UnexpectedError(
                IllegalStateException("Response body was null for HTTP ${code()}"),
            )
        }
    }

    val errorBodyString = try {
        errorBody()?.string()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        null
    }

    return ApiResult.HttpError(
        code = code(),
        message = message().takeIf { it.isNotBlank() },
        errorBody = errorBodyString,
    )
}
