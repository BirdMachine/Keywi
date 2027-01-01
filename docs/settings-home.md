# Settings home: first implementation pass

This implements the first navigation slice of [#63](https://github.com/BirdMachine/Keywi/issues/63), building on the settings-architecture exploration. It does not complete the full control inventory migration.

Home now opens six directories: Appearance, Layout & keys, Typing, Sound & vibration, Tools & automation, and App & backups. Keyboard setup appears on Home when Keywi is not enabled or not selected and remains in App & backups.

Search is local to the settings UI. It searches directory labels, descriptions, section names and aliases such as matrix, rooms, haptics and battery. All words must match, regardless of case or order. Search inside a section searches the entire directory. Results open the existing page containing a control; they do not scroll to individual fields. Layout selection, settings appearance and feedback mode are the original controls. Queries are retained with the navigation entry and are not written to preferences, diagnostics, backups or a service.

The catalog is `SettingsDirectory.kt`, with searchable text in Android string resources. New directory destinations use the existing settings artwork. Existing destination strings and data stores remain intact. Appearance subpage links call `openThemeEditorPage` so named-theme edits retain the existing Custom protection.

Shared pages remain shared where useful. The original keyboard-tuning hub links to the focused owners described below. Current-word, optional spelling corrections and dictionary controls live in Keys & groups / Actions & values. Correction chip appearance lives in Appearance / Suggestion bar. Toolbar controls remain accessible through the keyboard's Quick Settings; tool-page management has its own direct directory link. Typing / Field adaptation also contains the configurable inline emoji and formatter rail triggers. App & backups / Backup and restore contains [Cloud Nest](guide/cloud-nest-webdav.md) portable archives and on-demand WebDAV / Nextcloud sync, alongside the legacy database-only export. Settings search recognizes Cloud Nest, WebDAV, formatter trigger, spelling and First flight.

Regression coverage includes six-section navigation, legacy search aliases, multiword matching, search across sections, no-result recovery, query retention after Back, and setup when enabled but not selected. Existing Home/Power rendering coverage follows the new App & backups path. Physical-device and large-font review remain acceptance work.

Keywi’s own handbook is the primary help destination. About retains the original Thumb-Key guide, project links and acknowledgments.

## Second pass — separate tuning owners and frame capabilities

The legacy `lookAndFeel` route is now a shortcut directory rather than one long
mixed editor. Existing callers can still reach all the original controls. The
six doors and Gem Studio chrome stay in place.

- Appearance: Display & base palette; Labels & base key shape.
- Layout & keys: Size & position (ME-Like sizing, gap, placement and offset).
- Typing: Timing & editor.
- Sound & vibration: Vibration, with the existing feedback-mode control reached
  through its own Sound directory entry.

Each of the 21 Room-backed controls writes exactly its own persisted column.
The former broad update remains available for compatibility but the focused
pages no longer use it. No preference keys, database schema, theme data, saved
keyboard mappings, or existing route strings change. The same controls and
ranges remain; name/theme editing continues through the existing guarded
Advanced theme editor. Control legends continue using their own preference.

`FacetCapability` describes the two live frame hosts, not an individual's active
layout. ME-Like supports swipe mappings, layout choice, custom boards, Tool Deck,
and geometry tuning. HK-Like has its own tap-based rows and desktop-control
layer, with fixed measured sizing. It does not currently host the ME tool
deck, swipe definitions or custom boards. Both have layers and tap actions.
Do not require a specific direction or tool merely because its frame supports
it: Flight School must additionally resolve the current layout, assignment,
enabled options, and actual tool-page configuration. TD/Tondo layout names are
not additional registered frames. No changes to the live IME in this slice.

Validation: narrow-write Room regression, focused route/search regressions,
and capability tests. Physical-device and accessibility review remain needed.
