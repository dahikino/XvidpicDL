package com.dl.xvidpicdl.util

import android.content.Context
import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException

/**
 * Singleton pour gérer l'initialisation de YoutubeDL
 * Garantit qu'il n'y a qu'une seule initialisation
 */
object YoutubeDLInitializer {
    @Volatile
    private var initialized = false
    private var initializing = false
    private val lock = Any()
    private const val TAG = "YoutubeDLInit"
    private const val MAX_WAIT_MS = 30000L // 30 secondes max

    /**
     * Initialise YoutubeDL de manière thread-safe
     * Si déjà initialisé, retourne immédiatement
     * Si en cours d'initialisation, attend la fin
     */
    fun initialize(context: Context) {
        // Si déjà initialisé, retourner immédiatement
        if (initialized) {
            Log.d(TAG, "YoutubeDL déjà initialisé")
            return
        }

        synchronized(lock) {
            // Double-check après avoir acquis le lock
            if (initialized) {
                return
            }

            // Si un autre thread est en train d'initialiser, attendre
            if (initializing) {
                Log.d(TAG, "Initialisation en cours, attente...")
                val startWait = System.currentTimeMillis()
                while (initializing && !initialized && (System.currentTimeMillis() - startWait) < MAX_WAIT_MS) {
                    try {
                        (lock as Object).wait(1000) // Attendre 1 seconde
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw RuntimeException("Initialisation interrompue", e)
                    }
                }

                if (initialized) {
                    Log.d(TAG, "Initialisation terminée par un autre thread")
                    return
                }

                if (initializing) {
                    throw RuntimeException("Timeout lors de l'initialisation de YoutubeDL")
                }
            }

            try {
                initializing = true
                Log.d(TAG, "🔄 Initialisation de YoutubeDL...")
                Log.d(TAG, "Context: ${context.applicationContext.packageName}")
                Log.d(TAG, "FilesDir: ${context.applicationContext.filesDir}")
                Log.d(TAG, "CacheDir: ${context.applicationContext.cacheDir}")

                // Initialiser YoutubeDL avec le contexte application
                YoutubeDL.getInstance().init(context.applicationContext)

                // NE PAS mettre à jour yt-dlp car la dernière version nécessite Python 3.10+
                // alors que youtubedl-android embarque Python 3.8
                // La version embarquée de yt-dlp est suffisante pour Twitter/X, TikTok, Instagram
                Log.d(TAG, "ℹ️ Utilisation de la version yt-dlp embarquée (compatible Python 3.8)")

                initialized = true
                Log.d(TAG, "✅ YoutubeDL initialisé avec succès")
                (lock as Object).notifyAll() // Notifier les threads en attente
            } catch (e: Exception) {
                Log.e(TAG, "❌ Erreur d'initialisation YoutubeDL")
                Log.e(TAG, "Type d'exception: ${e.javaClass.name}")
                Log.e(TAG, "Message: ${e.message}")
                Log.e(TAG, "Cause: ${e.cause?.message}")
                Log.e(TAG, "Stack trace complet:", e)

                // Si c'est une YoutubeDLException, on peut avoir plus de détails
                if (e is com.yausername.youtubedl_android.YoutubeDLException) {
                    Log.e(TAG, "YoutubeDLException details: ${e.localizedMessage}")
                }

                initializing = false
                (lock as Object).notifyAll()

                // Retourner un message d'erreur plus détaillé
                val errorDetails = buildString {
                    append("Initialisation échouée: ${e.message}")
                    e.cause?.let { append("\nCause: ${it.message}") }
                }
                throw RuntimeException(errorDetails, e)
            } finally {
                initializing = false
            }
        }
    }

    /**
     * Vérifie si YoutubeDL est initialisé
     */
    fun isInitialized(): Boolean = initialized
}
