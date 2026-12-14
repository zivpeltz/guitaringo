package io.github.zivpeltz.guitaringo.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.zivpeltz.guitaringo.ui.lesson.LessonScreen
import io.github.zivpeltz.guitaringo.ui.library.ChordLibraryScreen
import io.github.zivpeltz.guitaringo.ui.path.PathScreen
import io.github.zivpeltz.guitaringo.ui.practice.PracticeScreen
import io.github.zivpeltz.guitaringo.ui.practice.PracticeTimerScreen
import io.github.zivpeltz.guitaringo.ui.progress.ProgressScreen
import io.github.zivpeltz.guitaringo.ui.songs.SongPlayerScreen
import io.github.zivpeltz.guitaringo.ui.songs.SongsScreen
import io.github.zivpeltz.guitaringo.ui.tools.ToolsScreen
import io.github.zivpeltz.guitaringo.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable object PathRoute
@Serializable object PracticeRoute
@Serializable object ToolsRoute
@Serializable object ProgressRoute
@Serializable data class LessonRoute(val lessonId: String)
@Serializable object PracticeTimerRoute
@Serializable object ChordLibraryRoute
@Serializable object SettingsRoute
@Serializable object SongsRoute
@Serializable data class SongRoute(val songId: String)

/** A bottom tab, and the sub-screens that keep it highlighted. */
private class Tab(val route: Any, val label: String, val icon: ImageVector, val children: List<KClass<*>> = emptyList()) {
    fun isSelected(d: NavDestination?) = d != null && (d.hasRoute(route::class) || children.any { d.hasRoute(it) })
}

private val tabs = listOf(
    Tab(PathRoute, "Path", Icons.Filled.Route),
    Tab(PracticeRoute, "Practice", Icons.Filled.FitnessCenter, listOf(ChordLibraryRoute::class, SongsRoute::class)),
    Tab(ToolsRoute, "Tools", Icons.Filled.GraphicEq),
    Tab(ProgressRoute, "Progress", Icons.Filled.BarChart, listOf(SettingsRoute::class)),
)

/** Screens where you're focused on playing: no bottom bar. */
private val fullScreen = listOf(LessonRoute::class, PracticeTimerRoute::class, SongRoute::class)

@Composable
fun GuitaringoNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val openLesson: (String) -> Unit = { navController.navigate(LessonRoute(it)) }
    val openTimer: () -> Unit = { navController.navigate(PracticeTimerRoute) }

    Scaffold(
        bottomBar = {
            if (fullScreen.any { destination?.hasRoute(it) == true }) return@Scaffold
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = tab.isSelected(destination),
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = PathRoute,
            // consumeWindowInsets so screens using imePadding don't count the navigation bar twice.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable<PathRoute> { PathScreen(onOpenLesson = openLesson, onOpenTimer = openTimer) }
            composable<PracticeRoute> {
                PracticeScreen(
                    onOpenLesson = openLesson,
                    onOpenTimer = openTimer,
                    onOpenLibrary = { navController.navigate(ChordLibraryRoute) },
                    onOpenSongs = { navController.navigate(SongsRoute) },
                )
            }
            composable<ToolsRoute> { ToolsScreen() }
            composable<SongsRoute> {
                SongsScreen(onBack = { navController.popBackStack() }, onOpenSong = { navController.navigate(SongRoute(it)) })
            }
            composable<SongRoute> { entry ->
                SongPlayerScreen(entry.toRoute<SongRoute>().songId, onBack = { navController.popBackStack() })
            }
            composable<ProgressRoute> { ProgressScreen(onOpenSettings = { navController.navigate(SettingsRoute) }) }
            composable<LessonRoute> { entry ->
                LessonScreen(entry.toRoute<LessonRoute>().lessonId, onClose = { navController.popBackStack() })
            }
            composable<PracticeTimerRoute> { PracticeTimerScreen(onClose = { navController.popBackStack() }) }
            composable<ChordLibraryRoute> { ChordLibraryScreen(onBack = { navController.popBackStack() }) }
            composable<SettingsRoute> { SettingsScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
