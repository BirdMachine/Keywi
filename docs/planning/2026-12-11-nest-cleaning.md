# Keywi nest cleaning · 11 December 2026

## Protected integration and release branches

Repository auto-delete remains **enabled**. Active ruleset [29288412](https://github.com/BirdMachine/Keywi/settings/rules/29288412) targets exactly `refs/heads/Dev` and `refs/heads/main`, blocks deletion and force pushes, and has no bypass actors. Verified through the settings UI and GitHub API; both branches report protected.

## Integration

- #71 promoted the documentation/planning housekeeping from Dev into main as `ba7741e292c73b6f8da9c29383764eb652cea9f3`, after fresh head CI [48800375121](https://github.com/BirdMachine/Keywi/actions/runs/48800375121) passed. Dev survived.
- #65 merged into Dev as `0cdb547d97399e60a8ebe966edea4fe58354b84d`. Its exact-head Android CI had passed; the local documentation verifier passed again (275 unique entries, complete three-tree mappings, 23 aliases, 43 local links, SVG/PNG pairs and contrast tokens). This preserves design proposals and does not implement the architecture or close #63.
- [#72](https://github.com/BirdMachine/Keywi/pull/72) merged into Dev as `ba8b54aba1ad06b28be5d8a9283b406ffef1b8a6` after combined CI passed, reconciling #56/#60/#61/#57 and #50 and preserving their unique features, tests, evidence and visual experiments. Original topic tips are parents of the consolidation commit, not merely referenced in prose.

## Patch review and preservation

[Full branch inventory with immutable tips and evidence](2026-12-11-branches.tsv). Review used branch-vs-merge-base file patches, direct current implementation inspection, and cherry/ancestry checks as corroboration. Divergence or a new SHA alone did not justify keeping or deleting a branch.

Header #48's entire patch is the three requested strings/order, already present in current SettingsHomeHeader with added heading semantics. Its branch was retired. Gallery's tip is reachable from both integration/release branches and has no unique patch; retired. The merged #65 branch was removed automatically. Retired SHAs were recorded on #71 before manual deletions; GitHub showed Deleted/Restore for both manual removals.

Fishwi, Penguin and Shadertoy stay independent, unchanged experiments. The early sound, AnimatedImageDrawable overlay, A/B-board planning and WAITONME visual-console branches contain distinct source or artwork and are preserved. Original PR #57/#65 journal/index/preview URLs now use immutable SHAs so retirement does not break their evidence. #51 remains draft with declined Compose scope isolated.

## Theme reconciliation

- #56 owns schema 4 and library overwrite/update/delete. Key flash/fade/trail is portable; sounds and action artwork remain separate. Legacy schema 3 leaves live feedback unchanged.
- #60 owns Advanced themes subpages and the shared Tap effects route. Opening snapshots survive subpage visits.
- #61 retains the opt-in private-fixture round-trip regression and dated provider/emulator evidence; documentation follows schema 4 and inactive UI imports. A green ordinary CI run does not imply that the private slyk ZIP was supplied.
- #57 contributes explicit Apply/Cancel, Active/Selected indicators, Custom scratch preservation, inactive JSON/ZIP imports, reset confirmation, opt-in slider textures and reversible material recipes. Its original jump-rail/fold editor source is archived under docs/experiments/chromatic-ui-lab, alongside the historical journal. These are not device-verification claims.
- #50's Atlas is retained. The site builder now copies root guide images; handbook builds/checks run on Dev/main PRs.

## Verification and remaining acceptance

Generated handbook links/anchors/assets passed locally across ten pages. GitHub handbook run [48805242961](https://github.com/BirdMachine/Keywi/actions/runs/48805242961) passed, including browser search/navigation/images/mobile overflow checks. Android #72 first attempt failed before formatting/compilation when the runner could not resolve unchanged AGP 9.4.1; official Google Maven artifact and plugin-marker POM exist, and the retry progressed beyond dependency resolution. The retry passed formatting, the combined unit suite, Android lint, debug APK assembly and the installed-label check. All five source PRs are marked merged through the consolidation commit; their branches and the temporary consolidation branch were automatically retired. All original tips remain reachable from protected Dev.

Unicode #58's recorded failure was max-line-length in UnicodeLibraryTool.kt. Fixed at `47b50b78a45cf27110b21099f182f8be12ea6109`; the fresh run then exposed obsolete four-page toolbar tests and a missing packaged `.gz` catalog. At `938583ee`, five-page tests passed and the real AssetManager preload exposed FileNotFoundException directly instead of a timeout. At `0dec8451`, the catalog suffix is `.gzip` (identical compressed bytes), with loader/generator/tests updated together. #58 exact-head [CI 48807882491](https://github.com/BirdMachine/Keywi/actions/runs/48807882491) passed formatting, all 173 unit tests, Android lint, APK build and label checks. The catalog regenerated byte-for-byte from pinned sources with `generate_catalog.py --check`. #58 remains draft for device paging/insertion acceptance.

The independent historic HK showcase was rerun and reproduced its shortcut failure. [#73](https://github.com/BirdMachine/Keywi/pull/73) first added full crash/UI diagnostics. Those proved Android was finishing/destroying IMEService without an active connection, and Keywi’s strict non-null override threw from framework onFinishInput, killing the shared app process. The repair restores the nullable Java service boundary while preserving palette interception and legacy Kotlin platform callers, with finish-input regressions. It also requests the soft IME, avoids clipped/system-navigation field bounds, exercises current toolbar gestures, and retains all HK assertions. The follow-up capture uses the settings-guide emulator configuration (Gradle stopped before boot, two cores/2 GiB and Vulkan disabled) and preserves non-UTF8 log output. Captured XML places the legitimate test field at y=2190..2337 on a 2400-pixel screen; the corrected visibility check accepts that field while rejecting navigation-bar, zero-height and offscreen targets. Its exact-head Android CI and actual-emulator run are the integration gate; the PR preserves the final run links and outcome.

## Backup & Sync boundary

**No #70 implementation.** Device-specific overrides remain an approved requirement for that later feature.

## Current release boundary

Main contains the #71 housekeeping promotion. The newly consolidated theme work is integrated on Dev; it has not been separately promoted to a main release by this cleanup. Historical provider, private-fixture and physical-device acceptance remains explicitly dated.

## Intentionally retained branch families

- Protected: `Dev`, `main`.
- Independent experiments: `Keywi-Fishwi`, `Keywi-Penguin`, `feature/shadertoy-renderer-layers`.
- Unique planning/source/visual prototypes: `birdie/gradient-backgrounds`, `birdie/stable-updates-advanced-selection`, `feature/advanced-sound-engine`, `waitonme-chroma-overdrive`.
- Incomplete feature acceptance: `feature/offline-unicode-library` (#58, repaired CI) and `feature/thumbkey-upstream-harvest-2026-10` (#51, declined scope remains isolated).

Temporary integration/report/repair branches are retired only after their owning validated PR merges. The SHA inventory is an audit ledger, including retired branches; the final PR report records the live branch count and integration tips.
