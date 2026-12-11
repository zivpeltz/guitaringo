package io.github.zivpeltz.guitaringo.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LibraryMusic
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
import io.github.zivpeltz.guitaringo.ui.screens.StatsScreen
import io.github.zivpeltz.guitaringo.ui.screens.TunerScreen
import kotlinx.serialization.Serializable

@Serializable object PathRoute
@Serializable object PracticeRoute
@Serializable object TunerRoute
@Serializable object StatsRoute
@Serializable data class LessonRoute(val lessonId: String)

private data class Tab(val route: Any, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(PathRoute, "Path", Icons.Filled.Route),
    Tab(PracticeRoute, "Chords", Icons.Filled.LibraryMusic),
    Tab(TunerRoute, "Tuner", Icons.Filled.GraphicEq),
    Tab(StatsRoute, "Stats", Icons.Filled.BarChart),
)

@Composable
fun GuitaringoNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            // Lessons are full screen, like a focused practice session.
            if (destination?.hasRoute(LessonRoute::class) == true) return@Scaffold
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = destination?.hasRoute(tab.route::class) == true,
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
            modifier = Modifier.padding(padding),
        ) {
            composable<PathRoute> { PathScreen(onOpenLesson = { navController.navigate(LessonRoute(it)) }) }
            composable<PracticeRoute> { ChordLibraryScreen() }
            composable<LessonRoute> { entry ->
                LessonScreen(entry.toRoute<LessonRoute>().lessonId, onClose = { navController.popBackStack() })
            }
            composable<TunerRoute> { TunerScreen() }
            composable<StatsRoute> { StatsScreen() }
        }
    }
}
