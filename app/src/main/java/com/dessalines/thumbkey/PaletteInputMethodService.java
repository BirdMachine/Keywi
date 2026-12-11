package com.dessalines.thumbkey;

import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.InputConnection;

/**
 * Keeps Android's nullable Java API at the service boundary. Legacy synchronous Kotlin callers
 * retain platform typing, while framework finish/destroy callbacks can observe a missing editor.
 * Do not replace a missing connection with a fake connection or throw from this getter.
 */
public abstract class PaletteInputMethodService extends InputMethodService {
    @Override
    public InputConnection getCurrentInputConnection() {
        return interceptInputConnection(super.getCurrentInputConnection());
    }

    protected abstract InputConnection interceptInputConnection(InputConnection target);
}
