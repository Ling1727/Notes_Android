package com.ling.notes_android.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Retrofit description of the reserved Moji sync backend. No request is ever made while sync is
 * unconfigured (AppContainer passes configured = false to SyncManager).
 *
 * All methods are suspend functions: non-2xx responses surface as retrofit2.HttpException and
 * transport problems as java.io.IOException, which SyncManager maps to SyncResult.Failure.
 * PUT is expected to answer 2xx with the stored note as JSON; DELETE with any 2xx status.
 */
interface SyncApi {
    /** Lists every note currently stored on the server. */
    @GET("api/v1/notes")
    suspend fun getNotes(): List<NoteDto>

    /** Fetches a single note by id. */
    @GET("api/v1/notes/{id}")
    suspend fun getNote(@Path("id") id: String): NoteDto

    /** Creates or replaces a note. The body id and path id are both the note id. */
    @PUT("api/v1/notes/{id}")
    suspend fun putNote(@Path("id") id: String, @Body note: NoteDto): NoteDto

    /** Deletes a note on the server. Not used by the current merge (no tombstones). */
    @DELETE("api/v1/notes/{id}")
    suspend fun deleteNote(@Path("id") id: String)
}
