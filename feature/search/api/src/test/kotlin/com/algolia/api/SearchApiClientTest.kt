package com.algolia.api

import com.algolia.api.model.SearchHitDto
import com.algolia.api.model.SearchResponse
import com.networking.ApiResult
import com.networking.adapter.ApiResultCallAdapterFactory
import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException

class SearchApiClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var client: SearchApiClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val moshi = Moshi.Builder().build()
        val service = Retrofit.Builder()
            .baseUrl(mockWebServer.url("/"))
            .addCallAdapterFactory(ApiResultCallAdapterFactory.create())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AlgoliaService::class.java)

        client = SearchApiClientImpl(service)
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `getFrontPage parses sample json and sends default query params`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(loadJson("front_page_response.json")),
        )

        val result = client.getFrontPage()

        val request = mockWebServer.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/search?tags=front_page&hitsPerPage=20", request.path)

        assertTrue(result is ApiResult.Success)
        val body = (result as ApiResult.Success).data
        assertEquals(0, body.page)
        assertEquals(15, body.nbPages)
        assertEquals(2, body.hits?.size)

        val firstHit = body.hits!![0]
        assertEquals("42000001", firstHit.objectId)
        assertEquals("Show HN: Hacker News Algolia Client in Jetpack Compose", firstHit.title)
        assertEquals("pg", firstHit.author)
        assertEquals(342, firstHit.points)
        assertEquals(128, firstHit.numComments)
        assertEquals(1733990400L, firstHit.createdAtEpochSec)
    }

    @Test
    fun `getFrontPage forwards custom tags and hitsPerPage`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(loadJson("front_page_response.json")),
        )

        val result = client.getFrontPage(tags = "ask_hn", hitsPerPage = 10)

        val request = mockWebServer.takeRequest()
        assertEquals("/search?tags=ask_hn&hitsPerPage=10", request.path)
        assertTrue(result is ApiResult.Success)
    }

    @Test
    fun `getThread parses nested children from sample json`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(loadJson("thread_response.json")),
        )

        val result = client.getThread(threadId = 42000001L)

        val request = mockWebServer.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/items/42000001", request.path)

        assertTrue(result is ApiResult.Success)
        val thread = (result as ApiResult.Success).data
        assertEquals(42000001L, thread.id)
        assertEquals("pg", thread.author)
        assertEquals("Show HN: Hacker News Algolia Client in Jetpack Compose", thread.title)
        assertEquals(1, thread.children?.size)

        val firstComment = thread.children!![0]
        assertEquals(42000010L, firstComment.id)
        assertEquals("commenter1", firstComment.author)
        assertEquals("Clean multi-module structure!", firstComment.text)
        assertEquals(1, firstComment.children?.size)
        assertEquals("Thanks!", firstComment.children!![0].text)
    }

    @Test
    fun `getFrontPage returns HttpError on non-2xx response`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("""{"message":"Internal Server Error"}"""),
        )

        val result = client.getFrontPage()

        assertTrue(result is ApiResult.HttpError)
        val error = result as ApiResult.HttpError
        assertEquals(500, error.code)
        assertEquals("""{"message":"Internal Server Error"}""", error.errorBody)
    }

    @Test
    fun `getThread returns UnexpectedError on malformed json`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("{ invalid json"),
        )

        val result = client.getThread(threadId = 42000001L)

        assertTrue(result is ApiResult.UnexpectedError)
    }

    @Test
    fun `getFrontPage returns NetworkError when connection drops`() = runTest {
        mockWebServer.enqueue(
            MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START),
        )

        val result = client.getFrontPage()

        assertTrue(result is ApiResult.NetworkError)
    }

    @Test
    fun `SearchApiClientImpl delegates to mock AlgoliaService and preserves results`() = runTest {
        val expectedResponse = SearchResponse(
            hits = listOf(SearchHitDto(objectId = "123", title = "Mock Story")),
            page = 1,
            nbPages = 3,
        )
        val expectedError = ApiResult.NetworkError(IOException("offline"))
        val fakeService = FakeAlgoliaService(
            frontPageResult = ApiResult.Success(expectedResponse),
            threadResult = expectedError,
        )
        val unitClient = SearchApiClientImpl(fakeService)

        val frontPageResult = unitClient.getFrontPage(tags = "show_hn", hitsPerPage = 5)
        val threadResult = unitClient.getThread(threadId = 99L)

        assertEquals("show_hn", fakeService.lastTags)
        assertEquals(5, fakeService.lastHitsPerPage)
        assertEquals(ApiResult.Success(expectedResponse), frontPageResult)

        assertEquals(99L, fakeService.lastThreadId)
        assertEquals(expectedError, threadResult)
    }

    private fun loadJson(fileName: String): String {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream(fileName)) {
            "Missing test resource: $fileName"
        }
        return stream.bufferedReader().use { it.readText() }
    }
}
