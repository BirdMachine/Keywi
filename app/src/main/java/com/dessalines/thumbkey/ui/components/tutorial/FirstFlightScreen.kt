package com.dessalines.thumbkey.ui.components.tutorial

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.R

/** Text samples, not gesture assignments: any active frame, layout, or input method can be used. */
internal enum class FirstFlightTask(
    @StringRes val title: Int,
    @StringRes val prompt: Int,
    val seed: String,
    val target: String,
) {
    LETTERS(R.string.first_flight_type_title, R.string.first_flight_type_prompt, "", "kiwi"),
    SPACE(R.string.first_flight_space_title, R.string.first_flight_space_prompt, "", "kiwi fly"),
    DELETE(R.string.first_flight_delete_title, R.string.first_flight_delete_prompt, "kiwix", "kiwi"),
    ;

    fun matches(text: String): Boolean = text.equals(target, ignoreCase = true)
}

/** Optional in-app reference and live typing practice. No IME configuration or text persistence. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirstFlightScreen(onExit: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val task = FirstFlightTask.entries.getOrNull(index)
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun moveTo(next: Int) {
        focus.clearFocus()
        keyboard?.hide()
        index = next
    }
    fun exit() {
        focus.clearFocus()
        keyboard?.hide()
        onExit()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.first_flight_title)) },
                actions = {
                    TextButton(onClick = ::exit, modifier = Modifier.testTag("first-flight-exit")) {
                        Text(stringResource(R.string.first_flight_exit))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.first_flight_intro), style = MaterialTheme.typography.bodyLarge)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.first_flight_reference),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(R.string.first_flight_reference_me))
                    Text(stringResource(R.string.first_flight_reference_hk))
                    Text(stringResource(R.string.first_flight_reference_tools))
                }
            }
            Text(
                stringResource(R.string.first_flight_practice),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (task != null) {
                Text(stringResource(R.string.first_flight_privacy), style = MaterialTheme.typography.bodyMedium)
                key(task) {
                    PracticeExercise(
                        task = task,
                        number = index + 1,
                        onNext = { moveTo(index + 1) },
                    )
                }
            } else {
                Text(
                    stringResource(R.string.first_flight_complete),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.first_flight_complete_body))
                Button(onClick = ::exit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.first_flight_done))
                }
                OutlinedButton(onClick = { moveTo(0) }, modifier = Modifier.fillMaxWidth().testTag("first-flight-replay")) {
                    Text(stringResource(R.string.first_flight_replay))
                }
            }
        }
    }
}

@Composable
private fun PracticeExercise(task: FirstFlightTask, number: Int, onNext: () -> Unit) {
    // Deliberately not rememberSaveable: only the lesson position survives recreation.
    var draft by remember { mutableStateOf(TextFieldValue(task.seed, TextRange(task.seed.length))) }
    val matched = task.matches(draft.text)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.first_flight_step, number, FirstFlightTask.entries.size), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(task.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(task.prompt, task.target))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().testTag("first-flight-field"),
                label = { Text(stringResource(R.string.first_flight_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                ),
            )
            if (matched) {
                Text(
                    stringResource(R.string.first_flight_match),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(onClick = onNext, enabled = matched, modifier = Modifier.fillMaxWidth().testTag("first-flight-next")) {
                Text(stringResource(R.string.first_flight_next))
            }
            TextButton(
                onClick = { draft = TextFieldValue(task.seed, TextRange(task.seed.length)) },
                modifier = Modifier.fillMaxWidth().testTag("first-flight-reset"),
            ) { Text(stringResource(R.string.first_flight_reset)) }
            TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth().testTag("first-flight-skip")) {
                Text(stringResource(R.string.first_flight_skip))
            }
        }
    }
}
