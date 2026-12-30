package com.dessalines.thumbkey.ui.components.setup

import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.ui.components.keyboard.StarterThemePreferences
import com.dessalines.thumbkey.ui.components.tutorial.TutorialPreferences
import com.dessalines.thumbkey.utils.SimpleTopAppBar
import com.dessalines.thumbkey.utils.TAG
import splitties.systemservices.inputMethodManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    navController: NavController,
    thumbkeyEnabled: Boolean,
    thumbkeySelected: Boolean,
) {
    Log.d(TAG, "Got to setup activity")

    val snackbarHostState = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var starterPending by rememberSaveable { mutableStateOf(StarterThemePreferences.pending(ctx)) }
    var starterError by rememberSaveable { mutableStateOf<String?>(null) }

    val spacing = 16.dp

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SimpleTopAppBar(
                text = stringResource(R.string.setup_thumbkey),
                navController = navController,
                showBack = false,
            )
        },
        content = { padding ->
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing),
                modifier =
                    Modifier
                        .padding(padding)
                        .padding(horizontal = spacing)
                        .verticalScroll(rememberScrollState()),
            ) {
                if (starterPending) {
                    StarterThemeGallery(
                        onChoose = { id ->
                            runCatching { StarterThemePreferences.finish(ctx, id) }
                                .onSuccess { starterPending = false; starterError = null }
                                .onFailure { starterError = "Couldn't apply that theme. Please try again or keep the current look." }
                        },
                    )
                    starterError?.let { Text(it) }
                }
                if (!thumbkeyEnabled) {
                    Button(modifier = Modifier.fillMaxWidth(), onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    }) {
                        Text(stringResource(R.string.enable_thumbkey))
                    }
                }
                if (!thumbkeySelected) {
                    Button(modifier = Modifier.fillMaxWidth(), onClick = {
                        inputMethodManager.showInputMethodPicker()
                    }) {
                        Text(stringResource(R.string.select_thumbkey))
                    }
                }
                Button(modifier = Modifier.fillMaxWidth(), enabled = !starterPending, onClick = {
                    if (TutorialPreferences.seen(ctx)) {
                        navController.navigate("settings")
                    } else {
                        navController.navigate("tutorial") {
                            popUpTo("setup") { inclusive = true }
                        }
                    }
                }) {
                    Text(stringResource(R.string.finish_setup))
                }
            }
        },
    )
}
