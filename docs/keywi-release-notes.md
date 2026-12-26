# Automatic Keywi release notes

Each APK includes `assets/KEYWI_BUILD_NOTES.md`, generated from its exact Git checkout, not from a manually refreshed static list. The Settings → Welcome to Keywi banner reads the packaged notes. The Main publishing workflow reads that same asset from the validated APK, adds the download/update instructions, and publishes it unchanged.

- Dev compares with the latest numbered `keywi-build-N` release tag on Main (including when Dev and Main diverge); the comparison contains only commits unique to the checkout.
- Main compares with a prior reachable published tag, skipping a tag at the exact checkout on a rebuilt release.
- Releases use the numbered tags created by the existing release publication workflow; other tags are ignored. No API or remote calls are needed to generate the notes.
- A checkout without a usable tag displays a documented limited window of up to 30 recent commits. Builds without Git/Python or source history display an honest fallback, not old release content.
- User-facing application source changes produce a summary from the commit title. Internal maintenance and tests-only commits are omitted. Merge commits aren't listed again, because the merged feature commits are already represented.
- For curated release bullets, include one or more `Release-note: Your user-facing summary.` lines in the final commit/squash message. Use `Release-note: skip` for a change that should not appear. The text is escaped as plain Markdown prose.
- Keep the current manual upstream/license attribution and installation-policy notice; neither is a generated changelog.

Run generator regression tests with `python3 -m unittest discover -s scripts -p 'test_keywi_release_notes.py'`.
