package com.dl.xvidpicdl.data.api

import com.dl.xvidpicdl.domain.model.FxTwitterResponse
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * API FxTwitter pour extraire les médias de Twitter/X
 * Documentation: https://github.com/FixTweet/FxTwitter
 */
interface FxTwitterApi {

    /**
     * Extraire les informations d'un tweet
     * Format URL: https://api.fxtwitter.com/{username}/status/{tweetId}
     * ou: https://api.fxtwitter.com/i/status/{tweetId}
     */
    @GET("{username}/status/{tweetId}")
    suspend fun getTweetWithUsername(
        @Path("username") username: String,
        @Path("tweetId") tweetId: String
    ): FxTwitterResponse

    @GET("i/status/{tweetId}")
    suspend fun getTweet(
        @Path("tweetId") tweetId: String
    ): FxTwitterResponse
}
