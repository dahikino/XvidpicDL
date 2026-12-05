package com.dl.xvidpicdl.util

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Singleton thread-safe pour l'initialisation de YoutubeDL et FFmpeg
 */
object YoutubeDLInitializer {

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isFfmpegInitialized = false

    @Volatile
    private var isInitializing = false

    private val lock = Any()

    /**
     * Initialise YoutubeDL et FFmpeg de manière thread-safe
     * Bloque jusqu'à ce que l'initialisation soit terminée
     */
    suspend fun initialize(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (isInitialized) {
            android.util.Log.d("YoutubeDLInit", "YoutubeDL déjà initialisé (ffmpeg=$isFfmpegInitialized)")
            return@withContext true
        }

        synchronized(lock) {
            if (isInitialized) {
                return@withContext true
            }

            if (isInitializing) {
                android.util.Log.d("YoutubeDLInit", "Attente de l'initialisation en cours...")
                while (isInitializing && !isInitialized) {
                    try {
                        @Suppress("BlockingMethodInNonBlockingContext")
                        (lock as Object).wait(100)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }
                return@withContext isInitialized
            }

            isInitializing = true
        }

        try {
            android.util.Log.d("YoutubeDLInit", "Initialisation de YoutubeDL et FFmpeg...")
            val startTime = System.currentTimeMillis()
            val appContext = context.applicationContext

            YoutubeDL.getInstance().init(appContext)

            val ffmpegOk = try {
                FFmpeg.getInstance().init(appContext)
                true
            } catch (e: Exception) {
                android.util.Log.w("YoutubeDLInit", "FFmpeg indisponible, repli sur flux progressif: ${e.message}", e)
                false
            }

            val duration = System.currentTimeMillis() - startTime
            android.util.Log.d("YoutubeDLInit", "YoutubeDL initialisé en ${duration}ms (ffmpeg=$ffmpegOk)")

            synchronized(lock) {
                isFfmpegInitialized = ffmpegOk
                isInitialized = true
                isInitializing = false
                (lock as Object).notifyAll()
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("YoutubeDLInit", "Erreur d'initialisation: ${e.message}", e)
            synchronized(lock) {
                isInitializing = false
                (lock as Object).notifyAll()
            }
            false
        }
    }

    fun isReady(): Boolean = isInitialized

    fun isFfmpegAvailable(): Boolean = isFfmpegInitialized

    suspend fun getVersion(context: Context): String? = withContext(Dispatchers.IO) {
        if (!initialize(context)) return@withContext null
        try {
            YoutubeDL.getInstance().version(context.applicationContext)
        } catch (e: Exception) {
            android.util.Log.w("YoutubeDLInit", "Impossible de lire la version yt-dlp: ${e.message}")
            null
        }
    }

    suspend fun updateYtDlp(context: Context): YoutubeDL.UpdateStatus? = withContext(Dispatchers.IO) {
        if (!initialize(context)) return@withContext null
        YoutubeDL.getInstance().updateYoutubeDL(
            context.applicationContext,
            YoutubeDL.UpdateChannel.STABLE
        )
    }
}
