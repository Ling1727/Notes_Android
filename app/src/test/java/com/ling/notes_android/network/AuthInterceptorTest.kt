package com.ling.notes_android.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInterceptorTest {
    private val baseUrl = "https://api.moji-notes.example/api/v1/notes"

    /**
     * Runs the real OkHttp interceptor chain with [AuthInterceptor] first and a terminal
     * interceptor that answers locally, so no socket or DNS lookup is ever involved. Returns the
     * request that reached the terminal interceptor.
     */
    private fun capturedRequest(
        tokenProvider: TokenProvider,
        request: Request = Request.Builder().url(baseUrl).build(),
    ): Request {
        var captured: Request? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor { chain ->
                val outgoing = chain.request()
                captured = outgoing
                Response.Builder()
                    .request(outgoing)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("[]".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        client.newCall(request).execute().use { response ->
            assertEquals(200, response.code)
            assertTrue(response.isSuccessful)
        }
        return requireNotNull(captured) { "terminal interceptor was not reached" }
    }

    @Test
    fun `adds a bearer authorization header when a token is available`() {
        val request = capturedRequest(TokenProvider { "token-abc" })

        assertEquals("Bearer token-abc", request.header("Authorization"))
        assertEquals(listOf("Bearer token-abc"), request.headers("Authorization"))
        assertEquals("GET", request.method)
        assertEquals(baseUrl, request.url.toString())
    }

    @Test
    fun `trims whitespace around the token`() {
        val request = capturedRequest(TokenProvider { "  token-abc \t" })
        assertEquals("Bearer token-abc", request.header("Authorization"))
    }

    @Test
    fun `leaves the request untouched when the token is null or blank`() {
        assertNull(capturedRequest(TokenProvider { null }).header("Authorization"))
        assertNull(capturedRequest(TokenProvider { "" }).header("Authorization"))
        assertNull(capturedRequest(TokenProvider { "   " }).header("Authorization"))
        assertNull(capturedRequest(TokenProvider { "\t\n" }).header("Authorization"))
    }

    @Test
    fun `overrides a stale authorization header with the current token`() {
        val stale = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer stale-token")
            .build()

        val request = capturedRequest(TokenProvider { "fresh-token" }, stale)

        assertEquals("Bearer fresh-token", request.header("Authorization"))
        assertEquals(1, request.headers("Authorization").size)
    }

    @Test
    fun `passes through the existing authorization header when there is no token`() {
        val original = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer externally-managed")
            .build()

        val request = capturedRequest(TokenProvider { null }, original)

        assertEquals("Bearer externally-managed", request.header("Authorization"))
    }

    @Test
    fun `preserves other headers method url and body`() {
        val original = Request.Builder()
            .url(baseUrl)
            .header("Accept", "application/json")
            .header("X-Client", "moji-android")
            .post("{\"id\":\"n1\"}".toRequestBody("application/json".toMediaType()))
            .build()

        val request = capturedRequest(TokenProvider { "t" }, original)

        assertEquals("Bearer t", request.header("Authorization"))
        assertEquals("application/json", request.header("Accept"))
        assertEquals("moji-android", request.header("X-Client"))
        assertEquals("POST", request.method)
        assertEquals(baseUrl, request.url.toString())
        val body = Buffer().also { buffer -> request.body!!.writeTo(buffer) }.readUtf8()
        assertEquals("{\"id\":\"n1\"}", body)
    }

    @Test
    fun `reads the token lazily for every request`() {
        var currentToken: String? = "first-token"
        val provider = TokenProvider { currentToken }

        assertEquals("Bearer first-token", capturedRequest(provider).header("Authorization"))
        currentToken = "second-token"
        assertEquals("Bearer second-token", capturedRequest(provider).header("Authorization"))
        currentToken = null
        assertNull(capturedRequest(provider).header("Authorization"))
        currentToken = "third-token"
        assertEquals("Bearer third-token", capturedRequest(provider).header("Authorization"))
    }

    @Test
    fun `invokes the token provider exactly once per request`() {
        var calls = 0
        val provider = TokenProvider {
            calls += 1
            "token-" + calls
        }

        val request = capturedRequest(provider)

        assertEquals(1, calls)
        assertEquals("Bearer token-1", request.header("Authorization"))
    }

    @Test
    fun `interceptor constants match the contract`() {
        assertEquals("Authorization", AuthInterceptor.HEADER_AUTHORIZATION)
        assertEquals("Bearer ", AuthInterceptor.BEARER_PREFIX)
    }
}
