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

Based on upstream Lissen 1.13.6.

### Added

- Android TV support in the same APK as the phone app. The app finds the form factor at
  run time and shows the TV screens. There are no build flavors and no separate TV
  module.
- Leanback entries in the manifest. The app appears in the Android TV launcher with a TV
  banner. Leanback and touchscreen are optional. Thus the app installs on a device that
  has no touchscreen.
- D-pad-first TV screens for the library, the player, the login, and the settings. Each
  screen has a 10-foot layout with overscan-safe padding. Each control is focusable and
  shows a visible focus state.
- An inactivity dim overlay for the TV player. After a timeout of playback with no remote
  input, the screen fades to a scrim. The scrim shows the book title, the current
  chapter, the position in the book with a percentage, the progress of the chapter, and
  the current time. The timeout and the opacity are settings.
- A setting to dim the TV screen immediately when playback starts. This setting works
  together with the inactivity timer.
- Progress push to the server on TV pause. Pause pushes the current position at once.
  This applies to the on-screen buttons, the remote media keys, and the notification.
  Play does not sync.
- A newest-wins two-way progress sync on the TV library refresh. The refresh gets all
  server progress first. Then it writes the newer server entries into the local cache.
  Then it seeks the loaded book if the server progress is newer. Then it pushes the local
  position to the server.
- Refresh feedback and sync-result toasts in the TV UI.
- `README-TV.md`, which documents the fork.
- TV library groups: series, author, genre, narrator, and playlist cards open a row of
  their items below the card.
- A TV library options panel: downloaded only, hide finished, grouping, and sort order.
- TV player panels for bookmarks, downloads (including the entire series), item details,
  and auto-skip of the intro and outro and the podcast episode order.
- A bookmark title on TV that starts as the default title. Accept it or replace it.
- A "finished listening" suggestion panel in the TV player.
- TV settings entries for connection, sleep timer, appearance, and download settings.
- Responsive TV layouts. Padding, cards, side panels, and form widths follow the window
  size, so the TV UI fits other densities, split screen, and picture-in-picture. Text
  sizes do not change. In the player, the cover hides while a panel is open if the window
  is too narrow, and the buttons wrap onto a second line.

### Changed

- Merged upstream Lissen 1.13.6. The TV screens use the new view models of upstream.
- The build needs a JDK 25, as upstream does.

### Removed

- The manifest entries of the fork for location, portrait, and Wi-Fi. Upstream declares
  them now.

### Fixed

- The refresh spinner of the TV library was invisible. The spinner now inherits the
  content color of the button.

### Notes

- A key press passes through the TV dim overlay to the focused control. The key wakes the
  screen and acts on the app at the same time.
- The media keys stay with the Media3 session. The UI layer does not handle them.
