package io.github.zivpeltz.guitaringo.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import java.util.UUID

/** Per-screen storage for [retain]. */
class RetainedStore : ViewModel() {
    private class Entry(val value: Any, val onLeave: () -> Unit)

    private val entries = HashMap<String, Entry>()

    fun <T : Any> getOrPut(key: String, create: (CoroutineScope) -> T, onLeave: (T) -> Unit): T {
        val entry = entries.getOrPut(key) {
            val value = create(viewModelScope)
            Entry(value) { onLeave(value) }
        }
        @Suppress("UNCHECKED_CAST")
        return entry.value as T
    }

    /** Forgets [key] and runs its leave action. */
    fun leave(key: String) {
        entries.remove(key)?.onLeave?.invoke()
    }

    override fun onCleared() {
        entries.values.forEach { it.onLeave() }
        entries.clear()
    }
}

/**
 * Like `remember`, but the object (and coroutines started in the scope it's given) survives
 * rotation and light/dark switches, like `rememberSaveable` does for simple values.
 * [onLeave] runs when the composable really goes away (not for those changes) and when the
 * screen closes, so audio can be stopped.
 */
@Composable
fun <T : Any> retain(onLeave: (T) -> Unit = {}, create: (CoroutineScope) -> T): T {
    val store: RetainedStore = viewModel()
    // rememberSaveable tells sibling calls apart and gives back the same id after recreation.
    val key = rememberSaveable { UUID.randomUUID().toString() }
    val value = remember(key) { store.getOrPut(key, create, onLeave) }
    val activity = LocalActivity.current
    DisposableEffect(key) {
        onDispose { if (activity?.isChangingConfigurations != true) store.leave(key) }
    }
    return value
}

/** True while the activity is being recreated for a configuration change. */
@Composable
fun rememberIsChangingConfigurations(): () -> Boolean {
    val activity = LocalActivity.current
    return remember(activity) { { activity?.isChangingConfigurations == true } }
}
