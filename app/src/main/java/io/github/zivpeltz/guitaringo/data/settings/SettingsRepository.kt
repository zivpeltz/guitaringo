package io.github.zivpeltz.guitaringo.data.settings

import kotlinx.serialization.Serializable
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

@Serializable
data class Settings(
    /** Daily practice goal in minutes: 5, 10, 15 or 20. */
    val dailyGoalMinutes: Int = 10,
    /** Show optional links to free external video lessons. */
    val showExternalLessonLinks: Boolean = true,
    /** Whether the user has been through the welcome screen (which shows the disclaimer). */
    val disclaimerSeen: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    /** Opt-in: keep chord-check audio clips on the phone, to help tune the detector. */
    val saveRecordings: Boolean = false,
    val soundEffects: Boolean = true,
    val haptics: Boolean = true,
) {
    val goalSeconds: Int get() = dailyGoalMinutes * 60
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val dailyGoal = intPreferencesKey("daily_goal_minutes")
        val externalLinks = booleanPreferencesKey("show_external_lesson_links")
        val disclaimerSeen = booleanPreferencesKey("disclaimer_seen")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
        val reminderHour = intPreferencesKey("reminder_hour")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val saveRecordings = booleanPreferencesKey("save_recordings")
        val soundEffects = booleanPreferencesKey("sound_effects")
        val haptics = booleanPreferencesKey("haptics")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            dailyGoalMinutes = p[Keys.dailyGoal] ?: 10,
            showExternalLessonLinks = p[Keys.externalLinks] ?: true,
            disclaimerSeen = p[Keys.disclaimerSeen] ?: false,
            reminderEnabled = p[Keys.reminderEnabled] ?: false,
            reminderHour = p[Keys.reminderHour] ?: 19,
            reminderMinute = p[Keys.reminderMinute] ?: 0,
            saveRecordings = p[Keys.saveRecordings] ?: false,
            soundEffects = p[Keys.soundEffects] ?: true,
            haptics = p[Keys.haptics] ?: true,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setDailyGoal(minutes: Int) =
        context.dataStore.edit { it[Keys.dailyGoal] = minutes }

    suspend fun setShowExternalLessonLinks(show: Boolean) =
        context.dataStore.edit { it[Keys.externalLinks] = show }

    suspend fun markDisclaimerSeen() =
        context.dataStore.edit { it[Keys.disclaimerSeen] = true }

    /** Puts back settings from a backup. */
    suspend fun restore(s: Settings) = context.dataStore.edit {
        it[Keys.dailyGoal] = s.dailyGoalMinutes
        it[Keys.externalLinks] = s.showExternalLessonLinks
        it[Keys.disclaimerSeen] = s.disclaimerSeen
        it[Keys.reminderEnabled] = s.reminderEnabled
        it[Keys.reminderHour] = s.reminderHour
        it[Keys.reminderMinute] = s.reminderMinute
        it[Keys.saveRecordings] = s.saveRecordings
        it[Keys.soundEffects] = s.soundEffects
        it[Keys.haptics] = s.haptics
    }

    suspend fun setSoundEffects(on: Boolean) = context.dataStore.edit { it[Keys.soundEffects] = on }

    suspend fun setHaptics(on: Boolean) = context.dataStore.edit { it[Keys.haptics] = on }

    suspend fun setSaveRecordings(save: Boolean) =
        context.dataStore.edit { it[Keys.saveRecordings] = save }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) =
        context.dataStore.edit {
            it[Keys.reminderEnabled] = enabled
            it[Keys.reminderHour] = hour
            it[Keys.reminderMinute] = minute
        }
}
