package com.dl.xvidpicdl.data.api

import com.dl.xvidpicdl.domain.model.FxTwitterResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface TwitterApi {

    // fxtwitter API: https://github.com/FixTweet/FxTwitter
    // Format: https://api.fxtwitter.com/status/1234567890
    @GET("{username}/status/{tweetId}")
    suspend fun getMediaInfo(
        @Path("username") username: String,
        @Path("tweetId") tweetId: String
    ): FxTwitterResponse
}
