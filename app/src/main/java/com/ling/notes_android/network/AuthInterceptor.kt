package com.ling.notes_android.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp application interceptor that attaches "Authorization: Bearer <token>" whenever the
 * [TokenProvider] hands out a non-blank token. Without a token the request is passed through
 * untouched; with a token any stale Authorization header is replaced by the current one.
 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenProvider.token()?.trim()
        val request = if (token.isNullOrEmpty()) {
            original
        } else {
            original.newBuilder()
                .header(HEADER_AUTHORIZATION, BEARER_PREFIX + token)
                .build()
        }
        return chain.proceed(request)
    }

    companion object {
        const val HEADER_AUTHORIZATION = "Authorization"
        const val BEARER_PREFIX = "Bearer "
    }
}
