package com.dessalines.thumbkey

import android.app.Application
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.db.AppSettingsRepository
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.db.AppSettingsViewModelFactory
import com.dessalines.thumbkey.db.ClipboardDB
import com.dessalines.thumbkey.db.ClipboardRepository
import com.dessalines.thumbkey.diagnostics.KeywiDiagnostics
import com.dessalines.thumbkey.ui.components.keyboard.ToolPageSettingsDestination
import com.dessalines.thumbkey.ui.components.keyboard.StarterThemePreferences
import com.dessalines.thumbkey.ui.components.settings.advancedinput.ToolPageManagerScreen
import com.dessalines.thumbkey.ui.components.settings.GemSettingsTheme
import com.dessalines.thumbkey.ui.components.settings.SettingsScreen
import com.dessalines.thumbkey.ui.components.settings.TaskerThemeSettingsScreen
import com.dessalines.thumbkey.ui.components.settings.about.AboutScreen
import com.dessalines.thumbkey.ui.components.settings.advancedinput.AdvancedCharactersScreen
import com.dessalines.thumbkey.ui.components.settings.advancedinput.AdvancedInputScreen
import com.dessalines.thumbkey.ui.components.settings.advancedinput.ContextEngineScreen
import com.dessalines.thumbkey.ui.components.settings.backupandrestore.BackupAndRestoreScreen
import com.dessalines.thumbkey.ui.components.settings.behavior.BehaviorScreen
import com.dessalines.thumbkey.ui.components.settings.clipboard.ClipboardSettingsScreen
import com.dessalines.thumbkey.ui.components.settings.debug.AdvancedDebugScreen
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.AdvancedLookAndFeelScreen
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.LookAndFeelScreen
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.ThemeManagerScreen
import com.dessalines.thumbkey.ui.components.settings.modifykeys.AdvancedKeyWordSelectionScreen
import com.dessalines.thumbkey.ui.components.settings.modifykeys.ModifyKeysScreen
import com.dessalines.thumbkey.ui.components.settings.other.OtherSettingsScreen
import com.dessalines.thumbkey.ui.components.settings.power.AdvancedPowerOptionsScreen
import com.dessalines.thumbkey.ui.components.settings.usesGemSettingsTheme
import com.dessalines.thumbkey.ui.components.setup.SetupScreen
import com.dessalines.thumbkey.ui.components.tutorial.TutorialScreen
import com.dessalines.thumbkey.ui.theme.ThumbkeyTheme
import com.dessalines.thumbkey.utils.ANIMATION_SPEED
import com.dessalines.thumbkey.utils.getImeNames
import splitties.systemservices.inputMethodManager

class ThumbkeyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        KeywiDiagnostics.install(this)
    }

    private val database by lazy { AppDB.getDatabase(this) }
    private val clipboardDatabase by lazy { ClipboardDB.getDatabase(this) }
    val appSettingsRepository by lazy { AppSettingsRepository(database.appSettingsDao()) }
    val clipboardRepository by lazy {
        ClipboardRepository(clipboardDatabase.clipboardItemDao(), database.appSettingsDao())
    }
}

class MainActivity : AppCompatActivity() {
    private val appSettingsViewModel: AppSettingsViewModel by viewModels {
        AppSettingsViewModelFactory((application as ThumbkeyApplication).appSettingsRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        KeywiDiagnostics.event("UI", "MainActivity created")
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val settings by appSettingsViewModel.appSettings.observeAsState()
            val ctx = LocalContext.current
            val imeNames = ctx.getImeNames()
            val thumbkeyEnabled = inputMethodManager.enabledInputMethodList.any { imeNames.contains(it.id) }
            val selectedName = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            val thumbkeySelected = imeNames.contains(selectedName)
            val startDestination by remember {
                mutableStateOf(if (!thumbkeyEnabled || StarterThemePreferences.pending(ctx)) "setup" else intent.extras?.getString("startRoute") ?: "settings")
            }

            ThumbkeyTheme(settings = settings) {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(ANIMATION_SPEED)) },
                    exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(ANIMATION_SPEED)) },
                    popEnterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(ANIMATION_SPEED),
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(ANIMATION_SPEED),
                        )
                    },
                ) {
                    composable("setup") { SetupScreen(navController, thumbkeyEnabled, thumbkeySelected) }
                    listOf("tutorial" to "choose", "tutorialWizard" to "wizard").forEach { (route, mode) ->
                        composable(route) {
                            TutorialScreen(
                                initialMode = mode,
                                onOpenSettings = { destination -> navController.navigate(destination) },
                                onExit = {
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate("settings") {
                                            popUpTo(route) { inclusive = true }
                                        }
                                    }
                                },
                            )
                        }
                    }
                    gemSettingsDestination(
                        "settings",
                    ) { SettingsScreen(navController, appSettingsViewModel, thumbkeyEnabled, thumbkeySelected) }
                    com.dessalines.thumbkey.ui.components.settings.SettingsSection.entries.forEach { section ->
                        gemSettingsDestination(section.route) {
                            SettingsScreen(navController, appSettingsViewModel, thumbkeyEnabled, thumbkeySelected, section)
                        }
                    }
                    gemSettingsDestination("lookAndFeel") { LookAndFeelScreen(navController, appSettingsViewModel) }
                    gemSettingsDestination("advancedBoards") {
                        com.dessalines.thumbkey.ui.components.settings.boards
                            .AdvancedBoardManagementScreen(navController)
                    }
                    gemSettingsDestination("gemCuts") {
                        com.dessalines.thumbkey.ui.components.settings
                            .GemCutSettingsScreen(navController, appSettingsViewModel)
                    }
                    gemSettingsDestination(
                        "typingOverlay",
                    ) {
                        com.dessalines.thumbkey.ui.components.settings.boards
                            .TypingOverlaySettingsScreen(navController)
                    }
                    gemSettingsDestination("keypressEffects") {
                        com.dessalines.thumbkey.ui.components.settings
                            .KeypressEffectsScreen(navController)
                    }
                    gemSettingsDestination("keypressSounds") {
                        com.dessalines.thumbkey.ui.components.settings
                            .KeypressSoundSettingsScreen(navController)
                    }
                    gemSettingsDestination("advancedLookAndFeel") { ThemeManagerScreen(navController) }
                    gemSettingsDestination("taskerThemeUpdates") { TaskerThemeSettingsScreen(navController) }
                    gemSettingsDestination("advancedLookAndFeelEditor") { AdvancedLookAndFeelScreen(navController) }
                    com.dessalines.thumbkey.ui.components.settings.lookandfeel.ThemeEditorPage.entries.forEach { page ->
                        gemSettingsDestination(page.route) {
                            com.dessalines.thumbkey.ui.components.settings.lookandfeel.ThemeEditorPageScreen(navController, page)
                        }
                    }
                    gemSettingsDestination("advancedKeyWordSelection") { AdvancedKeyWordSelectionScreen(navController, appSettingsViewModel) }
                    gemSettingsDestination("behavior") { BehaviorScreen(navController, appSettingsViewModel) }
                    gemSettingsDestination("advancedInput") { AdvancedInputScreen(navController) }
                    gemSettingsDestination("contextEngine") { ContextEngineScreen() }
                    gemSettingsDestination("advancedCharacters") { AdvancedCharactersScreen() }
                    ToolPageSettingsDestination.entries.forEach { destination ->
                        gemSettingsDestination(destination.route) { ToolPageManagerScreen(initialSection = destination.section) }
                    }
                    gemSettingsDestination("advancedPowerOptions") { AdvancedPowerOptionsScreen(navController) }
                    gemSettingsDestination("advancedDebug") { AdvancedDebugScreen(navController) }
                    gemSettingsDestination("clipboardSettings") {
                        ClipboardSettingsScreen(
                            navController,
                            appSettingsViewModel,
                            (application as ThumbkeyApplication).clipboardRepository,
                        )
                    }
                    gemSettingsDestination("modifyKeys") { ModifyKeysScreen(navController, appSettingsViewModel) }
                    gemSettingsDestination("about") { AboutScreen(navController) }
                    gemSettingsDestination("backupAndRestore") { BackupAndRestoreScreen(navController, appSettingsViewModel) }
                    gemSettingsDestination("otherSettings") { OtherSettingsScreen(navController, appSettingsViewModel) }
                }
            }
        }
    }
}

/** Each destination keeps its own chrome throughout enter/exit animations. */
private fun NavGraphBuilder.gemSettingsDestination(
    route: String,
    content: @Composable () -> Unit,
) {
    composable(route) {
        GemSettingsTheme(
            usesGemSettingsTheme(route),
            route = route,
            dripEnabled =
                com.dessalines.thumbkey.ui.components.settings
                    .usesSettingsDrip(route),
            content = content,
        )
    }
}
