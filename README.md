<div align="center">

<img src="docs/images/hero.png" alt="Folio: Home, tardis, All apps, Focus and Screen time, in light and dark" width="100%">

# Folio

**A quiet home screen for Android.**
Today's plan and six apps. Everything else waits until you go looking.

[![Build](https://github.com/highlandev210/folio-launcher/actions/workflows/android.yml/badge.svg)](https://github.com/highlandev210/folio-launcher/actions/workflows/android.yml)
![Android 10+](https://img.shields.io/badge/Android-10%2B-111111)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-111111)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-111111)
[![License: MIT](https://img.shields.io/badge/License-MIT-111111)](LICENSE)

</div>

---

Folio replaces your launcher with one calm page: the date, what is on today and a short list of
favourites. Notifications are held and delivered together, apps can ask you to pause before they
open, and a swipe to the right opens **tardis**, a private page for your calendar, notes, projects
and feeds. It is bigger on the inside. Everything is stored on the phone.

It is written in Kotlin with Jetpack Compose, and every one of its 48 screens was built natively
from a single design file, in light and dark.

## Contents

- [Features](#features)
- [Themes](#themes)
- [Every screen](#every-screen)
- [Privacy](#privacy)
- [Getting started](#getting-started)
- [Permissions](#permissions)
- [How it is built](#how-it-is-built)
- [Tests and renders](#tests-and-renders)
- [Design notes](#design-notes)
- [License](#license)

## Features

<table>
<tr>
<td width="25%"><img src="docs/screenshots/launcher.png" alt="Home"></td>
<td width="25%"><img src="docs/screenshots/tardis.png" alt="Tardis"></td>
<td width="25%"><img src="docs/screenshots/apps.png" alt="All apps"></td>
<td width="25%"><img src="docs/screenshots/search.png" alt="Search"></td>
</tr>
<tr>
<td valign="top"><b>Home</b><br>The date, battery and screen time, the Today card and up to six favourites with live message lines.</td>
<td valign="top"><b>Tardis</b><br>A week or month calendar, Today, Coming up, notes, projects and RSS feeds. Swipe right from Home.</td>
<td valign="top"><b>All apps</b><br>An alphabet rail, a jump grid, hidden apps and per-app options.</td>
<td valign="top"><b>Search</b><br>Apps, tardis, contacts and the web, from one field.</td>
</tr>
<tr>
<td><img src="docs/screenshots/pause.png" alt="Pause before opening"></td>
<td><img src="docs/screenshots/held.png" alt="Held notifications"></td>
<td><img src="docs/screenshots/focus.png" alt="Focus"></td>
<td><img src="docs/screenshots/screentime.png" alt="Screen time"></td>
</tr>
<tr>
<td valign="top"><b>Pause and limits</b><br>An optional breath before an app opens, and daily limits checked against usage access.</td>
<td valign="top"><b>Held notifications</b><br>Delivered at 12:00 and 18:00, or hourly. Calls, alarms, favourites, starred contacts and sign-in codes ring through.</td>
<td valign="top"><b>Focus</b><br>A timed session on one item with a short list of allowed apps. Turns on Do Not Disturb when allowed.</td>
<td valign="top"><b>Screen time</b><br>Today's total, unlocks, the week and time per app.</td>
</tr>
</table>

Also included:

- **Calendar connectors**: phone calendars, any `.ics` or `webcal://` address, or an imported `.ics` file.
- **RSS**: subscriptions with a refresh interval and clear errors when a feed fails.
- **Editors** for events, notes and projects, with colours.
- **Screen saver**: a dim clock with the held count (Settings › Display › Screen saver).
- **First run**: a welcome, set as home app, and the permissions each feature needs, each one explained.

Background work runs on WorkManager: feed and calendar sync, held-notification delivery and the end
of a Focus session.

## Themes

<img src="docs/images/themes.png" alt="Editorial, Expressive and Warm themes in light and dark" width="100%">

Three styles, each in light and dark. Change them in Launcher settings › Theme and › Appearance
(System, Light or Dark).

| Style | Look |
| --- | --- |
| **Editorial** (default) | Swiss paper and ink with hairline rules. This is the original design. |
| **Expressive** | Material 3 Expressive, with dynamic colours, pills and springs. |
| **Warm** | Warm cream paper with gentle rounded corners. |

## Every screen

All 48 screens of the design, rendered from the code with sample data.

<img src="docs/images/all-screens-light.png" alt="All 48 screens in light mode" width="100%">

<details>
<summary>The same screens in dark mode</summary>

<img src="docs/images/all-screens-dark.png" alt="All 48 screens in dark mode" width="100%">

</details>

## Privacy

- No accounts, analytics, ads or trackers.
- Your calendar, notes, projects, feeds and held notifications stay in a local database on the phone.
- The app only goes online to fetch the RSS feeds and calendar addresses you add. Web search opens
  DuckDuckGo in your browser.

## Getting started

### Requirements

- Android 10 (API 29) or later
- JDK 17
- Android SDK platform 36 (Android Studio installs it on first sync)

### Build

Open the folder in Android Studio, or build from the command line:

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Every push to `main` also builds
one: open the latest [Android workflow run](https://github.com/highlandev210/folio-launcher/actions/workflows/android.yml)
and download **folio-debug**.

### Install

With a phone connected over USB, or paired for wireless debugging:

```sh
./scripts/install.sh                    # the one device adb already sees
./scripts/install.sh 192.168.1.20:5555  # a phone on your network
```

The script builds the APK, installs it with `adb install -r` (your data is kept) and opens the app.
To skip typing the address, set `ADB_ADDRESS`, or add `adb.address=host:port` to `local.properties`.

### Make it your home screen

The first run offers **Set as home app**. To change it later, open Launcher settings › Home app.

## Permissions

Every permission is optional. A feature without its permission explains what it needs and opens
the right settings page.

| Permission | Used for |
| --- | --- |
| Notification access | Holding notifications and delivering them together |
| Usage access | Screen time and daily limits |
| Do Not Disturb access | Silencing the phone during Focus |
| Contacts | Contact results in Search and starred contacts that ring through |
| Calendar | Showing phone calendars in tardis |
| Notifications | The delivery summary of held notifications |
| Internet | RSS feeds and calendar addresses |

On Android 13 and later, sideloaded apps need **Allow restricted settings** before notification
access can be turned on. The app walks you through it.

## How it is built

| | |
| --- | --- |
| UI | Jetpack Compose, Material 3, Navigation 3 |
| State | ViewModel, Kotlin coroutines and Flow |
| Storage | Room (tardis, held notifications), DataStore (settings) |
| Background | WorkManager |
| Network | OkHttp, with RSS, Atom and iCalendar parsers |
| Dependency injection | Hilt |
| Tests | JUnit, Robolectric, Roborazzi |

```
app/src/main/java/dev/personalspace/launcher
├── MainActivity.kt            the HOME activity
├── LauncherViewModel.kt       one view model for every screen
├── data/                      repositories, settings, parsers and the Room database
├── service/                   notification listener, screen saver and background workers
└── ui/
    ├── Theme.kt               palettes, type and design tokens for each theme style
    ├── Components.kt          rows, buttons, sheets and inputs shared by every screen
    ├── Text.kt                CSS-style line boxes for Compose text
    ├── Motion.kt              the shared motion language
    └── screens/               Home, tardis, Apps, Focus, Settings and editors
app/src/debug/.../gallery      a debug-only gallery that opens any screen over sample data
```

The package name, `dev.personalspace.launcher`, comes from the project's first name. Keeping it
lets existing installs update in place.

## Tests and renders

```sh
./gradlew testDebugUnitTest      # unit tests and a render of every screen
./gradlew verifyRoborazziDebug   # also compares against the screenshot baseline
```

`ScreensRenderTest` composes all 48 screens over sample data (a seeded in-memory database and fixed
apps, usage and contacts) in light and dark, so a screen that throws fails the build.
`ThemePreviewTest` does the same for the Expressive and Warm styles, and `HomeScreenshotTest` keeps
a Roborazzi baseline.

To write every screen to `app/build/renders`:

```sh
./gradlew recordRoborazziDebug -Prenders=true --tests '*ScreensRenderTest*' --tests '*ThemePreviewTest*'
```

Each file is named after its design artboard (`07-pause.png`, `36-p1-project-new.png`), and dark
mode goes to `app/build/renders/dark`. The renders show the live clock, so they are not baselines.

The debug build also has a gallery that opens any screen on a real phone, with its own sample data:

```sh
adb shell am start -n dev.personalspace.launcher/.gallery.GalleryActivity --es screen 10-focus --es mode dark
```

## Design notes

### Colour

Every colour lives in `ui/Theme.kt`, and screens use its names (`Ink`, `Muted`, `Paper`,
`Hairline` and so on), never a literal.

- **Light** is exactly the design's palette: ink `#111111` on paper `#FAFAFA`.
- **Dark** mirrors it: paper and ink swap, each tint keeps its strength over the dark paper, and
  muted text is `#858585` so it keeps light mode's 5.1:1 contrast.
- The item dots, the green "On" and the screen saver (grey on black) are the same in both.

`res/values-night/styles.xml` gives the window the dark paper before the first frame.

### Type

[Inter Tight](https://github.com/googlefonts/inter-tight) ships as static instances at 200, 250,
300 and 400, cut from the variable font, so each weight renders exactly on every phone.
`ui/Text.kt` lays text out in CSS line boxes: when a line height is tighter than the font, it trims
the overflow above the first line and below the last as a browser does, so clocks and titles sit
where the design measures them.

## License

The code is released under the [MIT License](LICENSE).

Inter Tight is © The Inter Project Authors and licensed under the
[SIL Open Font License 1.1](licenses/InterTight-OFL.txt).
