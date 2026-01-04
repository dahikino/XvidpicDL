package com.dl.xvidpicdl

import android.app.Application

class XvidpicDLApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        // YoutubeDL sera initialisé lors de la première extraction
    }

    companion object {
        lateinit var instance: XvidpicDLApplication
            private set
    }
}
