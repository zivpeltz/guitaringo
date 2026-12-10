package io.github.zivpeltz.guitaringo.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    /** Daily practice goal in minutes: 5, 10, 15 or 20. */
    val dailyGoalMinutes: Int = 10,
    /** Show optional links to free external video lessons. */
    val showExternalLessonLinks: Boolean = true,
    /** Whether the user has seen the first-launch disclaimer. */
    val disclaimerSeen: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val dailyGoal = intPreferencesKey("daily_goal_minutes")
        val externalLinks = booleanPreferencesKey("show_external_lesson_links")
        val disclaimerSeen = booleanPreferencesKey("disclaimer_seen")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            dailyGoalMinutes = p[Keys.dailyGoal] ?: 10,
            showExternalLessonLinks = p[Keys.externalLinks] ?: true,
            disclaimerSeen = p[Keys.disclaimerSeen] ?: false,
        )
    }

    suspend fun setDailyGoal(minutes: Int) =
        context.dataStore.edit { it[Keys.dailyGoal] = minutes }

    suspend fun setShowExternalLessonLinks(show: Boolean) =
        context.dataStore.edit { it[Keys.externalLinks] = show }

    suspend fun markDisclaimerSeen() =
        context.dataStore.edit { it[Keys.disclaimerSeen] = true }
}
