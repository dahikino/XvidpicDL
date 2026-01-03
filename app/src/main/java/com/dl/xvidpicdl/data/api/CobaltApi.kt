package com.dl.xvidpicdl.data.api

import com.dl.xvidpicdl.domain.model.CobaltRequest
import com.dl.xvidpicdl.domain.model.CobaltResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface CobaltApi {

    @POST("/")
    suspend fun getMediaInfo(
        @Header("Accept") accept: String = "application/json",
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: CobaltRequest
    ): CobaltResponse
}
