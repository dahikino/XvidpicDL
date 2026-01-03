package com.dl.xvidpicdl

import android.app.Application

class XvidpicDLApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: XvidpicDLApplication
            private set
    }
}
