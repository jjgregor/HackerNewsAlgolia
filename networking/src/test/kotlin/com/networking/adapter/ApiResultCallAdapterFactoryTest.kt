package com.networking.adapter

import com.networking.ApiResult
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.CallAdapter
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import java.io.IOException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import kotlin.coroutines.cancellation.CancellationException

class ApiResultCallAdapterFactoryTest {

    private val factory = ApiResultCallAdapterFactory.create()
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://hn.algolia.com/api/v1/")
        .addCallAdapterFactory(factory)
        .build()

    @Test
    fun `returns null for non-ApiResult return type`() {
        val callOfString = parameterizedType(Call::class.java, String::class.java)
        val adapter = factory.get(callOfString, emptyArray(), retrofit)
        assertNull(adapter)
    }

    @Test
    fun `returns adapter for Call of ApiResult`() {
        val adapter = adapterFor<String>(String::class.java)
        assertEquals(String::class.java, adapter.responseType())
    }

    @Test
    fun `enqueue wraps 200 response as ApiResult Success`() {
        val adapter = adapterFor<String>(String::class.java)
        val adaptedCall = adapter.adapt(FakeCall.success("hello"))

        val outcome = adaptedCall.awaitEnqueue()
        assertEquals(ApiResult.Success("hello"), outcome.response?.body())
        assertNull(outcome.failure)
    }

    @Test
    fun `enqueue wraps empty 204 Unit response as ApiResult Success Unit`() {
        val adapter = adapterFor<Unit>(Unit::class.java)
        val adaptedCall = adapter.adapt(FakeCall(onEnqueue = { call, cb ->
            cb.onResponse(call, Response.success<Unit>(204, null))
        }))

        val outcome = adaptedCall.awaitEnqueue()
        assertEquals(ApiResult.Success(Unit), outcome.response?.body())
        assertNull(outcome.failure)
    }

    @Test
    fun `enqueue wraps HTTP error response as ApiResult HttpError`() {
        val adapter = adapterFor<String>(String::class.java)
        val errorBody = """{"error":"not found"}""".toResponseBody("application/json".toMediaType())
        val adaptedCall = adapter.adapt(FakeCall.httpError(404, errorBody))

        val outcome = adaptedCall.awaitEnqueue()
        val result = outcome.response?.body()
        assertTrue(result is ApiResult.HttpError)
        result as ApiResult.HttpError
        assertEquals(404, result.code)
        assertEquals("""{"error":"not found"}""", result.errorBody)
        assertNull(outcome.failure)
    }

    @Test
    fun `enqueue wraps IOException as ApiResult NetworkError`() {
        val adapter = adapterFor<String>(String::class.java)
        val ioException = IOException("timeout")
        val adaptedCall = adapter.adapt(FakeCall.failure(ioException))

        val outcome = adaptedCall.awaitEnqueue()
        val result = outcome.response?.body()
        assertTrue(result is ApiResult.NetworkError)
        assertSame(ioException, (result as ApiResult.NetworkError).exception)
        assertNull(outcome.failure)
    }

    @Test
    fun `enqueue wraps non-IO Throwable as ApiResult UnexpectedError`() {
        val adapter = adapterFor<String>(String::class.java)
        val parseError = IllegalArgumentException("bad json")
        val adaptedCall = adapter.adapt(FakeCall.failure(parseError))

        val outcome = adaptedCall.awaitEnqueue()
        val result = outcome.response?.body()
        assertTrue(result is ApiResult.UnexpectedError)
        assertSame(parseError, (result as ApiResult.UnexpectedError).throwable)
        assertNull(outcome.failure)
    }

    @Test
    fun `enqueue propagates failure when call is canceled`() {
        val adapter = adapterFor<String>(String::class.java)
        val canceledError = IOException("Canceled")
        val adaptedCall = adapter.adapt(FakeCall.failure(canceledError, canceled = true))

        val outcome = adaptedCall.awaitEnqueue()
        assertNull(outcome.response)
        assertSame(canceledError, outcome.failure)
    }

    @Test
    fun `enqueue propagates CancellationException without wrapping`() {
        val adapter = adapterFor<String>(String::class.java)
        val cancellation = CancellationException("cancelled")
        val adaptedCall = adapter.adapt(FakeCall.failure(cancellation))

        val outcome = adaptedCall.awaitEnqueue()
        assertNull(outcome.response)
        assertSame(cancellation, outcome.failure)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> adapterFor(successType: Type): CallAdapter<T, Call<ApiResult<T>>> {
        val apiResultType = parameterizedType(ApiResult::class.java, successType)
        val callType = parameterizedType(Call::class.java, apiResultType)
        val adapter = factory.get(callType, emptyArray(), retrofit)
        assertNotNull(adapter)
        return adapter as CallAdapter<T, Call<ApiResult<T>>>
    }

    private fun parameterizedType(raw: Class<*>, vararg args: Type): ParameterizedType =
        object : ParameterizedType {
            override fun getActualTypeArguments(): Array<out Type> = args
            override fun getRawType(): Type = raw
            override fun getOwnerType(): Type? = null
        }

    private data class EnqueueOutcome<T>(
        val response: Response<ApiResult<T>>? = null,
        val failure: Throwable? = null,
    )

    private fun <T> Call<ApiResult<T>>.awaitEnqueue(): EnqueueOutcome<T> {
        var outcome: EnqueueOutcome<T>? = null
        enqueue(object : Callback<ApiResult<T>> {
            override fun onResponse(call: Call<ApiResult<T>>, response: Response<ApiResult<T>>) {
                outcome = EnqueueOutcome(response = response)
            }

            override fun onFailure(call: Call<ApiResult<T>>, t: Throwable) {
                outcome = EnqueueOutcome(failure = t)
            }
        })
        return checkNotNull(outcome)
    }

    private class FakeCall<T>(
        private val canceled: Boolean = false,
        private val onEnqueue: (Call<T>, Callback<T>) -> Unit,
    ) : Call<T> {
        override fun enqueue(callback: Callback<T>) = onEnqueue(this, callback)
        override fun execute(): Response<T> = throw UnsupportedOperationException()
        override fun isExecuted(): Boolean = false
        override fun cancel() = Unit
        override fun isCanceled(): Boolean = canceled
        override fun clone(): Call<T> = this
        override fun request(): Request = Request.Builder().url("https://hn.algolia.com/api/v1/").build()
        override fun timeout(): Timeout = Timeout.NONE

        companion object {
            fun <T> success(body: T): FakeCall<T> = FakeCall { call, cb ->
                cb.onResponse(call, Response.success(body))
            }

            fun <T> httpError(code: Int, body: okhttp3.ResponseBody): FakeCall<T> = FakeCall { call, cb ->
                cb.onResponse(call, Response.error(code, body))
            }

            fun <T> failure(throwable: Throwable, canceled: Boolean = false): FakeCall<T> =
                FakeCall(canceled = canceled) { call, cb ->
                    cb.onFailure(call, throwable)
                }
        }
    }
}
