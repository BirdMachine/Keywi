package com.dessalines.thumbkey.db

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TuningFieldTest {
    @Test
    fun everyTuningWritePreservesAllOtherSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDB::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.openHelper.writableDatabase.execSQL("INSERT INTO AppSettings (id) VALUES (1)")
            // Non-default unrelated data makes accidental broad writes visible.
            db.openHelper.writableDatabase.execSQL(
                "UPDATE AppSettings SET sound_on_tap = 1, backdrop_enabled = 1, auto_capitalize = 0 WHERE id = 1",
            )
            val dao = db.appSettingsDao()
            val repo = AppSettingsRepository(dao)
            val baseline = requireNotNull(dao.getSettingsSync())
            var expected = baseline
            repo.updateTuningField(TuningField.THEME, 1)
            expected = expected.copy(theme = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.THEME_COLOR, 2)
            expected = expected.copy(themeColor = 2)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.POSITION, 2)
            expected = expected.copy(position = 2)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.POSITION_PADDING, -17)
            expected = expected.copy(positionPadding = -17)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.HIDE_LETTERS, 1)
            expected = expected.copy(hideLetters = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.HIDE_SYMBOLS, 1)
            expected = expected.copy(hideSymbols = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.IGNORE_BOTTOM_PADDING, 1)
            expected = expected.copy(ignoreBottomPadding = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.SHOW_TOAST_ON_LAYOUT_SWITCH, 0)
            expected = expected.copy(showToastOnLayoutSwitch = 0)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.DISABLE_FULLSCREEN_EDITOR, 0)
            expected = expected.copy(disableFullscreenEditor = 0)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.AUTO_SIZE_KEYS, 1)
            expected = expected.copy(autoSizeKeys = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.KEY_WIDTH, 75)
            expected = expected.copy(keyWidth = 75)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.NON_SQUARE_KEYS, 1)
            expected = expected.copy(nonSquareKeys = 1)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.KEY_HEIGHT, 81)
            expected = expected.copy(keyHeight = 81)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.KEY_PADDING, 3)
            expected = expected.copy(keyPadding = 3)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.KEY_BORDER_WIDTH, 7)
            expected = expected.copy(keyBorderWidth = 7)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.KEY_RADIUS, 12)
            expected = expected.copy(keyRadius = 12)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.PUSHUP_SIZE, 22)
            expected = expected.copy(pushupSize = 22)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.ANIMATION_SPEED, 100)
            expected = expected.copy(animationSpeed = 100)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.ANIMATION_HELPER_SPEED, 105)
            expected = expected.copy(animationHelperSpeed = 105)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.VIBRATE_ON_TAP, 0)
            expected = expected.copy(vibrateOnTap = 0)
            assertEquals(expected, dao.getSettingsSync())
            repo.updateTuningField(TuningField.VIBRATE_ON_SLIDE, 0)
            expected = expected.copy(vibrateOnSlide = 0)
            assertEquals(expected, dao.getSettingsSync())
            assertNotEquals(baseline, expected)
            assertEquals(1, expected.soundOnTap)
            assertEquals(1, expected.backdropEnabled)
        } finally {
            db.close()
        }
    }
}
