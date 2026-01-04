package com.dl.xvidpicdl.util

import android.content.Context
import com.dl.xvidpicdl.data.api.NetworkModule
import com.dl.xvidpicdl.domain.model.FxTwitterResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Request

class FxTwitterExtractor(private val context: Context) {

    private val client = NetworkModule.downloadClient
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Extrait les informations du média depuis une URL Twitter/X via fxtwitter API
     * Supporte : Vidéos ET Images
     */
    suspend fun extractMediaInfo(tweetUrl: String): YtDlpResult = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("FxTwitterExtractor", "🔍 Extraction de: $tweetUrl")

            // Extraire le tweet ID de l'URL
            // Formats supportés:
            // - https://twitter.com/user/status/123456789
            // - https://x.com/user/status/123456789
            // - https://x.com/i/status/123456789
            val statusPattern = Regex("/status/(\\d+)")
            val match = statusPattern.find(tweetUrl)
            val tweetId = match?.groupValues?.get(1)
                ?: return@withContext YtDlpResult.Error("URL Twitter invalide")

            // Appeler l'API fxtwitter
            val apiUrl = "https://api.fxtwitter.com/status/$tweetId"
            android.util.Log.d("FxTwitterExtractor", "📡 Appel API: $apiUrl")

            val request = Request.Builder()
                .url(apiUrl)
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext YtDlpResult.Error("Erreur API fxtwitter: ${response.code}")
            }

            val body = response.body?.string()
                ?: return@withContext YtDlpResult.Error("Réponse vide de fxtwitter")

            android.util.Log.d("FxTwitterExtractor", "✅ Réponse reçue, parsing...")

            // Parser le JSON
            val fxResponse = json.decodeFromString<FxTwitterResponse>(body)

            if (fxResponse.code != 200 || fxResponse.tweet == null) {
                return@withContext YtDlpResult.Error(fxResponse.message ?: "Tweet introuvable")
            }

            val tweet = fxResponse.tweet
            val media = tweet.media

            if (media == null) {
                return@withContext YtDlpResult.Error("Aucun média trouvé dans ce tweet")
            }

            // Convertir les médias en YtDlpMedia
            val mediaList = mutableListOf<YtDlpMedia>()

            // Priorité 1: Vidéos (meilleure qualité)
            media.videos?.forEach { video ->
                val url = video.url ?: return@forEach
                mediaList.add(
                    YtDlpMedia(
                        url = url,
                        title = tweet.text?.take(50) ?: "Twitter Video",
                        thumbnail = video.thumbnail_url,
                        ext = "mp4",
                        width = 0,
                        height = 0,
                        type = MediaType.VIDEO
                    )
                )
                android.util.Log.d("FxTwitterExtractor", "✅ Vidéo trouvée: $url")
            }

            // Priorité 2: Photos
            media.photos?.forEach { photo ->
                val url = photo.url ?: return@forEach
                mediaList.add(
                    YtDlpMedia(
                        url = url,
                        title = tweet.text?.take(50) ?: "Twitter Photo",
                        thumbnail = url,
                        ext = "jpg",
                        width = 0,
                        height = 0,
                        type = MediaType.IMAGE
                    )
                )
                android.util.Log.d("FxTwitterExtractor", "✅ Photo trouvée: $url")
            }

            // Fallback: Si aucune vidéo/photo spécifique, utiliser media.all
            if (mediaList.isEmpty() && !media.all.isNullOrEmpty()) {
                media.all.forEach { mediaItem ->
                    val type = mediaItem.type ?: "photo"
                    val url = mediaItem.url ?: return@forEach

                    val ytDlpType = when (type) {
                        "video" -> MediaType.VIDEO
                        "gif" -> MediaType.GIF
                        else -> MediaType.IMAGE
                    }

                    val ext = when (ytDlpType) {
                        MediaType.VIDEO -> "mp4"
                        MediaType.GIF -> "gif"
                        MediaType.IMAGE -> "jpg"
                    }

                    mediaList.add(
                        YtDlpMedia(
                            url = url,
                            title = tweet.text?.take(50) ?: "Twitter Media",
                            thumbnail = url,
                            ext = ext,
                            width = 0,
                            height = 0,
                            type = ytDlpType
                        )
                    )
                }
            }

            if (mediaList.isEmpty()) {
                return@withContext YtDlpResult.Error("Aucun média trouvé dans ce tweet")
            }

            android.util.Log.d("FxTwitterExtractor", "✅ ${mediaList.size} média(s) extrait(s)")

            if (mediaList.size == 1) {
                YtDlpResult.SingleMedia(mediaList[0])
            } else {
                YtDlpResult.MultipleMedia(mediaList)
            }
        } catch (e: Exception) {
            android.util.Log.e("FxTwitterExtractor", "❌ Erreur extraction: ${e.message}", e)
            YtDlpResult.Error("Erreur: ${e.message ?: "Extraction échouée"}")
        }
    }
}
