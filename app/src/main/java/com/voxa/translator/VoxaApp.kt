package com.voxa.translator

import android.app.Application

class VoxaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
