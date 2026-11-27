# Tideline

A macOS Notification Center widget for Spotify: track info, controls and lyrics. Plus a menu bar lyrics panel with live, line-by-line synced lyrics.

![widgets](docs/preview-medium-dark-paused.png)

- **Widget** (small, medium, large): album art, title, artist, progress, previous / play-pause / next buttons, and the current lyric line (large shows the next three).
- **Lyrics panel** (menu bar icon): synced karaoke-style lyrics that follow the song. Click a line to jump to it.
- Lyrics come from [LRCLIB](https://lrclib.net) (free, no key). Spotify only, through its own AppleScript interface.

![panel](docs/preview-panel-dark.png)

**On Android?** There is an Android app in [`android/`](android/README.md): the same widget and lyrics, as a home-screen widget.

## Install

Needs macOS 14+, Xcode, [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`) and the Spotify desktop app.

```sh
scripts/install.sh            # tests, builds Release, copies to /Applications, launches
scripts/install.sh uninstall  # removes the app and its data
```

Then:

1. When macOS asks whether Tideline may control Spotify, allow it (System Settings > Privacy & Security > Automation).
2. Click the date and time, choose **Edit Widgets**, find **Tideline** and add it.
3. Optional: right-click the menu bar icon for **Launch at login**.

### Menu bar icon

macOS already has media controls in the menu bar, so the Tideline icon is optional. Right-click it and untick **Show in menu bar** (or use the settings window). The widget keeps working. To bring the icon back, open Tideline again from Spotlight or Applications: that opens a small settings window with the toggle, launch at login, and an **Open lyrics window** button, so you can still use the lyrics panel while the icon is hidden.

The build is ad-hoc signed, so no Apple ID is needed. After a rebuild macOS may ask for the Automation permission again (the grant is tied to the signature). With a team: `DEVELOPMENT_TEAM=XXXXXXXXXX CODE_SIGN_IDENTITY="Apple Development" scripts/install.sh`.

## How it works

```
Spotify.app --(PlaybackStateChanged notification + AppleScript)--> Tideline host (menu bar agent)
Host --> ~/Library/Application Support/Tideline/{now.json, lyrics.json, art-*.jpg}
Host --> WidgetCenter.reloadTimelines
Widget (sandboxed, read-only access to that folder) --> timeline entry per lyric line
Widget buttons --> Darwin notification --> host runs the AppleScript
```

The widget is sandboxed and cannot script Spotify or fetch images, so the host app does that and the widget only reads files. App Groups need a team ID, so a sandbox read exception on the data folder is used instead (the path lives in one place: `TidelinePaths`).

## Limits (WidgetKit, not bugs)

- No scrolling, sliders or smooth animation in widgets. Lyric lines advance on scheduled timeline entries, which can drift by a second or two, and a seek needs a reload. The panel has no such limits.
- The progress bar and time labels tick by themselves (system timers); everything else updates on Spotify events.
- Play/pause updates the widget instantly: the widget flips the state itself and the app confirms with Spotify afterwards. When a track has no lyrics, the widget uses the cover art as a full-bleed layout instead of an empty lyrics area.
- Lyric lines in the widget slide and fade between entries on a best-effort basis (WidgetKit decides how entry changes animate). The panel scrolls smoothly.
- If the host app is not running, the widget buttons do nothing. Use launch at login.

## Develop

The widget and the panel share one look (`Sources/TidelineUI`: palette, backdrop, art, buttons, type), so change the theme there once.

```sh
swift test               # core: LRC parser, lyric timeline planner, store
swiftlint lint
scripts/preview.sh       # renders the widget views and panel to tmp/preview/*.png
```

`docs/designs.html` has the four design directions that were considered (A, Glass, was built); `docs/PLAN.md` has the plan and open spikes.

## Troubleshooting

- **Widget missing from the gallery**: launch the app once from /Applications, then reopen Edit Widgets. Check with `pluginkit -mAvvv -p com.apple.widgetkit-extension | grep tideline`. If it still does not appear, sign in to Xcode with an Apple ID and rebuild with a team.
- **"Allow Tideline to control Spotify"** in the panel: enable it under Privacy & Security > Automation.
- **No lyrics**: LRCLIB does not have every track; the panel says so.
