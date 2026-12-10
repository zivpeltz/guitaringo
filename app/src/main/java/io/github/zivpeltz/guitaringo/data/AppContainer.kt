package io.github.zivpeltz.guitaringo.data

import android.content.Context
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.settings.SettingsRepository

/**
 * Manual dependency container. Small enough that a DI framework isn't worth the build cost.
 */
class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.create(context) }
    val settings: SettingsRepository by lazy { SettingsRepository(context) }
}
