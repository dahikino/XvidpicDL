package com.dl.xvidpicdl.data.api

import com.dl.xvidpicdl.domain.model.TikWmResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * API TikWM pour extraire les médias de TikTok
 * URL de base: https://www.tikwm.com/api/
 */
interface TikWmApi {

    /**
     * Extraire les informations d'une vidéo TikTok
     * @param url URL complète de la vidéo TikTok
     */
    @GET(".")
    suspend fun getVideo(
        @Query("url") url: String
    ): TikWmResponse
}
