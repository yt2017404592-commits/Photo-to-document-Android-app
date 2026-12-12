package com.photodocpro.app.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.photodocpro.app.ui.screens.DocumentScreen
import com.photodocpro.app.ui.screens.EditImageScreen
import com.photodocpro.app.ui.screens.EditorScreen
import com.photodocpro.app.ui.screens.HistoryScreen
import com.photodocpro.app.ui.screens.HomeScreen
import com.photodocpro.app.viewmodel.HistoryViewModel
import com.photodocpro.app.viewmodel.ScanEvent
import com.photodocpro.app.viewmodel.ScanViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val EDIT_IMAGE = "edit_image"
    const val EDITOR = "editor"
    const val HISTORY = "history"
    const val DOCUMENT = "document/{id}"

    fun document(id: String) = "document/$id"
}

/** Navigation graph plus the one place that turns ViewModel events into navigation and snackbars. */
@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val scanVm: ScanViewModel = viewModel()
    val historyVm: HistoryViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(scanVm) {
        scanVm.events.collect { event ->
            when (event) {
                ScanEvent.OpenEditImage -> navController.navigate(Routes.EDIT_IMAGE) {
                    launchSingleTop = true
                }
                ScanEvent.OpenEditor -> navController.navigate(Routes.EDITOR) {
                    launchSingleTop = true
                }
                is ScanEvent.OpenDocument -> navController.navigate(Routes.document(event.id)) {
                    popUpTo(Routes.HOME)
                    launchSingleTop = true
                }
                is ScanEvent.Message -> launch { snackbarHostState.showSnackbar(event.text) }
            }
        }
    }

    LaunchedEffect(historyVm) {
        historyVm.messages.collect { message ->
            launch { snackbarHostState.showSnackbar(message) }
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                scanVm = scanVm,
                historyVm = historyVm,
                snackbarHostState = snackbarHostState,
                onOpenHistory = { navController.navigate(Routes.HISTORY) { launchSingleTop = true } },
                onOpenDocument = { id -> navController.navigate(Routes.document(id)) }
            )
        }
        composable(Routes.EDIT_IMAGE) {
            EditImageScreen(
                scanVm = scanVm,
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.EDITOR) {
            EditorScreen(
                scanVm = scanVm,
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                historyVm = historyVm,
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
                onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                onScanNew = { navController.popBackStack(Routes.HOME, false) }
            )
        }
        composable(
            route = Routes.DOCUMENT,
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { entry ->
            DocumentScreen(
                recordId = entry.arguments?.getString("id").orEmpty(),
                historyVm = historyVm,
                scanVm = scanVm,
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
