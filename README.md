# NEXUS Linux Desktop

A native Kotlin + Jetpack Compose Android HOME launcher and Linux-inspired desktop environment built for smartphones (Android 11+, ARM32/ARM64, 3 GB RAM, 720x1600+).

## Features
- **Android HOME Launcher**: Registered with `CATEGORY_HOME` and `CATEGORY_DEFAULT`, plus package visibility `<queries>` for installed Android apps.
- **Floating Window Manager**: Multi-window z-order, one-finger titlebar drag, visible resize handle, edge/top snap zones, double-tap maximize/restore, minimize to dock, and remembered bounds.
- **Built-in Applications**:
  - **Terminal**: Multi-tab safe user-space shell (`help`, `clear`, `pwd`, `ls`, `cd`, `mkdir`, `echo`, `date`, `whoami`, `history`, `cat`, `touch`, `rm`, `mv`, `cp`, `uname`, `version`, `apps`, `settings`, `neofetch`), autocomplete, themes, clipboard.
  - **Code Studio**: Syntax highlighting for 25+ languages, line numbers, auto-indent, bracket matching, search/replace, outline folding, undo/redo, project explorer, and honest execution capability reporting.
  - **Notes**: Multi-document Markdown notes with search, autosave, formatting toolbar, preview, and SAF import/export.
  - **File Manager**: Sandboxed `~/nexus_home` + Android Storage Access Framework (`OpenDocumentTree`, `OpenDocument`, `CreateDocument`).
  - **System Monitor**: Live Canvas sparklines, RAM/App Heap, Storage, Battery, Device & CPU info.
  - **Clock**: Digital & Analog Canvas clock, Stopwatch with laps, Countdown Timer, World Time Zones, System Alarms shortcut.
  - **Calculator**: Standard & Scientific functions with history and parentheses.
  - **Calendar**: Monthly grid, daily agenda, persistent events & reminders.
  - **Music Player**: SAF audio picking + built-in ambient synth, `MediaPlayer` + foreground `mediaPlayback` service with playback notification.
  - **Image Viewer**: Photo Picker support, zoom, rotate, fullscreen, and Set as NEXUS Wallpaper.
  - **Settings**: 16 categories, custom themes, icon/wallpaper import, widget management, animation presets (`OFF`, `REDUCED`, `NORMAL`, `HIGH`), and JSON backup export/import.

## Build Instructions
1. Open the project in **Android Studio** (or use Gradle CLI with Android SDK 36 installed).
2. Ensure `ANDROID_SDK_ROOT` is configured.
3. Run unit & Robolectric tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Build the installable debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   The APK output is generated at `app/build/outputs/apk/debug/app-debug.apk`.
