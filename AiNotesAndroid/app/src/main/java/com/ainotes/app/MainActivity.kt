package com.ainotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ainotes.app.ui.screens.AiAssistantScreen
import com.ainotes.app.ui.screens.NoteEditorScreen
import com.ainotes.app.ui.screens.NotesListScreen
import com.ainotes.app.ui.screens.SettingsScreen
import com.ainotes.app.ui.theme.AiNotesTheme
import com.ainotes.app.ui.viewmodel.NotesViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as AiNotesApplication
        val factory = NotesViewModel.Factory(
            repository = app.noteRepository,
            aiService = app.aiAssistantService,
            settingsStore = app.aiSettingsStore
        )

        setContent {
            AiNotesTheme {
                val navController = rememberNavController()
                val viewModel: NotesViewModel = viewModel(factory = factory)

                NavHost(
                    navController = navController,
                    startDestination = "notes"
                ) {
                    composable("notes") {
                        NotesListScreen(
                            viewModel = viewModel,
                            onCreateNote = { navController.navigate("editor/-1") },
                            onOpenNote = { noteId -> navController.navigate("editor/$noteId") },
                            onOpenAssistant = { navController.navigate("assistant") },
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }

                    composable(
                        route = "editor/{noteId}",
                        arguments = listOf(navArgument("noteId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getLong("noteId") ?: -1L
                        NoteEditorScreen(
                            noteId = if (noteId <= 0L) null else noteId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("assistant") {
                        AiAssistantScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
