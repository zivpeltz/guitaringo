package io.github.zivpeltz.guitaringo.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import io.github.zivpeltz.guitaringo.ui.songs.MySongScreen
import io.github.zivpeltz.guitaringo.ui.settings.MicTestScreen
import io.github.zivpeltz.guitaringo.ui.settings.GalleryScreen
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
/** Edit one of the player's own chord charts; -1 = a new one. */
@Serializable data class MySongRoute(val id: Long)
@Serializable object MicTestRoute
@Serializable object GalleryRoute

/** A bottom tab, and the sub-screens that keep it highlighted. */
private class Tab(val route: Any, val label: String, val icon: ImageVector, val children: List<KClass<*>> = emptyList()) {
    fun isSelected(d: NavDestination?) = d != null && (d.hasRoute(route::class) || children.any { d.hasRoute(it) })
}

private val tabs = listOf(
    Tab(PathRoute, "Path", Icons.Filled.Route),
    Tab(PracticeRoute, "Practice", Icons.Filled.FitnessCenter, listOf(ChordLibraryRoute::class, SongsRoute::class, MySongRoute::class)),
    Tab(ToolsRoute, "Tools", Icons.Filled.GraphicEq),
    Tab(ProgressRoute, "Progress", Icons.Filled.BarChart, listOf(SettingsRoute::class, MicTestRoute::class, GalleryRoute::class)),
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
            FunNavBar(
                tabs = tabs,
                selected = { it.isSelected(destination) },
                onSelect = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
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
                SongsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSong = { navController.navigate(SongRoute(it)) },
                    onEditMySong = { navController.navigate(MySongRoute(it)) },
                )
            }
            composable<SongRoute> { entry ->
                SongPlayerScreen(
                    entry.toRoute<SongRoute>().songId,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(MySongRoute(it)) },
                )
            }
            composable<MySongRoute> { entry ->
                MySongScreen(
                    entry.toRoute<MySongRoute>().id,
                    onBack = { navController.popBackStack() },
                    // A fresh player for the saved chart, with the song list underneath.
                    onSaved = { songId -> navController.navigate(SongRoute(songId)) { popUpTo<SongsRoute>() } },
                    onDeleted = { navController.popBackStack<SongsRoute>(inclusive = false) },
                )
            }
            composable<MicTestRoute> { MicTestScreen(onBack = { navController.popBackStack() }) }
            composable<GalleryRoute> { GalleryScreen(onBack = { navController.popBackStack() }) }
            composable<ProgressRoute> { ProgressScreen(onOpenSettings = { navController.navigate(SettingsRoute) }) }
            composable<LessonRoute> { entry ->
                LessonScreen(entry.toRoute<LessonRoute>().lessonId, onClose = { navController.popBackStack() })
            }
            composable<PracticeTimerRoute> { PracticeTimerScreen(onClose = { navController.popBackStack() }) }
            composable<ChordLibraryRoute> { ChordLibraryScreen(onBack = { navController.popBackStack() }) }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMicTest = { navController.navigate(MicTestRoute) },
                    onOpenGallery = { navController.navigate(GalleryRoute) },
                )
            }
        }
    }
}

/** The bottom bar: the current tab sits in a soft pill and bounces when picked. */
@Composable
private fun FunNavBar(tabs: List<Tab>, selected: (Tab) -> Boolean, onSelect: (Tab) -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(thickness = 2.dp, color = Fun.colors.cardBorder)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            tabs.forEach { tab ->
                val on = selected(tab)
                val bg by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    label = "tab",
                )
                val tint = if (on) MaterialTheme.colorScheme.primary else Fun.colors.inkSoft
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val scale by animateFloatAsState(if (on) 1.12f else 1f, spring(dampingRatio = 0.45f), label = "icon")
                    Box(
                        Modifier.clip(CircleShape).background(bg).padding(horizontal = 18.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.scale(scale))
                    }
                    Text(tab.label, style = MaterialTheme.typography.labelMedium, color = tint)
                }
            }
        }
    }
}
