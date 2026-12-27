package com.ling.notes_android.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import kotlin.coroutines.Continuation

/** Confirms the Retrofit contract that SyncManager depends on, without issuing any request. */
class SyncApiContractTest {
    private fun method(name: String) = SyncApi::class.java.declaredMethods.single { it.name == name }

    private fun assertSuspend(method: java.lang.reflect.Method) {
        assertTrue(
            "expected a Continuation parameter (suspend function) on " + method.name,
            method.parameterTypes.any { Continuation::class.java.isAssignableFrom(it) },
        )
    }

    @Test
    fun `sync api is a retrofit interface`() {
        assertTrue(SyncApi::class.java.isInterface)
    }

    @Test
    fun `getNotes is a suspend GET of api v1 notes`() {
        val method = method("getNotes")
        assertEquals("api/v1/notes", requireNotNull(method.getAnnotation(GET::class.java)) { "missing @GET" }.value)
        assertSuspend(method)
    }

    @Test
    fun `getNote is a suspend GET of api v1 notes id`() {
        val method = method("getNote")
        assertEquals("api/v1/notes/{id}", requireNotNull(method.getAnnotation(GET::class.java)) { "missing @GET" }.value)
        assertEquals("id", method.parameterAnnotations.flatten().filterIsInstance<Path>().single().value)
        assertSuspend(method)
    }

    @Test
    fun `putNote is a suspend PUT of api v1 notes id with path and body`() {
        val method = method("putNote")
        assertEquals("api/v1/notes/{id}", requireNotNull(method.getAnnotation(PUT::class.java)) { "missing @PUT" }.value)
        val annotations = method.parameterAnnotations.flatten()
        assertEquals("id", annotations.filterIsInstance<Path>().single().value)
        assertTrue("expected a @Body parameter", annotations.any { it is Body })
        assertSuspend(method)
    }

    @Test
    fun `deleteNote is a suspend DELETE of api v1 notes id`() {
        val method = method("deleteNote")
        assertEquals("api/v1/notes/{id}", requireNotNull(method.getAnnotation(DELETE::class.java)) { "missing @DELETE" }.value)
        assertEquals("id", method.parameterAnnotations.flatten().filterIsInstance<Path>().single().value)
        assertSuspend(method)
    }
}
