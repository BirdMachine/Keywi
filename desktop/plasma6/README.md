# Keywi — Operation Flightless No More

Experimental first Linux adapter, targeting Kubuntu 26.04 / Plasma 6.6 and Qt 6's Virtual Keyboard. Android Gradle, Tasker, and app source are untouched.

## Install on a Plasma Wayland session

Requires the Qt-based `plasma-keyboard` host (the older 6.6 architecture), Python 3, and its installed layout files. Run this from the repository checkout:

```sh
python3 desktop/plasma6/install.py
```

1. Open System Settings → Keyboard → Virtual Keyboard. Select **Keywi (Experimental)**. The provider launches KDE's existing native Wayland input method; it does not use uinput, global event injection or root access.
2. Enable an English (US or UK) keyboard language in Plasma's keyboard settings. Other locales and numeric/symbol layouts remain the stock KDE layouts.
3. Touch an editable field. Use the same nine letter positions as the Android English MessagEase board. Tap or swipe the labeled directions. The third-column R key has up/down shift actions; a separate Shift key is also available.
4. If needed, select the regular Plasma Keyboard provider and restart the session to restore the prior behavior. To remove only this experiment:

```sh
python3 desktop/plasma6/install.py --uninstall
```

The installer creates a separate per-user desktop entry and copies the stock layout tree into its own data directory before replacing the English main board. It does not edit KWin config, system files, or activate the provider automatically. For a nonstandard installation, pass `--source /path/to/plasma/keyboard/layouts`. Re-run the installer after KDE layout changes. Select the stock provider before uninstalling.

## Architecture & sources

- Plasma Keyboard [v6.6.0](https://github.com/KDE/plasma-keyboard/tree/v6.6.0) owns the input panel surface, IME lifecycle, and Wayland input-method-v1 commits. Its [launcher](https://github.com/KDE/plasma-keyboard/blob/v6.6.0/src/main.cpp) respects `QT_VIRTUALKEYBOARD_LAYOUT_PATH` when `PLASMA_KEYBOARD_USE_QT_LAYOUTS=1`.
- Qt Virtual Keyboard [6.10.2 Keyboard.qml](https://github.com/qt/qtvirtualkeyboard/blob/v6.10.2/src/components/Keyboard.qml) dispatches flick gestures via the FlickKey type's press/update functions, recalculates the pending virtual key on key changes, and commits on release. Keywi's custom QML key uses this path. This does rely on Qt's implementation details, so runtime compatibility is a gate for the experiment. The newer KDE layout-package engine will need a separate adapter.
- `Board.js` is generated from Android's `ENMessagEase.kt` character cells, including shift actions. `Gesture.js` ports the restricted direction classifier from Android's `utils/Utils.kt`. The exporter also produces the versioned [portable board fixture](../../core/boards/README.md). Keeping Android as the source and checking both generated representations gives us a shared data boundary without changing Android behavior. Original upstream attribution and repository GPL licensing remain intact. No Qt or Plasma source files are bundled.
- Desktop still uses KDE's ordinary shift, symbol, space, delete, return, hide, and language controls. Core data is independent of the host; renderer and input adapter are Qt-specific. The swipe distance is a desktop-specific fraction of key size. The Android swipe-return, multitap, long press, toolbar, and advanced theme engine are not yet implemented.

## Tests

```sh
python3 desktop/plasma6/tools/export-layout.py --check
node --test desktop/plasma6/tests/gesture.test.cjs
python3 desktop/plasma6/tests/test_install.py
xvfb-run -a sh desktop/plasma6/tests/run-qt.sh
```

The first three exercise data parity, gesture resolution and install/rollback. The fourth runs a real Qt Virtual Keyboard InputPanel against a focused TextInput. It is a Qt-level integration test, not a KWin system-wide test. The experiment workflow runs independently of Android APK CI.

## Mallard acceptance checklist

- [ ] Provider selectable and returns to stock provider without logging out unexpectedly.
- [ ] Automatic touch activation/hiding and manual activation.
- [ ] Tap, all eight O flicks, restricted gestures, shift, delete, space, enter; no duplicate commits.
- [ ] Firefox native Wayland, Kate, Konsole, GTK, XWayland and Waydroid. Note unsupported applications.
- [ ] Password fields, numeric fields, focus switching and rapid taps.
- [ ] Touch, pen and mouse; portrait/landscape, fractional scale, multiple monitors.
- [ ] No Android regressions after eventual shared Kotlin core extraction.

## Next phases

Validate on Mallard and resolve failures before moving more production code. Extract a versioned action/layout schema and pure Kotlin gesture/formatter models with Android golden tests; later use the same format for custom boards, themes, kaomoji, and suggestions. A standalone compositor adapter and richer Keywi front end can follow once the native contract is proven. Tasker stays on Android. Linux scripting, desktop shortcuts, HK/TD styling, shared UI, preferences, and packaging are future work.

The target-stack CI job additionally uses Ubuntu 26.04 packages and a private
headless KWin session. Its smoke test requires the actual privileged input-method
binding, input panel surface creation and Keywi QML load to appear in the trace.
It does not simulate input across real desktop applications. Run this smoke
test only in a disposable account or container with `dbus-run-session`.

The CI runtime target is Qt 6.10.2 / Plasma 6.6 on Ubuntu 26.04; older Qt releases are not currently supported or validated.
