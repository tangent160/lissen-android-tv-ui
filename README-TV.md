# Lissen — Android TV Fork

This fork of [Lissen](https://github.com/GrakovNe/lissen-android), an Android audiobook and
podcast player for [Audiobookshelf](https://github.com/advplyr/audiobookshelf) servers, adds
Android TV support. This file documents only what the fork changes; see the upstream
[README](README.md) for everything else about the app.

## About this fork

A few things worth knowing up front:

- **This fork exists mostly for my personal use.** Features are added when I want them on my
  own TV, and priorities follow my own listening habits rather than a roadmap.
- **Changes are heavily AI-assisted.** Most of the code here is written with AI tooling —
  review the code accordingly.
- **I'm a software QA professional, not a programmer.** I'm comfortable testing, reproducing,
  and describing problems precisely — less so debating architecture or writing code from
  scratch.
- **Upstream is welcome to any of it.** If the main Lissen project wants to adopt anything from
  this fork, go right ahead — no attribution or coordination needed. I'm happy to answer
  questions if asked, but please don't expect much technical expertise or ongoing support from
  me.

## How it works

- **Single APK, runtime detection** — there are no build flavors and no separate TV module or
  activity. The app detects the form factor at runtime (`UiModeManager` TV mode, with the
  leanback system feature as a fallback) and switches to TV layouts. The same APK runs on
  phones, tablets, and TVs.
- **Leanback-ready manifest** — the app appears in the Android TV launcher (with a TV banner)
  and declares touchscreen, location, and portrait support as optional, so it installs on
  touchless devices.
- **TV UI, shared everything else** — TV screens (library, player, login, settings) live under
  `ui/adaptive/tv/` and are presentation-only: they reuse the same ViewModels, playback service,
  and data layer as the phone UI. Playback behavior, offline downloads, and server sync are
  unchanged.

## TV features

- **D-pad-first screens** — 10-foot layouts with overscan-safe padding for the library
  (continue-listening row plus cover grid), player (transport row, seekable progress bar, side
  chapter list), login, and settings. Every control is focusable with a visible focus state; no
  touch-only gestures. Media keys (play/pause, fast-forward, rewind) are handled by the Media3
  session.
- **Screen dimming** — an optional inactivity screensaver for the player: after a configurable
  timeout of playback without remote input, the screen fades to a configurable-opacity scrim
  showing the book title, current chapter, and chapter progress. Any key press wakes the screen
  and still acts on the app as if the scrim were not there. An additional "dim immediately on
  play" setting dims the moment playback starts, alongside the normal timer. Both are configured
  in the TV settings screen.
- **Tighter progress sync on TV** — pressing play pulls the latest listening position from the
  server and resumes from there (handy when you also listen on other devices), and pressing
  pause pushes the current position immediately. This applies to the on-screen buttons, remote
  media keys, and the notification alike.
- **Newest-wins sync on refresh** — the library refresh button runs a true two-way progress
  sync before reloading: whichever side changed most recently wins. Server progress that is
  newer than the local copy is pulled for every book (so locally downloaded books resume at the
  right spot even offline afterwards), and if the book loaded in the player got newer server
  progress it is seeked there; otherwise the local position is pushed to the server as before.
  Podcast per-episode positions still reconcile when the episode is opened.

## Building and installing

Build exactly as upstream (`./gradlew assembleDebug`; requires an Android SDK and Java 21) and
sideload the APK onto the TV, e.g.:

```bash
adb connect <tv-ip>:5555
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Relationship to upstream

The fork is written to track upstream with minimal friction: TV code lives in new files, and the
few shared files touched (manifest, navigation dispatch, dependency lists) receive only small
additive insertions. Changes are kept in small, self-contained commits so individual pieces can
be offered upstream. This `README-TV.md` is fork-only and intentionally separate from the
upstream `README.md`.
