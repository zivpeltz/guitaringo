package io.github.zivpeltz.guitaringo.data

import io.github.zivpeltz.guitaringo.data.backup.BackupRepository
import android.content.Context
import io.github.zivpeltz.guitaringo.audio.AudioInput
import io.github.zivpeltz.guitaringo.audio.MicInput
import io.github.zivpeltz.guitaringo.audio.SyntheticInput
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumRepository
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container. Small enough that a DI framework isn't worth the build cost.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** For work that should outlive a screen, like saving or rescheduling reminders. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val curriculum: CurriculumRepository by lazy { CurriculumRepository(appContext.assets) }
    val progress: ProgressRepository by lazy { ProgressRepository(database) }
    val backup: BackupRepository by lazy { BackupRepository(database, settings) }

    /** Debug builds only: test tones instead of the microphone (see MainActivity). */
    var syntheticAudio: SyntheticInput? = null

    fun audioInput(): AudioInput = syntheticAudio ?: MicInput(appContext)
}
