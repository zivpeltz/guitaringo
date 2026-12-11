package io.github.zivpeltz.guitaringo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.zivpeltz.guitaringo.GuitaringoApp
import io.github.zivpeltz.guitaringo.data.AppContainer

/** The app's dependency container, for building ViewModels in composables. */
@Composable
fun appContainer(): AppContainer =
    (LocalContext.current.applicationContext as GuitaringoApp).container
