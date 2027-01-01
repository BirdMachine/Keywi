package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.inputcontext.ContextEnginePolicy
import com.dessalines.thumbkey.inputcontext.ContextEngineSettings
import com.dessalines.thumbkey.inputcontext.InputContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SpellingEntryPointTest {
    private val context: Application get() = ApplicationProvider.getApplicationContext()

    @Test
    fun actualBundledAssetAndCandidateStreamAreOptIn() {
        assertFalse(SuggestionPreferences.correctionsEnabled(context))
        assertTrue(KeywiSuggestionEngine.candidates(context, "teh", "teh", false).none { it.kind == CandidateKind.CORRECTION })
        SuggestionPreferences.setCorrectionsEnabled(context, true)
        assertTrue(SuggestionPreferences.correctionsEnabled(context))
        assertTrue(KeywiSuggestionEngine.candidates(context, "teh", "teh", true).contains(SuggestionCandidate("the", CandidateKind.CORRECTION)))
        assertTrue(KeywiSuggestionEngine.candidates(context, "the", "the", true).any { it.kind == CandidateKind.COMPLETION && it.text.startsWith("the") })
        KeywiPersonalDictionary.add(context, "teh")
        assertTrue(KeywiSuggestionEngine.candidates(context, "teh", "teh", true).none { it.kind == CandidateKind.CORRECTION })
    }

    @Test
    fun correctionPolicyIsStrictEvenWithSensitiveSuppressionDisabled() {
        fun allowed(type: Int, options: Int = 0): Boolean {
            val field = InputContext.fromEditorInfo(EditorInfo().apply {
                inputType = type
                imeOptions = options
            })
            return spellingAllowed(field, ContextEnginePolicy.evaluate(field, ContextEngineSettings(suppressSensitiveSuggestions = false)))
        }
        assertTrue(allowed(InputType.TYPE_CLASS_TEXT))
        assertFalse(allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD))
        assertFalse(allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertFalse(allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI))
        assertFalse(allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS))
        assertFalse(allowed(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
        assertFalse(allowed(InputType.TYPE_CLASS_NUMBER))
    }

    @Test
    fun correctionPaletteSurvivesPreferencesAndThemeDocuments() {
        val custom = SuggestionLozengeThemePreferences.load(context).copy(
            correctionTextColor = Color.Magenta,
            correctionBorderColor = Color.Yellow,
            correctionFillColor = Color.Blue,
        )
        SuggestionLozengeThemePreferences.save(context, custom)
        assertEquals(custom, SuggestionLozengeThemePreferences.load(context))
        val theme = ThemeEngine.captureCurrentWithEffects(context, "Correction colors")
        val decoded = ThemeEngine.decode(ThemeEngine.export(theme)).getOrThrow()
        assertEquals(custom, decoded.suggestionLozenges)
    }
}
