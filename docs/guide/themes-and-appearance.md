# Themes & appearance

[Guide home](README.md) · [Next: boards & keys](boards-and-keys.md)

Open **Settings → Themes & appearance**. This opens **Theme manager**, with the editor entry, saved-theme strip, test keyboard and **Keyboard tuning**.

## Edit, save and export a theme

1. Tap a saved theme in the strip and choose **Apply selected theme**, or work in **Custom**. Browsing a tile alone does not change the active keyboard.
2. Open **Advanced theme editor**, then choose a page from **Advanced themes**. Editing a saved theme copies it into Custom; the named original stays intact.
3. Adjust the appearance. Controls apply as you edit, so inspect the test keyboard as you go.
4. **Save** captures the current appearance into Custom. **Revert** restores the appearance captured when that editor session opened; it is not a global history undo.
5. Return to Theme manager. With Custom active, choose **Save as…**, enter a **Theme name**, and save a named library entry. If the name already exists (ignoring case and surrounding spaces), confirm **Overwrite** or choose **Cancel** to keep it unchanged.
6. Choose **Export** to write the active theme as a `.keywi-theme.zip` through Android's file picker. It includes the theme's app-owned image, GIF and font assets, plus key-flash colors, fade duration and the drag-trail toggle.

**Import** accepts a packaged theme or a supported JSON document and creates a new, inactive library entry. Choose **Apply selected theme** when ready; Cancel selection leaves the active keyboard unchanged. Custom scratch edits are preserved when switching away. **Reset Custom** requires confirmation.

To refresh a selected saved theme from the current appearance, choose **Update saved theme** and confirm. After editing through Custom, use **Save as…** with the original name and confirm **Overwrite** instead. **Delete theme…** removes a saved user theme after confirmation; if it is active, Keywi switches to your existing Custom. Custom and built-in themes are protected.

Key-flash settings live under **Settings → Themes & appearance → Advanced theme editor → Tap effects**. Newly saved themes include these settings. Older packages without them retain your current feedback settings when imported; re-save or update and export to include them. Per-action GIF/PNG typing overlays are separate.

Saving a named theme and exporting a theme are separate actions in this version. Export does not automatically create a named library entry, request an author name, or open a share sheet. You can share the exported ZIP from your file manager.

### Choose where the exported file goes

**Export** opens Android's **Create document** picker. Use its location menu to choose a folder and confirm the filename before saving. A theme saved only inside Keywi's named-theme strip is still private app data; exporting creates the portable file. In your file manager, browse the destination you chose rather than relying on its recent-files or category view.

**Import** opens Android's **Open document** picker. Local folders and cloud locations, including Google Drive, depend on which document providers are installed, signed in and exposed by Android. Keywi reads/writes the selected document through Android; it does not have a separate Drive login or sync service. Drive and Samsung My Files behavior still need device testing. The current completion message says only that export succeeded; showing the destination and offering Share afterward are requested improvements.

### What a theme restores

The package includes background images/GIFs, key and toolbar styling, suggestion appearance and an imported font when one is selected. Schema 4 also restores key flash colors, fade timing and drag trails. Sound packs/assignments, typing overlays, keyboard geometry and character layouts remain separate settings. Importing a theme does not reproduce all of the original device's feedback or input configuration.

## Advanced theme editor

Advanced themes is a hub of dedicated subpages. Enable **custom keyboard backgrounds** to edit backgrounds, suggestion styling, keys and typography. Turning it off uses the original Thumb-Key styling. **Tap effects** remains available independently.

| Subpage | Controls and effect |
| --- | --- |
| Keyboard background | Main backdrop mode, opacity, media selection and gradients |
| Suggestion bar | Toolbar backdrop, toolbar border and gap above keys; lozenge fills and borders; current-word background and highlight |
| Keys | Transparent, solid or gradient faces; none, solid, gradient or shadow border styles |
| Typography | Import a font or return to System default; choose suggestion motion style |
| Tap effects | Tap/fade color frames and timing, drag trails, GIF/PNG artwork, placement and playback |

Open a subpage to edit its controls. Detailed gradient and color controls can still expand within a page. **Choose media / Change media** copies selected background assets into Keywi-managed storage. If Theme manager reports missing original assets from an older theme, reselect them in the editor and export again.

The toolbar backdrop, suggestion lozenges, current-word chip and key borders are separate settings. The suggestion toggle uses the key border styling; changing a lozenge outline alone will not change that border.

For the main backdrop and toolbar backdrop, choose a mode:

| Mode | What appears |
| --- | --- |
| Colorful | A gradient; opens the gradient controls |
| Image | The selected still image |
| Gif | The selected animation, subject to power mode |
| None | No custom backdrop on that surface |

Backdrop opacity changes that surface independently. Transparent key faces and transparent lozenge faces have their own **None** settings; neither removes the main backdrop.

## Colors and gradients

Open **Edit color** to expose the color picker. The large field controls saturation horizontally and brightness vertically. The hue strip chooses the color family. **Opacity** controls alpha; **RGB channels** exposes individual channel sliders.

For backdrop gradients, first select **Colorful**; for key or lozenge gradients, select **Gradient**. Choose a **GRADIENT PRESET** or **＋ New gradient**, then expand **Edit gradient**. Adjust the angle and expand the color-stop list to change each stop's position and color. Add stops with **＋ Add stop**; delete is available while more than two stops remain. **Save as** in this section saves a gradient preset, not a complete keyboard theme.

## Keyboard tuning

<img src="images/keyboard-tuning.png" width="360" alt="Keyboard tuning showing display mode, palette, position, padding and label visibility" />

From Theme manager, open **Keyboard tuning** for display mode, base palette, position, padding, key sizing, border width, radius, label visibility, animation speeds, vibration and tap sound. Some size controls become available only after changing automatic sizing or non-square-key options.

Use the theme editor for the border's style and color; use tuning for its width and key corner radius. For example, choose a solid border in the editor and a visible width in tuning before judging its contrast in a text field.

## Media and motion

Restricted power mode turns GIFs into still images and disables Keywi animations. Check [Power options](power-backup-diagnostics.md) before troubleshooting a frozen animated theme.

Open **Advanced themes → Tap effects** for **Key flash & drag trails** and **Action artwork** on one page. Add, recolor, reorder or remove fade frames; set **Fade-out** and **Drag trails**; use **Preview fade** to inspect the sequence. **Add GIFs / PNGs** copies action artwork into Keywi. Overlay controls include gesture/key assignments, origin, layer, press/release timing, duration, cooldown, overlap, opacity and size. Use the test keyboard on the same page for actual typing.

The main **Keypress effects** shortcut links to this same Tap effects page and to **Sounds & sound packs**. The legacy overlay route also opens Tap effects. These controls apply immediately. Schema 4 packages include key-flash/fade/trail settings; action artwork and sounds remain separate. Updated device screenshots are still pending.

For documentation, capture a silent GIF for the visible flash/fade and a video with an actual audio track for sound examples. Keep the GIF background's motion distinct from the key feedback. A silent screen recording does not verify sound playback.

## Studio experiments

The Advanced themes hub offers opt-in slider textures with pattern spacing and contrast controls. These are local settings-editor preferences. The Keys subpage includes reversible Opal enamel, Molten lacquer and Cobalt glass material recipes; individual key/group designs remain intact. The earlier jump-rail editor composition is preserved in [the experiment archive](https://github.com/BirdMachine/Keywi/tree/Dev/docs/experiments/chromatic-ui-lab).
