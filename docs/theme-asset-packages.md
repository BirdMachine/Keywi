# Theme assets and portable packages

Keywi stores theme manifests and their private media under `filesDir/themes/<theme-id>/theme.json` and `filesDir/themes/<theme-id>/assets/`. Display names are metadata; stable IDs identify directories. The `custom` directory is the editing workspace. This app-private storage persists through app updates, but is removed on uninstall; export a package for a portable backup.

Images, GIFs and imported fonts are copied into Custom when picked. Copies retain their original bytes, including GIF animation. Immutable SHA-256 filenames avoid collisions. Saving a named theme copies its referenced assets into its own directory; editing that saved theme copies its assets back into Custom. Resetting Custom does not remove another theme's copies. Unreferenced assets are retained for now rather than risking existing references.

Schema 4 documents contain relative `assets/<filename>` references and optional font metadata (`asset`, `name`). Runtime backdrop/font preferences resolve those references to private files. Current/unfinished-word chip background and text/outline highlight colors are stored alongside suggestion-lozenge appearance. Older themes retain their dark current-word background and the existing highlight choice when no highlight field is present. Geometry and character-layout settings remain independent of theme documents.

Schema 4 also stores `accentFeedback`: ordered color frames, fade duration in milliseconds and the drag-trail toggle. Saving or updating captures the live feedback settings; applying restores them, including a zero duration (disabled). Older themes without this field leave the existing feedback unchanged. Per-action GIF/PNG typing overlays remain separate from theme packages.

Saved user themes can be updated in place or deleted after confirmation. Save as checks trimmed names without case sensitivity and requires explicit confirmation to overwrite one matching saved theme; built-in names are protected. Updating keeps the stable theme ID. Deleting the active theme switches to the existing Custom without replacing its edits, and removes only the deleted theme's asset directory and any legacy migration backup. Custom and built-in themes cannot be deleted.

Export produces one `.keywi-theme.zip` containing `theme.json` and all referenced media/fonts. Import extracts into staging, validates paths, asset availability, font validity and size limits, then adds a new inactive library entry. Explicit Apply activates the selected entry; Custom and the active theme are untouched during UI import. Legacy engine import APIs still target Custom for automation compatibility. A rejected package leaves the existing Custom manifest and active theme intact. Unknown entries, path traversal, external media references in ZIP manifests, duplicate entries and missing assets are rejected. Limits: 64 archive entries, 64 MiB per asset, 128 MiB total unpacked package, 1 MiB manifest.

Legacy JSON themes without assets continue to import. Legacy JSON containing readable external content URIs is copied into Custom; an asset-backed JSON containing relative references requires its ZIP package. Existing flat theme JSON files migrate into per-theme directories. Original flat files remain as migration backups. Because fonts were previously global, migration snapshots the currently selected font for legacy themes; it cannot reconstruct historical font choices.

Unreadable legacy media references are retained and reported in Theme Manager. Opening the editor still works so a missing image/GIF/font can be replaced. Missing assets prevent exporting an incomplete package. Keywi cannot recover a source file that was already deleted or whose provider permission was revoked before migration.


## File-picker and feedback scope

Theme manager exports through `ActivityResultContracts.CreateDocument("application/zip")` and imports through `OpenDocument`. The user chooses a document location; providers such as Drive are supplied by Android and installed apps. This is provider access, not cloud sync. Export currently reports success without a destination label or an immediate share action.

`ThemeDocument` schema 4 serializes key-flash/fade/trail settings through `accentFeedback`. `ActionSoundPreferences`, typing-overlay preferences and geometry/layout remain separate. A portable theme does not capture a complete keyboard setup. Legacy schema 3 packages leave existing feedback settings unchanged.

## Selective export and layering (schema 5)

The Saved themes export dialog starts with all eight groups checked: keyboard background, toolbar, keys, suggestions, font, accent feedback, sounds, and keypress GIF effects. Omitted settings and their assets are not written. The ZIP manifest declares `includedGroups`; a present group is atomic, so disabled effects, empty lists, and a null system-default font are explicit choices.

Import offers Complete theme (Keywi defaults for missing groups) and Apply over current (take a copy of active settings, then replace only selected groups). Both create a new independent saved theme, never activate it or overwrite Custom. Users can select Apply and undo their last application from the manager. Existing full JSON/ZIP documents and automation entry points retain their old behavior, including legacy themes leaving global sound/GIF settings alone.

Only included referenced media is copied. Imported effects are stored with the library theme; activation makes content-addressed app-owned live copies under `configuration-media` so later deletion of the saved theme cannot break feedback. This is the same private media root anticipated by Cloud Nest; live OAuth and cross-device restore still require independent acceptance testing. The format is bounded by existing ZIP size/entry limits plus sound and effect asset size limits. No clipboard, dictionary, credentials, power mode or global feedback master settings are exported.
