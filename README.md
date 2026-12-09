# Scriptable for Android — Beta

![Scriptable for Android](docs/banner.png)

**Scriptable-style JavaScript widgets, an editor and a built-in Gallery for Android.**

[![Beta](https://img.shields.io/badge/status-beta-0A84FF?style=flat-square)](https://github.com/champion3k/scriptable-android/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Downloads](https://img.shields.io/github/downloads/champion3k/scriptable-android/total?style=flat-square&label=downloads&color=0A84FF)](https://github.com/champion3k/scriptable-android/releases)


An independent, open-source Scriptable port for Android. Write JavaScript, preview widgets in S/M/L,
and place real widgets on the Home Screen — with the Scriptable look and a working JavaScript API subset.

> **Beta.** Version `1.0-beta` is under active development. Widgets are rendered as bitmaps, so the whole
> widget is a single tap target. Some Scriptable APIs are not implemented yet — see [Known limitations](#known-limitations).

## Download

**[⬇ Download the beta APK](https://github.com/champion3k/scriptable-android/releases/download/v1.0-beta/Scriptable-Android-1.0-beta.apk)**

- Android 8.0+ (API 26)
- Package: `com.scriptable.android`
- Signed release build, no ads, no analytics
- Allow "Install unknown apps" for your browser/file manager when installing

> The APK is hosted on the [Releases](https://github.com/champion3k/scriptable-android/releases) page.
> Debug builds are not published.

## Download stats

[![Total downloads](https://img.shields.io/github/downloads/champion3k/scriptable-android/total?style=flat-square&label=total%20downloads&color=0A84FF)](https://github.com/champion3k/scriptable-android/releases)
[![Beta APK downloads](https://img.shields.io/github/downloads/champion3k/scriptable-android/v1.0-beta/Scriptable-Android-1.0-beta.apk?style=flat-square&label=beta%20downloads&color=30D158)](https://github.com/champion3k/scriptable-android/releases/tag/v1.0-beta)

GitHub counts release downloads automatically. Badges update after each download.

## Screenshots

| All Scripts | Library | Gallery |
|---|---|---|
| ![Scripts](docs/screenshots/scripts.png) | ![Library](docs/screenshots/library.png) | ![Gallery](docs/screenshots/gallery.png) |

| Editor | Settings | Editor settings |
|---|---|---|
| ![Editor](docs/screenshots/editor.png) | ![Settings](docs/screenshots/settings.png) | ![Editor settings](docs/screenshots/editor_settings.png) |

_Screenshots show example scripts created from the Gallery._

## Features

- **JavaScript runtime** with modern syntax: `async/await`, `Set`, arrow functions, template strings.
- **Editor** with line numbers, syntax highlighting, undo/redo, find, share and an accessory bar above
  the keyboard (`//`, tab, `(`, `.`, run, hide keyboard).
- **Preview** widgets in small, medium and large sizes with logs.
- **Home Screen widgets**: multiple instances, each with its own script and parameter.
- **Gallery**: 11 ready-to-use scripts (water tracker, espresso, clocks, UV, pollen, activity log,
  checklists, game score, dinner, birthday and more). Tap a card to create the script and open it.
- **Library** screen with All Scripts, Gallery and folders; New Folder screen.
- **Quick Actions**: up to four dynamic shortcuts on the app icon.
- **Editor settings**: font, size, line numbers, soft tabs, tab width, wrap lines, invisible characters,
  plus a syntax-highlighted preview.
- **Themes**: Auto / Light / Dark.
- **Languages**: Auto / English / Русский, full Russian localization.
- **File Bookmarks** using the Android Storage Access Framework.
- **About** and **Licenses** screens.
- **Widget refresh** at the time requested by the script (`widget.refreshAfterDate`) plus a periodic fallback.

## How widgets work

1. Long-press an empty spot on the Home Screen.
2. Choose **Widgets** → **Scriptable**.
3. Drag a widget (4×2, resize to 2×2 or 4×4).
4. Choose a script and optionally a parameter.
5. Tap **Add Widget**.

Widget parameters are available in JavaScript as `args.widgetParameter`, exactly like Scriptable.
Tapping a widget opens its preview, or a URL if the script sets `widget.url`.

## Build

Requirements: JDK 17, Android SDK with compileSdk 36 and build-tools 35+.

```bash
git clone https://github.com/champion3k/scriptable-android.git
cd scriptable-android
./gradlew :app:assembleDebug
```

APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release builds are signed separately; the signing key is not included in the repository.

## Architecture

| Component | File |
|---|---|
| JavaScript runtime shim (WebView, async/await) | `app/src/main/assets/scriptable.js` |
| Script execution and JS ↔ Kotlin bridge | `app/src/main/java/com/scriptable/android/engine/ScriptEngine.kt` |
| Widget tree → Bitmap renderer | `app/src/main/java/com/scriptable/android/widget/WidgetRenderer.kt` |
| Widget updates and alarms | `app/src/main/java/com/scriptable/android/widget/WidgetUpdate.kt` |
| Widget provider | `app/src/main/java/com/scriptable/android/widget/ScheduleWidgetProvider.kt` |
| Library / All Scripts / Gallery | `LibraryActivity.kt`, `MainActivity.kt`, `GalleryActivity.kt` |
| Editor and editor settings | `EditorActivity.kt`, `CodeEditText.kt`, `EditorSettingsActivity.kt` |
| Quick Actions | `QuickActionsActivity.kt` |

Widgets are rendered on a Canvas into a Bitmap and passed to `RemoteViews`. This makes rounded cards,
emoji, shadows and precise spacing possible on Android, where RemoteViews has limited styling.
The bitmap is capped at 180k pixels to stay inside the Binder transaction limit on high-density phones.

## Scriptable API support

Implemented:

- `ListWidget`, `WidgetStack`, `WidgetText`, `WidgetImage`, `WidgetSpacer`
  (`addText`, `addStack`, `addImage`, `addSpacer`, `addDate`, `layoutHorizontally`,
  `layoutVertically`, `setPadding`, `spacing`, `size`, `cornerRadius`, `backgroundColor`,
  `opacity`, `url`, `refreshAfterDate`, `lineLimit`, `centerAlignText`, …)
- `Color` (including `dynamic`), `Font`, `Size`, `Point`, `Rect`, `Image`
- `Request` (`loadString`, `loadJSON`, `loadImage`)
- `FileManager` (`local`, `iCloud`, `documentsDirectory`, `joinPath`, `readString`, `writeString`,
  `readJSON`, `writeJSON`, `fileExists`, `remove`, `listContents`)
- `args`, `config`, `Script`, `Device`, `Alert`, `Notification`, `UUID`, `Pasteboard`,
  `Keychain`, `URLScheme`, `console`

Not implemented yet: `SFSymbol`, `DrawContext`, `UITable`, `importModule`, interactive widget
buttons/toggles, full notifications and Keychain storage.

## Known limitations

- **Beta software.** Expect rough edges and API changes.
- Widgets are bitmaps: the whole widget is one tap target; individual elements are not clickable.
- Interactive Gallery cards are visual samples; the generated scripts render static demo widgets.
- System fonts are used (Roboto instead of SF Pro), so spacing differs slightly from iOS.
- Exact refresh times need the "Alarms & reminders" permission on Android 12+; otherwise updates may be delayed.
- This is an independent project, not affiliated with Simon Støvring or the original Scriptable app.

## Privacy

Scripts, settings and the schedule cache are stored only in the app sandbox. Network access is used only
for requests made by scripts. No analytics, no ads, no tracking.

## License

[MIT](LICENSE)

## Credits

- Inspired by [Scriptable](https://scriptable.app/) by Simon Støvring. This project is not affiliated with it.
- AndroidX, Material Components for Android and Kotlin.
