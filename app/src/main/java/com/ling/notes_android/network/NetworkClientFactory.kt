package com.ling.notes_android.network

import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Builds the real networking stack used by the sync module: OkHttp (timeouts, optional logging,
 * bearer-token interceptor) + Retrofit + Gson converter. Everything is wired even while sync is
 * unconfigured; no request is issued until SyncManager.syncNow() runs with configured = true.
 */
object NetworkClientFactory {
    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 30L
    const val WRITE_TIMEOUT_SECONDS = 30L

    /** Creates the OkHttp client shared by sync requests. */
    fun createOkHttpClient(
        tokenProvider: TokenProvider,
        enableLogging: Boolean = false,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        if (enableLogging) {
            // BASIC logging only: request line/status, never note bodies or the bearer token.
            // Added before AuthInterceptor so headers injected later are not logged either.
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }
        builder.addInterceptor(AuthInterceptor(tokenProvider))
        return builder.build()
    }

    /** Creates a Retrofit instance whose base URL is guaranteed to end with "/". */
    fun createRetrofit(
        baseUrl: String,
        tokenProvider: TokenProvider,
        enableLogging: Boolean = false,
    ): Retrofit {
        val client = createOkHttpClient(tokenProvider, enableLogging)
        return Retrofit.Builder()
            .baseUrl(normalizeBaseUrl(baseUrl))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().create()))
            .build()
    }

    /**
     * Creates the [SyncApi] Retrofit service for [baseUrl]. A missing trailing slash is added so
     * relative paths such as "api/v1/notes" resolve consistently.
     */
    fun createSyncApi(
        baseUrl: String,
        tokenProvider: TokenProvider,
        enableLogging: Boolean = false,
    ): SyncApi = createRetrofit(baseUrl, tokenProvider, enableLogging).create(SyncApi::class.java)

    /** Trims whitespace and appends the trailing slash Retrofit requires. */
    fun normalizeBaseUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim()
        require(trimmed.isNotEmpty()) { "Sync base URL must not be blank" }
        return if (trimmed.endsWith("/")) trimmed else trimmed + "/"
    }
}
