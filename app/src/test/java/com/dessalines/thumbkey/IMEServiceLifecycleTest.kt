package com.dessalines.thumbkey

import android.app.Application
import com.dessalines.thumbkey.ui.components.keyboard.PaletteSearchCapture
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class IMEServiceLifecycleTest {
    @After
    fun releaseSearch() {
        PaletteSearchCapture.release(clear = true)
    }

    @Test
    fun frameworkFinishInputAcceptsMissingEditorConnection() {
        val service = Robolectric.buildService(IMEService::class.java).get()
        assertNull(service.currentInputConnection)
        // Android invokes this from service teardown even without an active editor.
        service.onFinishInput()
        assertNull(service.activeInputConnectionOrNull())
    }

    @Test
    fun paletteSearchDoesNotInventAConnectionDuringTeardown() {
        val service = Robolectric.buildService(IMEService::class.java).get()
        PaletteSearchCapture.activate()
        assertNull(service.currentInputConnection)
        service.onFinishInput()
        assertNull(service.activeInputConnectionOrNull())
    }
}
