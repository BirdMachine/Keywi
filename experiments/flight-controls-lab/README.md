# Keywi Flight Controls Lab — standalone prototype 0.1

This is an offline interaction proof, **not the Keywi keyboard**, not a replacement IME, and not a released game. Package `com.birdmachine.keywi.controllab` can coexist with Keywi. It uses an independent, local WebView Activity with bundled HTML and no network or other permissions.

## Four experiments
- Academy garden: neighboring direction snaps across an isometric tile board, center confirm on lanterns, five missions.
- Beacon camera: flick gestures quantized to eight directions, swipe-length travel, generous alignment snap, center captures a photographic beacon.
- Sector instrument: tap one of eight coarse sectors, short directional swipes for fine analog adjustment, center logs aligned reading.
- Silent pulse: visible timed ring and key, no sound or music, timing and accuracy feedback.

The frame has nine large touch targets, optional compact/large cuts, a swipe threshold and separate motion gain sliders. All artworks are original placeholder vector shapes, not unreleased character illustrations. State is session-local; no input logging, analytics, or network.

## Test
Open `assets/index.html` directly in a current browser on a phone. Pointer taps and swipes are actual interactions, not a video. The visible confirmation button is the center key.
```sh
node tests.js
# Optional actual chromium UI check with playwright-core and executable Chrome:
PLAYWRIGHT_CORE=/path/to/node_modules/playwright-core CHROME_PATH=/usr/bin/google-chrome node browser-smoke.js
```

## Build APK on Linux
With Java 17+ and Android SDK platform android-35, build-tools 35.0.0, zip installed:
```sh
bash build.sh
```
The output is `build/Keywi-Flight-Controls-Lab.apk`. This signs with a demo-only, locally generated keystore; separate builds may require uninstalling the previous demo to update signing identity. Do not install a key or publish this build as Keywi itself.

Browser testing does not substitute for Android physical touchscreen validation. Confirm actual launcher, tap, long swipe, short swipe, and rotation on your phone. No stable Keywi files are altered.
