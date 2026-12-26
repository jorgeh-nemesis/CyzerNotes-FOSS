package com.cyzer.cyzernotes

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cyzer.cyzernotes.ui.lock.LockScreen
import com.cyzer.cyzernotes.ui.lock.LockViewModel
import com.cyzer.cyzernotes.ui.dashboard.DashboardScreen
import com.cyzer.cyzernotes.ui.editor.NoteEditorScreen
import com.cyzer.cyzernotes.ui.groups.GroupManagementScreen
import com.cyzer.cyzernotes.ui.trash.TrashScreen
import com.cyzer.cyzernotes.ui.settings.SettingsScreen
import com.cyzer.cyzernotes.ui.theme.CyzerNotesTheme
import com.cyzer.cyzernotes.ui.theme.CyzerColors
import com.cyzer.cyzernotes.ui.theme.GlassBackdropController
import com.cyzer.cyzernotes.ui.theme.GlassWindowBlurRadius
import com.cyzer.cyzernotes.ui.theme.LocalGlassBackdropController
import com.cyzer.cyzernotes.ui.theme.cyzerAmbientBackground
import com.cyzer.cyzernotes.ui.theme.rememberGlassEnabled
import com.cyzer.cyzernotes.util.LanguageManager
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.util.stringsForLanguage
import androidx.compose.runtime.CompositionLocalProvider

// FragmentActivity (a ComponentActivity) is required by androidx.biometric's BiometricPrompt.
class MainActivity : FragmentActivity() {
    private val pendingNoteId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNoteId.value = intent?.getStringExtra("note_id")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CyzerNotesTheme {
                val langManager = remember { 
                    try { LanguageManager.get(applicationContext) } catch (e: Exception) { null } 
                }
                
                var language by remember { 
                    mutableStateOf(langManager?.language ?: "en") 
                }
                
                val strings = remember(language) { stringsForLanguage(language) }
                val glassBackdrop = remember { GlassBackdropController() }
                val glassEnabled = rememberGlassEnabled()
                // Blur our own content while a glass dialog/sheet/menu is open;
                // those windows stay translucent so the blurred screen shows
                // through. Older devices get flat surfaces and no blur.
                val blurModifier = if (glassEnabled && glassBackdrop.activeCount > 0) {
                    Modifier.blur(GlassWindowBlurRadius, GlassWindowBlurRadius)
                } else {
                    Modifier
                }

                fun toggleLanguage() {
                    langManager?.toggle()
                    language = langManager?.language ?: "en"
                }

                CompositionLocalProvider(
                    LocalStrings provides strings,
                    LocalGlassBackdropController provides glassBackdrop
                ) {
                    val lockViewModel: LockViewModel = viewModel()
                    var isUnlocked by remember { mutableStateOf(!lockViewModel.isLockEnabled) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurModifier)
                            .cyzerAmbientBackground()
                    ) {
                        if (!isUnlocked) {
                            LockScreen(
                                viewModel = lockViewModel,
                                onUnlocked = { isUnlocked = true },
                                onToggleLanguage = { toggleLanguage() }
                            )
                        } else {
                            val navController = rememberNavController()
                            LaunchedEffect(pendingNoteId.value, isUnlocked) {
                                val noteId = pendingNoteId.value
                                if (isUnlocked && !noteId.isNullOrBlank()) {
                                    pendingNoteId.value = null
                                    navController.navigate("editor/$noteId")
                                }
                            }
                            NavHost(
                                navController = navController,
                                startDestination = "dashboard",
                                enterTransition = {
                                    fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 14 }
                                },
                                exitTransition = { fadeOut(tween(150)) },
                                popEnterTransition = { fadeIn(tween(220)) },
                                popExitTransition = {
                                    fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { it / 14 }
                                }
                            ) {
                                composable("dashboard") {
                                    DashboardScreen(
                                        onNoteClick = { noteId -> navController.navigate("editor/$noteId") },
                                        onCreateNew = { folderId ->
                                            val route = if (folderId != null) "editor/new?folderId=$folderId" else "editor/new"
                                            navController.navigate(route)
                                        },
                                        onManageGroups = { navController.navigate("groups") },
                                        onSettings = { navController.navigate("settings") },
                                        onToggleLanguage = { toggleLanguage() },
                                        onTrash = { navController.navigate("trash") }
                                    )
                                }
                                composable("trash") {
                                    TrashScreen(onBack = { navController.popBackStack() })
                                }
                                composable(
                                    route = "editor/{noteId}?folderId={folderId}",
                                    arguments = listOf(
                                        navArgument("noteId") { type = NavType.StringType },
                                        navArgument("folderId") {
                                            type = NavType.StringType
                                            nullable = true
                                            defaultValue = null
                                        }
                                    )
                                ) { backStackEntry ->
                                    val noteId = backStackEntry.arguments?.getString("noteId") ?: "new"
                                    val folderIdString = backStackEntry.arguments?.getString("folderId")
                                    val folderId = folderIdString?.toLongOrNull()
                                    NoteEditorScreen(
                                        noteId = if (noteId == "new") null else noteId,
                                        folderId = folderId,
                                        onSave = { navController.popBackStack() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("groups") {
                                    GroupManagementScreen(onBack = { navController.popBackStack() })
                                }
                                composable("settings") {
                                    SettingsScreen(onBack = { navController.popBackStack() })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNoteId.value = intent.getStringExtra("note_id")
    }
}
