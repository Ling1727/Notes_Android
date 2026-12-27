package com.ling.notes_android.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkClientFactoryTest {
    private val provider = TokenProvider { "token-1" }

    @Test
    fun `createSyncApi builds a retrofit service from a base url without a trailing slash`() {
        val retrofit = NetworkClientFactory.createRetrofit("https://api.moji-notes.example", provider)
        assertEquals("https://api.moji-notes.example/", retrofit.baseUrl().toString())

        assertNotNull(NetworkClientFactory.createSyncApi("https://api.moji-notes.example", provider))
        assertNotNull(NetworkClientFactory.createSyncApi("https://api.moji-notes.example/", provider, enableLogging = true))
    }

    @Test
    fun `normalizeBaseUrl trims whitespace and keeps a single trailing slash`() {
        assertEquals(
            "https://api.moji-notes.example/",
            NetworkClientFactory.normalizeBaseUrl("https://api.moji-notes.example"),
        )
        assertEquals(
            "https://api.moji-notes.example/",
            NetworkClientFactory.normalizeBaseUrl("  https://api.moji-notes.example/  "),
        )
        assertEquals(
            "https://api.moji-notes.example/sync/",
            NetworkClientFactory.normalizeBaseUrl("https://api.moji-notes.example/sync"),
        )
        assertEquals(
            "https://api.moji-notes.example/sync/",
            NetworkClientFactory.normalizeBaseUrl("https://api.moji-notes.example/sync/"),
        )
    }

    @Test
    fun `blank base urls are rejected`() {
        for (blank in listOf("", "   ", "\t\n")) {
            val error = runCatching { NetworkClientFactory.createSyncApi(blank, provider) }.exceptionOrNull()
            assertTrue(
                "expected IllegalArgumentException for [" + blank + "] but was " + error,
                error is IllegalArgumentException,
            )
        }
    }

    @Test
    fun `ok http client configures timeouts and the auth interceptor`() {
        val client: OkHttpClient = NetworkClientFactory.createOkHttpClient(provider, enableLogging = false)

        assertEquals(15_000, client.connectTimeoutMillis)
        assertEquals(30_000, client.readTimeoutMillis)
        assertEquals(30_000, client.writeTimeoutMillis)
        assertTrue(client.retryOnConnectionFailure)
        assertEquals(1, client.interceptors.size)
        assertTrue(client.interceptors.single() is AuthInterceptor)
    }

    @Test
    fun `logging interceptor is added only when requested and sits before auth`() {
        val enabled = NetworkClientFactory.createOkHttpClient(provider, enableLogging = true)
        val loggingIndex = enabled.interceptors.indexOfFirst { it is HttpLoggingInterceptor }
        val authIndex = enabled.interceptors.indexOfFirst { it is AuthInterceptor }

        assertEquals(2, enabled.interceptors.size)
        assertTrue(loggingIndex >= 0)
        assertTrue(authIndex > loggingIndex)
        assertEquals(
            HttpLoggingInterceptor.Level.BASIC,
            (enabled.interceptors[loggingIndex] as HttpLoggingInterceptor).level,
        )

        val disabled = NetworkClientFactory.createOkHttpClient(provider, enableLogging = false)
        assertFalse(disabled.interceptors.any { it is HttpLoggingInterceptor })
    }
}
