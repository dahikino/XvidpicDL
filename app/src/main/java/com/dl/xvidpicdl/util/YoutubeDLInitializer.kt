package com.dl.xvidpicdl.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Singleton thread-safe pour l'initialisation de YoutubeDL
 */
object YoutubeDLInitializer {

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isInitializing = false

    private val lock = Any()

    /**
     * Initialise YoutubeDL de manière thread-safe
     * Bloque jusqu'à ce que l'initialisation soit terminée
     */
    suspend fun initialize(context: Context): Boolean = withContext(Dispatchers.IO) {
        // Double-check locking pattern
        if (isInitialized) {
            android.util.Log.d("YoutubeDLInit", "YoutubeDL déjà initialisé")
            return@withContext true
        }

        synchronized(lock) {
            // Re-check après avoir acquis le lock
            if (isInitialized) {
                return@withContext true
            }

            // Si une autre coroutine initialise déjà, attendre
            if (isInitializing) {
                android.util.Log.d("YoutubeDLInit", "Attente de l'initialisation en cours...")
                while (isInitializing && !isInitialized) {
                    try {
                        @Suppress("BlockingMethodInNonBlockingContext")
                        (lock as Object).wait(100)
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }
                return@withContext isInitialized
            }

            isInitializing = true
        }

        try {
            android.util.Log.d("YoutubeDLInit", "Initialisation de YoutubeDL...")
            val startTime = System.currentTimeMillis()

            YoutubeDL.getInstance().init(context.applicationContext)

            val duration = System.currentTimeMillis() - startTime
            android.util.Log.d("YoutubeDLInit", "YoutubeDL initialisé en ${duration}ms")

            synchronized(lock) {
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
}
