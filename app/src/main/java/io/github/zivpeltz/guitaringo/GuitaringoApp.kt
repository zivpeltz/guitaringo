package io.github.zivpeltz.guitaringo

import android.app.Application
import io.github.zivpeltz.guitaringo.data.AppContainer

class GuitaringoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
