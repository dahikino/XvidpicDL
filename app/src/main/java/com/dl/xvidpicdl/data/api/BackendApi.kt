package com.dl.xvidpicdl.data.api

import com.dl.xvidpicdl.domain.model.BackendRequest
import com.dl.xvidpicdl.domain.model.BackendResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * API pour le backend XvidpicDL sur VPS
 */
interface BackendApi {

    @GET("/health")
    suspend fun healthCheck(): Map<String, String>

    @POST("/api/extract")
    suspend fun extractMedia(
        @Body request: BackendRequest
    ): BackendResponse
}
