# Prism Tide and Obsidian Tide

Original procedural Keywi animations, inspired by reflective water and iridescent glass (no existing GIF pixels). Both use Birdie's original four RGB stops: #FF4FA3, #FFD84D, #58F5FF and #8C5CFF.

Prism Tide is a luminous rainbow caustic field. Obsidian Tide uses a separate perspective ripple simulation with broad thin-film oil reflections over black pools, with an independently dark static toolbar. Each bundled 320×224 GIF has 40 frames at 100 ms, a four-second infinite loop, fixed 64-color palette and no audio or online dependency. Render using Python, NumPy and Pillow via `scripts/render_prism_tide.py`.

Fresh untouched installations seed bright Prism Tide only on the keyboard; the toolbar retains its static rainbow. Existing and restored settings remain unchanged. Existing users can explicitly choose Prism Tide or Obsidian Tide from the theme library. Android 28+ uses the existing GIF renderer and respects power mode. If a bundled resource cannot decode, use its appropriate gradient. Theme export copies the actual packaged GIF into the portable ZIP.

Graphite Mist is a quiet static alternative: the tool-page dark background #30343D, its own subtle fine grain and slate keys, neutral silver accents and matching textured toolbar. Bundled PNG is 640×448 and about 116 KB. Reproducible via `scripts/render_graphite_mist.py`. It is not the first-launch selection; choose it from the built-in library.

Graphite Mist Light uses the light tool-page palette (#E1E5EB) and dark glyphs with an independently textured static toolbar. The one-time setup gallery presents all four starter choices using static example imagery. It is offered only on untouched fresh installations, preselects Prism Tide, offers an explicit Keep current look option, and only applies a selected theme on confirmation.
