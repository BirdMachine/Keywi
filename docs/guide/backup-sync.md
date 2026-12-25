# Backup & Sync

Keywi's settings database, preference files and theme library have independent
persistence. The old database ZIP covers the Room settings row only. Theme ZIPs
carry an individual theme, including its appearance, font and media. Keep both
legacy entry points available for existing backups.

The portable format stores a versioned manifest of records, keyed by stable
category and object identifiers. A revision points to immutable manifest data.
Large theme packages are addressed by their SHA-256 and are uploaded before the
manifest that references them. A missing or damaged payload blocks application.
Built-in themes are supplied by the app.

The settings row remains the shared value. Sparse device overrides live in
installation-private storage and are resolved at the keyboard boundary. The
installation ID, name, provider connection and overrides stay out of portable
backups. Device settings survive applying a shared configuration.

Only explicitly registered settings can enter the portable configuration.
Clipboard data, keyboard input, learned suggestions, recently typed kaomoji,
credentials, diagnostics and runtime state are excluded. Custom key mappings,
boards, tool actions and search URLs can contain messages or secrets. The
sensitive configuration switch controls their inclusion. Review these values
before enabling the switch or sharing an export.

## On the device

Open **Settings → App & backups → Backup & Sync**. Export, share, import and view recovery
history with or without a Google account. Existing database ZIPs still use the
**Legacy database backups** section. Single-theme packages still use the theme
library.

Connect Google Drive to begin. If a configuration already exists, choose
**Reconcile both configurations**, **Restore from Drive** or **Replace cloud
configuration with this device**. Review any conflicts before continuing.
Automatic sync starts only after you enable it. WorkManager coalesces settings
changes and checks periodically for other devices' updates. Android can defer
background work when the battery is low. With unmetered transfers enabled,
automatic sync waits for an unmetered network and manual sync can still exchange
settings when no media needs transferring.

Each device profile can override key height, width, spacing, tap vibration,
landscape dimensions, sound volume and power mode. Existing look-and-feel
controls edit shared values. Use **Reset and inherit** to remove the local
override or **Promote saved override to shared** to update the shared value.
Promoting a landscape override updates the shared dimension because Keywi's
shared settings currently have one dimension per axis.

## Sync protocol and recovery

Each provider implements immutable object reads and writes and publishes a
revision. Drive stores the objects in its app-specific data folder. A revision
contains the manifest hash and its parent revisions. Concurrent publishes form
separate heads. The engine uses a common ancestor for three-way merges and
requires choices when the same record changed on both sides. The absence of a
record from a category that was captured represents a deletion compared with the
previous revision. A category omitted from a device's selection leaves the
cloud copy in place. Distinct themes, custom boards, gradients and Tasker
bindings have independent stable IDs. Boards and gradients retain explicit
ordering. Tool collection, Tool Deck picker style, legacy tap behavior and sound-pack settings are merged as records.

Keywi stages and verifies hashes before applying a configuration. It stores a
local recovery journal and keeps the five most recent recovery ZIPs. The Room
row is updated in one transaction. Preferences and theme files use their own
stores, with the journal available on restart to roll back interrupted
application. A portable package currently supports 48 MiB unpacked, and each
media blob supports 24 MiB. The legacy single-theme export retains its existing
limits. Drive revisions are append-only to maintain ancestry for offline
devices. Clients stop and report the history limit at 5,000 distinct revisions.
Cloud compaction is a follow-up and there is no cloud history browser in this
version. Local recovery snapshots and manual archives remain usable without
Drive.

App-specific settings that depend on the operating system or other applications
remain on each device. These include Android input method enablement,
permissions, document picker grants, Android's personal dictionary, clipboard
settings and data, debug flags, settings artwork and experimental renderer
settings. App-owned media for themes, sound packs, keypress overlays and Tasker
key labels is included. Temporary Tasker theme updates are excluded; clear a
temporary update before applying an incoming theme. Named Tasker bindings
require the destination device to have matching tasks and permissions.

## What leaves the device

Only enabled categories and referenced media go to the selected Google account.
The app requests the Drive app-data scope and gets account identity from Drive
for display and to prevent writing to a different account. Private configuration
records are stored as separately addressed blobs. Devices with the private
category off skip their payload downloads. Turn the category off to stop
sharing new private edits. Past Drive revisions can still reference earlier
copies. Disconnect stops Keywi on the current device. You can revoke the grant
or remove app data in your Google account and Drive settings.

Google API requests use HTTPS. Drive controls storage of cloud data. Keywi
does not implement end-to-end encryption. Manual ZIPs and recovery ZIPs are
plain archives. Keywi stores recovery files in its private app data and does
not store OAuth tokens in the backup or device profile.

## Google Cloud setup for maintainers

1. In one [Google Cloud project](https://console.cloud.google.com/), enable the
   [Google Drive API](https://console.cloud.google.com/apis/library/drive.googleapis.com).
2. Configure Google Auth Platform branding and audience. For an external app in
   testing, add the actual Google accounts that will test sync. Register only
   `https://www.googleapis.com/auth/drive.appdata` for this feature.
3. In **Google Auth Platform → Clients**, create an **Android** OAuth client for
   each distributed package and signing-certificate pair. Use
   `com.birdmachine.keywi.debug` for debug APKs and `com.birdmachine.keywi` for
   release APKs. Use `./gradlew :app:signingReport` for local or CI signing
   fingerprints, or get the Play app-signing certificate SHA-1 under App
   Integrity. Register the certificate of the APK installed on the test device.
   Local debug and CI debug certificates can differ even with the same package.
4. Keep cooperating installations in the same Cloud project and test with the
   same Google account. No client secret, server credential, or
   `google-services.json` belongs in Keywi.
5. On a Google Play-enabled device, connect from **Backup & Sync**. Test on a
   second installation, change a theme and leave the second device with a
   different local keyboard height. Revoke Keywi's grant in Google Account and
   confirm automatic sync pauses and reconnect offers consent again.

Google documentation covers [Android authorization](https://developer.android.com/identity/authorization),
[Android signing fingerprints](https://developers.google.com/android/guides/client-auth)
and [Drive app-specific storage](https://developers.google.com/workspace/drive/api/guides/appdata).
