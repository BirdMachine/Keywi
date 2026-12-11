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
