package com.example

import android.app.Application
import com.example.service.TranscriptionNotificationHelper
import com.example.viewmodel.AppContainer

class CadenceApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        TranscriptionNotificationHelper.ensureNotificationChannels(this)
    }
}
