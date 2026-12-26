# Settings home: first implementation pass

This implements the first navigation slice of [#63](https://github.com/BirdMachine/Keywi/issues/63), building on the settings-architecture exploration. It does not complete the full control inventory migration.

Home now opens six directories: Appearance, Layout & keys, Typing, Sound & vibration, Tools & automation, and App & backups. Keyboard setup appears on Home when Keywi is not enabled or not selected and remains in App & backups.

Search is local to the settings UI. It searches directory labels, descriptions, section names and aliases such as matrix, rooms, haptics and battery. All words must match, regardless of case or order. Search inside a section searches the entire directory. Results open the existing page containing a control; they do not scroll to individual fields. Layout selection, settings appearance and feedback mode are the original controls. Queries are retained with the navigation entry and are not written to preferences, diagnostics, backups or a service.

The catalog is `SettingsDirectory.kt`, with searchable text in Android string resources. New directory destinations use the existing settings artwork. Existing destination strings and data stores remain intact. Appearance subpage links call `openThemeEditorPage` so named-theme edits retain the existing Custom protection.

Shared pages remain shared in this pass. Keyboard tuning still includes sizing, base palette, timing and haptics. Current-word and dictionary controls still live in Keys & groups / Actions & values, as described by the directory shortcut. Toolbar controls remain accessible through the keyboard's Quick Settings; tool-page management has its own direct directory link. Backup and restore remains the existing database export, with explicit copy that theme/media export is separate. Cloud Nest #75 is independent and must reconcile that entry when integrated.

Regression coverage includes six-section navigation, legacy search aliases, multiword matching, search across sections, no-result recovery, query retention after Back, and setup when enabled but not selected. Existing Home/Power rendering coverage follows the new App & backups path. Physical-device and large-font review remain acceptance work.

Keywi’s own handbook is the primary help destination. About retains the original Thumb-Key guide, project links and acknowledgments.
