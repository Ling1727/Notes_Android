package com.ling.notes_android

import android.app.Application
import com.ling.notes_android.di.AppContainer
import com.tencent.mmkv.MMKV

/**
 * Application entry point. Initialises MMKV once, then builds the manual DI graph.
 */
class NotesApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MMKV.initialize(this)
        container = AppContainer(this)
    }
}
