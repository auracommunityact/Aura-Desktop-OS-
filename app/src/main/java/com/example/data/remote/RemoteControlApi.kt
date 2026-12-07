package com.example.data.remote

import com.example.domain.model.ConnectionTicketResponse
import com.example.domain.model.CreateSessionRequest
import com.example.domain.model.DownloadTicketRequest
import com.example.domain.model.DownloadTicketResponse
import com.example.domain.model.RemoteFilesResponse
import com.example.domain.model.ServerStatusResponse
import com.example.domain.model.SessionDto
import com.example.domain.model.UploadTicketRequest
import com.example.domain.model.UploadTicketResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit contract for the external Ubuntu Linux Control API.
 * All endpoints require an authenticated Bearer token and HTTPS transport.
 */
interface RemoteControlApi {

    @POST("api/v1/sessions")
    suspend fun createSession(@Body request: CreateSessionRequest): Response<SessionDto>

    @GET("api/v1/sessions/current")
    suspend fun getCurrentSession(): Response<SessionDto>

    @GET("api/v1/sessions/{sessionId}")
    suspend fun getSession(@Path("sessionId") sessionId: String): Response<SessionDto>

    @POST("api/v1/sessions/{sessionId}/resume")
    suspend fun resumeSession(@Path("sessionId") sessionId: String): Response<SessionDto>

    @POST("api/v1/sessions/{sessionId}/stop")
    suspend fun stopSession(@Path("sessionId") sessionId: String): Response<Unit>

    @POST("api/v1/sessions/{sessionId}/connection-ticket")
    suspend fun createConnectionTicket(
        @Path("sessionId") sessionId: String
    ): Response<ConnectionTicketResponse>

    @GET("api/v1/servers/status")
    suspend fun getServerStatus(): Response<ServerStatusResponse>

    @GET("api/v1/files")
    suspend fun listFiles(
        @Query("path") path: String = "~"
    ): Response<RemoteFilesResponse>

    @POST("api/v1/files/upload-ticket")
    suspend fun createUploadTicket(
        @Body request: UploadTicketRequest
    ): Response<UploadTicketResponse>

    @POST("api/v1/files/download-ticket")
    suspend fun createDownloadTicket(
        @Body request: DownloadTicketRequest
    ): Response<DownloadTicketResponse>
}
