package com.fitnessapp.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.fitnessapp.ui.aitest.AiTestScreen
import com.fitnessapp.ui.exercises.ExerciseDetailScreen
import com.fitnessapp.ui.exercises.ExerciseLibraryScreen
import com.fitnessapp.ui.home.HomeScreen
import com.fitnessapp.ui.photos.PhotoCaptureScreen
import com.fitnessapp.ui.photos.PhotoCompareScreen
import com.fitnessapp.ui.photos.PhotosScreen
import com.fitnessapp.ui.programs.ProgramEditorScreen
import com.fitnessapp.ui.programs.ProgramsScreen
import com.fitnessapp.ui.review.WeeklyReviewScreen
import com.fitnessapp.ui.workout.WorkoutScreen
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ExercisesRoute
@Serializable data class WorkoutRoute(val sessionId: String)
@Serializable data object ProgramsRoute
@Serializable data class ProgramEditorRoute(val programId: String)
@Serializable data class ExerciseDetailRoute(val exerciseId: String)
@Serializable data object PhotosRoute
@Serializable data object WeeklyReviewRoute

/** Throwaway screen for trying Gemini Nano on the phone. */
@Serializable data object AiTestRoute

/** [sessionId] is the workout just finished, when the photo is taken after one. */
@Serializable data class PhotoCaptureRoute(val sessionId: String? = null)
@Serializable data class PhotoCompareRoute(val beforeId: String, val afterId: String)

private data class TopLevelDestination(val route: Any, val label: String, val icon: ImageVector)

private val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, "首頁", Icons.Filled.Home),
    TopLevelDestination(ProgramsRoute, "課表", Icons.Filled.DateRange),
    TopLevelDestination(ExercisesRoute, "動作庫", Icons.AutoMirrored.Filled.List),
    TopLevelDestination(PhotosRoute, "照片", Icons.Filled.Face),
)

@Composable
fun FitnessNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = topLevelDestinations.any { destination?.hasRoute(it.route::class) == true }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelDestinations.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.hasRoute(item.route::class) } == true,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenWorkout = { navController.navigate(WorkoutRoute(it)) },
                    onOpenAiTest = { navController.navigate(AiTestRoute) },
                    onOpenWeeklyReview = { navController.navigate(WeeklyReviewRoute) },
                )
            }
            composable<WeeklyReviewRoute> {
                WeeklyReviewScreen(onBack = { navController.popBackStack() })
            }
            composable<AiTestRoute> {
                AiTestScreen(onBack = { navController.popBackStack() })
            }
            composable<ProgramsRoute> {
                ProgramsScreen(onOpenProgram = { navController.navigate(ProgramEditorRoute(it)) })
            }
            composable<ExercisesRoute> {
                ExerciseLibraryScreen(onOpenExercise = { navController.navigate(ExerciseDetailRoute(it)) })
            }
            composable<WorkoutRoute> { entry ->
                val sessionId = entry.toRoute<WorkoutRoute>().sessionId
                WorkoutScreen(
                    onBack = { navController.popBackStack() },
                    // After a workout, prompt for today's photo in place of the workout screen.
                    onFinished = {
                        navController.navigate(PhotoCaptureRoute(sessionId)) {
                            popUpTo<WorkoutRoute> { inclusive = true }
                        }
                    },
                    onOpenExercise = { navController.navigate(ExerciseDetailRoute(it)) },
                )
            }
            composable<ProgramEditorRoute> {
                ProgramEditorScreen(onBack = { navController.popBackStack() })
            }
            composable<ExerciseDetailRoute> {
                ExerciseDetailScreen(onBack = { navController.popBackStack() })
            }
            composable<PhotosRoute> {
                PhotosScreen(
                    onCapture = { navController.navigate(PhotoCaptureRoute()) },
                    onCompare = { before, after -> navController.navigate(PhotoCompareRoute(before, after)) },
                )
            }
            composable<PhotoCaptureRoute> {
                PhotoCaptureScreen(onDone = { navController.popBackStack() })
            }
            composable<PhotoCompareRoute> {
                PhotoCompareScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
