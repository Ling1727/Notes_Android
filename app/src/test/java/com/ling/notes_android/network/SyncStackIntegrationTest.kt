package com.ling.notes_android.network

import com.google.gson.Gson
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Exercises the real networking stack end to end without leaving the JVM:
 * SyncManager -> Retrofit SyncApi (annotations + Gson converter) -> OkHttp client built by
 * NetworkClientFactory (AuthInterceptor) -> a terminal interceptor that answers locally.
 * No DNS lookup, socket or external host is ever touched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncStackIntegrationTest {
    private val gson = Gson()

    private fun note(
        id: String,
        updatedAt: Long,
        title: String = "Title " + id,
        content: String = "content-" + id,
        createdAt: Long = updatedAt,
    ): Note = Note(id = id, title = title, content = content, createdAt = createdAt, updatedAt = updatedAt)

    @Test
    fun `sync runs through retrofit gson and okhttp with the bearer token attached`() = runTest {
        val localOnly = note("local-1", 100L, content = "本地独有正文\n---\n保留")
        val localNewer = note("shared-local-newer", 300L, content = "本地较新")
        val remoteOldCopy = note("shared-local-newer", 200L, content = "远端较旧")
        val remoteOnly = note("remote-1", 250L, content = "远端独有正文")
        val remoteNewer = note("shared-remote-newer", 500L, content = "远端较新")
        val localOlder = note("shared-remote-newer", 400L, content = "本地较旧")

        // Server-side state: note id -> JSON body that GET returns.
        val serverNotes = LinkedHashMap<String, String>()
        listOf(remoteOldCopy, remoteOnly, remoteNewer).forEach { serverNotes[it.id] = gson.toJson(it.toDto()) }

        val seenAuthorization = mutableListOf<String?>()
        val seenRequests = mutableListOf<String>()
        val putBodies = mutableListOf<NoteDto>()

        val terminal = Interceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            seenRequests += request.method + " " + path
            seenAuthorization += request.header("Authorization")

            val responseJson: String = when {
                request.method == "GET" && path == "/api/v1/notes" ->
                    "[" + serverNotes.values.joinToString(",") + "]"

                request.method == "PUT" && path.startsWith("/api/v1/notes/") -> {
                    val rawBody = request.body?.let { body ->
                        Buffer().also { buffer -> body.writeTo(buffer) }.readUtf8()
                    } ?: ""
                    val dto = gson.fromJson(rawBody, NoteDto::class.java)
                    val id = path.substringAfterLast('/')
                    assertEquals("path id and body id must match", id, dto.id)
                    putBodies += dto
                    serverNotes[id] = rawBody
                    rawBody
                }

                else -> throw AssertionError("Unexpected request: " + request.method + " " + path)
            }

            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(responseJson.toResponseBody("application/json".toMediaType()))
                .build()
        }

        // Real client from the factory (AuthInterceptor already installed), then the terminal
        // interceptor appended after it so it observes the Authorization header that was added.
        val client: OkHttpClient = NetworkClientFactory
            .createOkHttpClient(TokenProvider { "test-token-123" }, enableLogging = false)
            .newBuilder()
            .addInterceptor(terminal)
            .build()

        val api: SyncApi = Retrofit.Builder()
            .baseUrl("https://api.moji-notes.example/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SyncApi::class.java)

        val repository = FakeNoteRepository(listOf(localOnly, localNewer, localOlder))
        val sync = SyncManager(
            api = api,
            noteRepository = repository,
            configured = true,
            clock = { 7_777L },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        val result = sync.syncNow()

        assertTrue("expected Success but was " + result, result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(2, success.uploaded) // local-1 and shared-local-newer
        assertEquals(2, success.downloaded) // remote-1 and shared-remote-newer
        assertEquals(7_777L, success.syncedAt)

        // Retrofit really issued 1 GET and 2 PUTs through OkHttp.
        assertEquals(
            listOf("GET /api/v1/notes", "PUT /api/v1/notes/shared-local-newer", "PUT /api/v1/notes/local-1"),
            seenRequests,
        )
        // AuthInterceptor attached the bearer token to every request.
        assertEquals(3, seenAuthorization.size)
        assertTrue(seenAuthorization.all { it == "Bearer test-token-123" })

        // Gson serialized the local domain notes into the PUT bodies.
        assertEquals(setOf("local-1", "shared-local-newer"), putBodies.map { it.id }.toSet())
        val uploadedLocalOnly = putBodies.first { it.id == "local-1" }
        assertEquals(localOnly.title, uploadedLocalOnly.title)
        assertEquals(localOnly.content, uploadedLocalOnly.content)
        assertEquals(localOnly.createdAt, uploadedLocalOnly.createdAt)
        assertEquals(localOnly.updatedAt, uploadedLocalOnly.updatedAt)

        // Gson deserialized the GET payload and SyncManager saved the remote-newer copies locally.
        val merged = repository.notes.value.associateBy { it.id }
        assertEquals(setOf("local-1", "shared-local-newer", "shared-remote-newer", "remote-1"), merged.keys)
        assertEquals("远端独有正文", merged.getValue("remote-1").content)
        assertEquals("远端较新", merged.getValue("shared-remote-newer").content)
        assertEquals("本地较新", merged.getValue("shared-local-newer").content)
        assertEquals(localOnly.content, merged.getValue("local-1").content)
        assertEquals(listOf("shared-remote-newer", "shared-local-newer", "remote-1", "local-1"), repository.notes.value.map { it.id })

        // The fake server now holds the uploaded local notes plus the pre-existing remote notes.
        assertEquals(
            setOf("local-1", "shared-local-newer", "shared-remote-newer", "remote-1"),
            serverNotes.keys,
        )
    }
}
