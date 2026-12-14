package io.github.zivpeltz.guitaringo

import android.app.Application
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.notify.Reminders
import kotlinx.coroutines.launch

class GuitaringoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.createChannel(this)
        // Make sure the next reminder is scheduled (alarms are lost on force-stop).
        container.appScope.launch {
            val s = container.settings.current()
            Reminders.schedule(this@GuitaringoApp, s.reminderEnabled, s.reminderHour, s.reminderMinute)
            // Picks up achievements earned before they existed (e.g. after an app update).
            container.progress.unlockAchievements(container.curriculum.get(), s.goalSeconds)
        }
    }
}
