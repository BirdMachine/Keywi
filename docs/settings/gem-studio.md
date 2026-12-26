# Gem Studio: settings visual consistency

This pass is **visual only**. It does not reorganize the six section entries,
change theme-package groups, change keyboard/gesture mappings, or write the
active keyboard theme. The existing home header, directory preference finish,
Gem settings base colors, gradient texture and keyboard artwork pipeline remain
unchanged. No new textures, noise shaders or extra media decoders are introduced.

## Route coverage and exceptions

- **Home + six sections:** existing finish retained. Section identity is
  optional; the home itself has no accent owner.
- **Appearance:** Theme Manager, Advanced themes, five theme subpages, action
  artwork/effects retain their current artwork presentation.
- **Layout:** Gem cuts, Keyboard tuning, Keys & groups, Custom boards and Raw key
  YAML now share the route-level artwork and chrome. Gem cuts still hosts the
  real keyboard preview under `LocalKeyboardPreviewColorScheme`, separate from
  settings colors. The Matrix is a selection diagram, not a keyboard preview;
  it retains a dark terminal-green grid, monospace metadata and actual layout/
  key selections, while its outer cards, buttons, chips, switch and input
  controls follow the surrounding Gem chrome.
- **Typing:** Gestures, Context engine, Clipboard, Hardware keyboard, legacy
  Advanced input share the same chrome.
- **Sound:** Sounds & sound packs and the legacy Keypress effects link use the
  active artwork. No sound pack content or feedback preference changes.
- **Tools:** Tool pages & palettes and Tasker theme updates get shared chrome.
  Existing internal collection management/reorder behavior is unchanged.
- **App:** Power, Backup & restore, Diagnostics and About keep their current
  destinations and use the shared artwork.
- **Setup** remains independently themed and does not load settings artwork.
- **Explicit exceptions:** keyboard preview colors, swatches/gradient editors,
  diagnostics/error colors, destructive controls and the Matrix's terminal
  diagram still carry their functional colors. Follow keyboard off retains clean
  settings without artwork; Desperate retains basic chrome and does not decode
  or animate artwork. Other modes keep the existing optical-effects gates.

## Section color accents

New toggle in the existing App → Settings appearance control group, off by
default. When enabled with Follow keyboard on, it uses actual distinct chromatic
gradient stops in the keyboard border/backdrop. Solid and monochrome palettes
are not assigned invented hues. Only the raised surface, subtle rim and readable
accent are adjusted. Wallpaper/background, text, active keyboard and preview
palette remain as-is. Text contrast is checked against the tinted surface and
light/dark artwork composites. Disabled or absent preference uses the original
palette exactly.

## Verification

- Existing route isolation, settings artwork and key editor retained-state
  regressions are updated for the approved newly themed routes.
- `GemStudioTest`: actual-route inventory; monochrome and contrast tests; narrow
  320dp Matrix editor interactions with screenshots for Style, Actions, clean
  light and Desperate; verifies keyboard theme stores unchanged.
- Review generated `build/outputs/color-review/gem-studio-matrix-*.png` from CI.
  Physical-device artwork, large-font sizing and scrolling should be checked on
  Magpie after the integrated Dev APK is available.
