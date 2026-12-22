# Choices for Birdie 🩷

These are design decisions, not blockers for repository housekeeping. Defaults below are recommendations for review, not selected behavior. Existing approved requests and compatibility requirements do not need to be decided again.

## Settings map

The [#63 exploration / PR #65](https://github.com/BirdMachine/Keywi/pull/65) contains the source inventory, three complete trees and mobile wireframes. Its baseline predates merged #64, so any implementation must retain the fitted gesture labels and independent folds.

| Option | What the home page emphasizes | Tradeoff |
| --- | --- | --- |
| Creative Studio | Seven verb-led creative destinations | Inviting language, but appearance/response and styling/geometry journeys cross categories. |
| Instrument & Controls | Eight precise subsystem destinations | Predictable component ownership, but more of an instrument panel and more top-level entries. |
| Hybrid · recommended | Look & feel; Layout & keys; Typing; Feel & sound; Tools & connections; App & care | Six stable doors with contextual shared editors; needs deliberate links where appearance and feedback meet. |

**Decision:** choose the architecture and the first implementation slice. Recommendation: a reversible home/directory shell using current screens and route aliases; shared editor extraction and discovery follow separately. Search, favorites and recents remain proposals, not prerequisites or existing features.

## Where Tap effects live

#60 gathers flash/fade, trails and GIF/PNG artwork under Advanced themes. Hybrid also gives sound/haptics their own family.

**Integrated on Dev through #72 (2026-12-11):** #60 owns one canonical Tap effects editor under Advanced themes, with shortcuts from Keypress effects and the legacy overlay route. Schema 4 includes flash/fade/trail settings; sounds and action artwork remain separate. The overall settings-home architecture remains a proposal.

## How much Chromatic UI Lab to adopt

[PR #57's final journal](https://github.com/BirdMachine/Keywi/blob/385967c40ff19e45f9c13b88e2419296f0324d8a/CHROMATIC_UI_LAB_PROGRESS.md) extends beyond the initial recipes/jump rail into slider textures, staged selection and non-destructive imports.

**Consolidated through #72 (2026-12-11):** retained staged selection, inactive imports, reset confirmation, opt-in slider textures and reversible material recipes after reconciling persistence/navigation. The original jump-rail/fold editor composition is archived in [the experiment source](../experiments/chromatic-ui-lab/README.md), rather than competing with #60 subpages. Combined CI passed; physical-device visual acceptance remains open.

## Scope that is already settled

- Keep all unique advanced controls, raw YAML, stored IDs and route compatibility during any settings redesign.
- Header copy in #48 was requested already; it needs normal integration review, not another architecture decision.
- Tasker scenes are intended to be **interactive pages inside Keywi**. A separately opened scene does not satisfy that goal; feasibility still needs research.
- Upstream Compose and previous/next IME controls were declined. Colon-triggered emoji lookup must be non-destructive. Whole-word handwriting is preferred; a glyph prototype is not a completed replacement.
- The [release LED](ideas.md) follows published releases from main, with direct APK download on tap and release details on hold. A new branch commit alone does not light it.
- #65 is a proposal. Reviewing/merging its documentation never authorizes a UI rewrite or closes #63 automatically.
