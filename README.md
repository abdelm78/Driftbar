# Driftbar

**An edge sidebar for Android that opens your favorite apps in floating windows.**

Swipe from the edge of the screen, tap an app, and it opens in a resizable floating window on top of whatever you're doing. Open several at once. Real multitasking, even on phones that don't offer it out of the box (tested on a Redmi with Android 16).

## Features

- **Edge handle**: swipe inward or tap to open your app column; long-press and drag to move it anywhere along the edge
- **Floating windows**: tap an app to open it in a free-form window, long-press to open it full screen
- **Starts at boot**: the bar comes back automatically when the phone restarts
- **Quick Settings tile**: pause the bar, or bring it back in one tap if the system closed it
- **Reorderable favorites**: drag to reorder, quick search to find any installed app
- **Customizable handle**: left or right edge, thickness, height, opacity and color
- **Auto-hide**: hides itself in full-screen apps (videos, games) and while the keyboard is open
- **Modern UI**: Material You design that follows your wallpaper colors
- **Lightweight and private**: no internet permission, no ads, no tracking

## Requirements

- Android 9 or later
- Free-form windows enabled in Developer options (see below)

## Installation

1. Download the latest `app-debug.apk` from the [Actions](../../actions) tab (open the latest green build, then *Artifacts*)
2. Install it (allow installs from unknown sources if asked)
3. Open Driftbar and grant **Display over other apps**
   - Xiaomi / Redmi / Poco: also allow *"Display pop-up windows while running in the background"*
4. In **Developer options**, enable:
   - *Enable freeform windows*
   - *Force activities to be resizable*

   Then reboot.
5. Pick your favorite apps in Driftbar and turn the switch on
6. Optional: add the **Driftbar tile** to Quick Settings (pencil icon ✏️ → drag the tile)

## Usage

| Action | Result |
|---|---|
| Swipe the handle inward / tap it | Open the app column |
| Tap an app | Open in a floating window |
| Long-press an app | Open full screen |
| Long-press the handle, then drag | Move the handle |
| Tap outside the column | Close it |
| Quick Settings tile | Pause / resume the bar |

## Building from source

The project builds automatically with GitHub Actions on every push (`.github/workflows/build.yml`).

To build locally:

```bash
gradle assembleDebug
```

Or open the project in Android Studio and run it.

> The repository includes a **debug** signing key (`app/driftbar-debug.keystore`) so that every build can be installed over the previous one. It is not meant for releases. Use your own key if you distribute the app.

## How it works

- The sidebar is drawn as an overlay by a foreground service, restarted at boot or from the Quick Settings tile
- Floating windows are launched with the free-form windowing mode via [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)
- Full-screen and keyboard detection rely on window insets, so behavior may vary between manufacturers (both are off by default)

## Contributing

Issues and pull requests are welcome. If something doesn't work on your phone, please open an issue with your phone model and Android version.

## License

MIT
