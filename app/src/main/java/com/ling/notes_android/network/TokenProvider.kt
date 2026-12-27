package com.ling.notes_android.network

/**
 * Supplies the current bearer token for outgoing sync requests. It is queried lazily for every
 * request, so binding it to AuthRepository.session.value?.token always uses the latest session.
 */
fun interface TokenProvider {
    fun token(): String?
}
