# Lissen — Android TV fork

This is a fork of [Lissen](https://github.com/GrakovNe/lissen-android), an Android
audiobook and podcast player for [Audiobookshelf](https://github.com/advplyr/audiobookshelf)
servers. The fork adds Android TV support.

This file documents only what the fork changes. For everything else about the app, read
the upstream [README](README.md).

- Changes of the fork: [CHANGELOG.md](CHANGELOG.md)
- License: [LICENSE](LICENSE) (MIT, from upstream)
- Notices of the components: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)

## About this fork

Read these points before you use the fork:

- **This fork exists mostly for my own use.** I add a feature when I want it on my own TV.
  The priorities follow my listening habits, not a roadmap.
- **AI tools write most of the code here.** Review the code with this in mind.
- **I am a software QA professional, not a programmer.** I am comfortable with tests,
  with the reproduction of a problem, and with an exact description of it. I am less
  comfortable with a debate about architecture, or with new code from nothing.
- **Upstream can take any of this.** If the main Lissen project wants a part of this fork,
  take it. No attribution and no coordination are necessary. I am happy to answer a
  question. But please do not expect deep technical expertise or continued support from
  me.

## How it works

**One APK, detection at run time.** There are no build flavors, no separate TV module,
and no separate TV activity. The app finds the form factor at run time and changes to the
TV layouts. The primary signal is the TV mode of `UiModeManager`. The secondary signal is
the leanback system feature. The same APK runs on a phone, a tablet, and a TV.

**A leanback-ready manifest.** The app appears in the Android TV launcher with a TV
banner. It declares touchscreen, location, and portrait as optional. As a result, the app
installs on a device that has no touchscreen.

**A TV UI, and one shared base.** The TV screens are under `ui/adaptive/tv/`. They do
presentation only. They use the same ViewModels, the same playback service, and the same
data layer as the phone UI. Playback, offline downloads, and server sync do not change.

## TV features

**D-pad-first screens.** The library, the player, the login, and the settings each have a
10-foot layout with overscan-safe padding. The library has a continue-listening row and a
cover grid. The player has a transport row, a seekable progress bar, and a chapter list at
the side. Each control is focusable and shows a visible focus state. There are no
touch-only gestures. The Media3 session handles the media keys for play, pause, fast
forward, and rewind.

**Screen dimming.** The player has an optional screensaver for inactivity. After a
timeout of playback with no remote input, the screen fades to a scrim. The scrim shows the
book title, the current chapter, and the progress of the chapter. A key press wakes the
screen. The same key press also acts on the app, as if the scrim were not there. A second
setting dims the screen immediately when playback starts, together with the normal timer.
You configure both settings on the TV settings screen.

**Tighter progress sync on TV.** When you press play, the app pulls the newest position
from the server and resumes there. This is useful when you also listen on another device.
When you press pause, the app pushes the current position at once. This applies to the
on-screen buttons, the remote media keys, and the notification.

**Newest-wins sync on refresh.** The refresh button of the library does a true two-way
progress sync before it reloads. The side that changed most recently wins. The app pulls
the server progress for each book when that progress is newer than the local copy. Thus a
downloaded book resumes at the correct position, even offline afterwards. If the book in
the player got newer server progress, the app seeks there. If it did not, the app pushes
the local position to the server as before. A podcast reconciles the position of each
episode when you open the episode.

## Building and installing

Build the app exactly as upstream does. The build needs an Android SDK and Java 21.

1. Build the debug APK:
```bash
./gradlew assembleDebug
```
2. Connect to the TV:
```bash
adb connect <tv-ip>:5555
```
3. Install the APK:
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Relationship to upstream

The fork tracks upstream with as little friction as possible. The TV code lives in new
files. The few shared files that the fork touches are the manifest, the navigation
dispatch, and the dependency lists. Each one gets a small additive insertion only.

The changes stay in small, self-contained commits. Thus you can offer one piece upstream
on its own. This `README-TV.md` belongs to the fork. It is separate from the upstream
`README.md` on purpose.
