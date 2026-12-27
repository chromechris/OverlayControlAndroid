# Overlay Control (Android)

An Android overlay automation app (`com.overlaycontrol.app`, `minSdk 26`, `compileSdk 36`, `targetSdk 36`) built with Kotlin and Material 3 for placing draggable **Pixel Watchers** and **Clickers** on top of other apps.

> **100% On-Device:** Does not declare the `INTERNET` permission. All screen frame comparisons and tap gestures stay on your device.

## Direct Downloads (Android)

- **Repository APK (also included in Download ZIP):** [apk/OverlayControl-debug.apk](https://github.com/chromechris/OverlayControlAndroid/raw/main/apk/OverlayControl-debug.apk) (`6.79 MB`) — browse in [apk/](https://github.com/chromechris/OverlayControlAndroid/tree/main/apk)
- **GitHub Release (`v1.0.0`):** https://github.com/chromechris/OverlayControlAndroid/releases/tag/v1.0.0
  - [app-debug.apk](https://github.com/chromechris/OverlayControlAndroid/releases/download/v1.0.0/app-debug.apk) (`6.79 MB`, direct sideload APK)
  - [app-release.aab](https://github.com/chromechris/OverlayControlAndroid/releases/download/v1.0.0/app-release.aab) (`2.36 MB`, R8-minified Play Store bundle)

> *Note: This repository is currently **public**, so downloads work directly. If you ever switch it to private, stay signed into your GitHub account in your Android browser to download from the repo file browser or Release page.*

## Features

- **Pixel Watchers (`+W`)**: Draggable, resizable circular watch zones with a generous right-edge `↔` thumb handle and live `Δ% / Trigger%` readout.
  - **Snapshot Mode**: Compare live pixels against a baseline snapshot (optional auto re-capture after triggering).
  - **Motion Mode**: Frame-to-frame delta detection.
  - **Color Shade Match Mode**: HSV / luminance matching for any shade (8 presets + one-tap **Pick Color From Inside Circle** + `Shade Tolerance`).
  - **Auto Shape Mask**: Automatically segments a foreground shape/path inside the circle (e.g., an icon over a scrolling background), highlights it in green while editing, includes an instant **`⇄ Invert`** button, and ignores background pixels outside the mask.
- **Clickers (`+C`)**: Draggable crosshair pins with live **`X, Y`** coordinates, optional timer auto-repeat, double-tap, position jitter, and max tap limit.
- **Full Node Chaining**: Any **Watcher** or **Clicker** can trigger ordered lists of **other Clickers and/or Watchers** (`W1 → C1 → C2 → C3`) with colored dashed arrows, cycle protection, **`Auto (0 ms)` / `Delayed`** source timing, and per-step **`ms` / `sec`** delay sliders (`0–3000 ms` or `0.0–15.0 s`).
- **Floating Control Pill**: Draggable, collapsible pill with `▶ Start / ■ Stop`, crisp open/closed vector **Lock / Edit** icon, `+W`, `+C`, **`☰` Assets Dropdown** (brings buried/overlapping nodes to front), **`💾` Saved Setups**, and `✕` Close.
- **In-App Saved Setups & JSON Export/Import**: Save, load, and delete named setups right on the dashboard or from the floating pill, plus Storage Access Framework JSON export/import.
- **Built-In Interactive Demo Arena**: Try `W1 → C1 + C2` on an in-app Watch Box and Hit Counter targets.
- **Android 14–17 Safe**:
  - Uses `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` for exact cutout/notch coordinate alignment.
  - Keeps locked touch-through `LayoutParams.alpha <= 0.48f` and hides the fullscreen connector layer while running so Android's `0.80` untrusted-touch occlusion limit never drops taps.
  - Draws zero pixels inside `radiusPx` while running to prevent self-trigger loops.

## State Colors

| Color | Meaning |
| ----- | ------- |
| **Gray** | Paused / Not running *(dim gray = disabled)* |
| **Sky Blue** | Selected in Edit Mode |
| **Cyan** | Running & Watching (armed) |
| **Amber** | Approaching trigger (`60–99%`) or Cooldown |
| **Green + Pulse** | Triggered / Firing tap |

## Build & Install

Open in Android Studio, or build from the command line with Gradle 8.13 and JDK 17:

```powershell
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For Play Store publishing steps (upload keystore, hosted privacy policy, Accessibility & Foreground Service declarations), see [PLAY_STORE_CHECKLIST.md](PLAY_STORE_CHECKLIST.md) and [PRIVACY_POLICY.md](PRIVACY_POLICY.md).
