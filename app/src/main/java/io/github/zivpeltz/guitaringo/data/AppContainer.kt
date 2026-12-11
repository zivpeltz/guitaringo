package io.github.zivpeltz.guitaringo.data

import android.content.Context
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumRepository
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.settings.SettingsRepository

/**
 * Manual dependency container. Small enough that a DI framework isn't worth the build cost.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val curriculum: CurriculumRepository by lazy { CurriculumRepository(appContext.assets) }
    val progress: ProgressRepository by lazy { ProgressRepository(database) }
}
