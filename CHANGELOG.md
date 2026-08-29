# Changelog

This file records the changes of the **Android TV fork** of Lissen. It does not repeat
the changes of the upstream project. For the upstream changes, read the
[releases of Lissen](https://github.com/GrakovNe/lissen-android/releases).

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## How this changelog works

The fork tracks the version of upstream. Each entry names the upstream version that the
fork merged.

- Each change goes into the `Unreleased` section, in the same commit as the code.
- Group each change under `Added`, `Changed`, `Fixed`, `Deprecated`, `Removed`, or
  `Security`.
- Write one line for each user-visible change. Do not record an internal refactor.
- The maintainer starts a version bump and cuts a release. At that time, rename
  `Unreleased` to the new version with its date, then open a new `Unreleased` section.

## [Unreleased]

Based on upstream Lissen 1.11.12.

### Added

- Android TV support in the same APK as the phone app. The app finds the form factor at
  run time and shows the TV screens. There are no build flavors and no separate TV
  module.
- Leanback entries in the manifest. The app appears in the Android TV launcher with a TV
  banner. Touchscreen, location, and portrait are optional. Thus the app installs on a
  device that has no touchscreen.
- D-pad-first TV screens for the library, the player, the login, and the settings. Each
  screen has a 10-foot layout with overscan-safe padding. Each control is focusable and
  shows a visible focus state.
- An inactivity dim overlay for the TV player. After a timeout of playback with no remote
  input, the screen fades to a scrim. The scrim shows the book title, the current
  chapter, and the progress of the chapter. The timeout and the opacity are settings.
- A setting to dim the TV screen immediately when playback starts. This setting works
  together with the inactivity timer.
- Progress sync with the server on TV play and TV pause. Play pulls the newest position
  from the server and resumes there. Pause pushes the current position at once. This
  applies to the on-screen buttons, the remote media keys, and the notification.
- A newest-wins two-way progress sync on the TV library refresh. The refresh gets all
  server progress first. Then it writes the newer server entries into the local cache.
  Then it seeks the loaded book if the server progress is newer. Then it pushes the local
  position to the server.
- Refresh feedback and sync-result toasts in the TV UI.
- `README-TV.md`, which documents the fork.

### Fixed

- The refresh spinner of the TV library was invisible. The spinner now inherits the
  content color of the button.

### Notes

- A key press passes through the TV dim overlay to the focused control. The key wakes the
  screen and acts on the app at the same time.
- The media keys stay with the Media3 session. The UI layer does not handle them.
