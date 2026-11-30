# Minima Launcher

A minimalist Android home-screen launcher built with Kotlin and Jetpack Compose.
Min SDK 26 (Android 8.0), target SDK 35.

## Features → where they live

| Feature | Implementation |
|---|---|
| Custom icons | `icons/IconPackManager.kt` reads any ADW/Nova-format icon pack (appfilter.xml). Icon shape (circle / squircle / square) and per-app rename. |
| Gestures | `ui/HomeScreen.kt`: swipe up, swipe down and double-tap, each mappable to drawer / notifications / search / settings / incognito. Pulling down at the top of the drawer closes it. |
| Gesture vs. button navigation | Settings → *Gesture navigation*. When off, a minimal dock with Apps / Settings buttons is shown. |
| Smooth transitions | Slide+fade overlays, home scale/fade, press-scale icons, animated grid reordering, animated widget resize (`LauncherRoot.kt`, `Components.kt`). |
| Minimal home screen | Clock, date, battery, suggestions, favourites row, no clutter. |
| Folders | Create from any app's long-press menu; rename, delete, reorder, remove apps. |
| Dynamic widgets | Built-in widget picker, bind + configure flow, long-press home for edit mode: resize (−/+), reorder (↑/↓), remove. |
| Battery optimisation | `system/BatteryMonitor.kt`. Off / Auto (≤20 % or system saver) / Always. In saver mode animations are switched off, widget updates are paused and surfaces turn pure black (OLED). Battery listeners and the clock ticker only run while the launcher is visible. |
| Incognito mode | No usage recording, suggestions hidden, `FLAG_SECURE` blocks screenshots and recents thumbnails. Plus **private apps** (hidden from drawer and search). |
| Dark theme | System / Light / Dark with Material You colours on Android 12+. |
| Backup / restore | Export and import JSON through the system file picker. Usage history and widget ids are intentionally excluded. Local auto-backups are also kept (the newest 3). |
| Multi-language | English + Hindi (`values-hi`). In-app language picker via `AppCompatDelegate`. To add a language, add `values-xx/strings.xml` and a `<locale>` entry in `res/xml/locales_config.xml`. |
| Periodic updates | `work/MaintenanceWorker.kt` (WorkManager, daily, only when idle and battery isn't low): refreshes the app/icon cache and writes an auto-backup. *Refresh now* and *Check for app updates* (Play Store) are in Settings. |
| Offline data | Everything is stored on-device (`LauncherStore`, `AppCache`). The app list and icons load instantly from the disk cache, even offline. |

## Build

1. Open the folder in **Android Studio** (Ladybug or newer). It will download Gradle 8.11.1 and the dependencies.
   If it asks, let it generate the Gradle wrapper (`gradlew`).
2. Run on a device, press **Home** and choose *Minima Launcher* → *Always*.
   (Or open Settings → *Set as default launcher*.)

## Notes
- *Swipe down → notifications* uses the hidden `StatusBarManager.expandNotificationsPanel` API, which most launchers use. It may not work on a few OEM ROMs.
- *Check for app updates* opens the Play Store listing, so it only works once the app is published under `com.minima.launcher` (or your own applicationId).
