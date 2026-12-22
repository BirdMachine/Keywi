# Portable Keywi board contract

The first portable representation of Keywi's nine-cell character board.
Version 1 defines the center and directional bindings and per-cell swipe mode.
It deliberately excludes Android key codes, Compose graphics, Qt keys, host
control rows, configuration storage and platform actions.

The existing Android ENMessagEase source remains authoritative while the
desktop input integration is validated. Run
`python3 desktop/plasma6/tools/export-layout.py` to regenerate the neutral JSON
and Qt-compatible JS representation. `--check` detects drift in CI.
The desktop renderer consumes the generated JS because QML's JS importer
does not need any filesystem or network loading.

Future Kotlin core work can consume the versioned schema and compare against
this fixture before migrating Android's existing board APIs. This is a
data contract, not yet a shared executable Kotlin engine. It does not replace
Android's existing custom board serialization or theme backup schema.
