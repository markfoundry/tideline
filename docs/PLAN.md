# Spotify Notification Center widget: plan

Status 2026-11-27: **v0.1 built and installed.** Design A (Glass) picked, lyrics panel in v1, Spotify only, personal use. Ad-hoc signing (no Apple ID): the widget extension registers with the system, and the host + panel run. Widget gallery visibility is confirmed by hand (Edit Widgets).

## Checked on this machine
- macOS 26.5, Xcode 26.5, Spotify installed. **0 code-signing identities** (no Apple ID team in Xcode yet).
- Spotify AppleScript has: `artwork url`, `player position`, `player state`, `playpause`, `next track`, `previous track`, `shuffling`, `repeating`, `sound volume`.
- LRCLIB (free, no key) returns `syncedLyrics` as `[mm:ss.xx]` lines plus plain text. A plain search can hit the wrong album, so query `/api/get` with track + artist + album + duration first.

## Prior art (App Store listings, not tried)
Silicio (widgets + mini player, no lyrics), Spotify4BigSur (old NC controls), YfitopsBar (lyrics, menu bar only). Nothing found that does widget + controls + lyrics together. Try Silicio for 5 min before building.

## Architecture
```
Spotify.app
  -> distributed notification com.spotify.client.PlaybackStateChanged (push)
  -> AppleScript poll for position / artwork url
Host agent (menu bar, LSUIElement, owns all Spotify + network I/O)
  -> writes now.json, art.jpg, lyrics.lrc into an App Group container
  -> WidgetCenter.reloadTimelines
  -> runs AppleScript for prev / play-pause / next
  -> companion panel (popover or floating window): live synced lyrics
Widget extension (WidgetKit, sandboxed, reads the App Group only)
  -> small / medium / large (extra large is desktop only, confirm)
  -> progress = ProgressView(timerInterval:), no reload cost
  -> buttons = AppIntent -> host
  -> lyrics = timeline entry per line (best effort)
```

## Decisions
- Spotify only. MediaRemote is broken since macOS 15.4 and the perl-adapter workaround is fragile.
- Lyrics: LRCLIB `/api/get`, fallback `/search` filtered to +-2 s duration, fallback plain, else "no lyrics". Cache on disk. Skip Spotify's internal lyrics endpoint (sp_dc cookie, ToS risk).
- Widget lyrics are best effort (current line, plus next 3 in large). Live synced lyrics live in the companion panel.
- Personal use first (the widget extension cannot script Spotify, so the host does it).

## Spikes (do before UI)
1. **Signing**: free Apple ID personal team in Xcode; hello widget + App Group appears in the NC gallery on 26.5. Gates everything. Free team may force a re-sign every 7 days; $99 program removes that.
2. **Button intents**: does the widget's AppIntent run in the host process, or do we need Darwin notify / XPC? Measure tap-to-Spotify latency.
3. **Timeline lyrics**: entries 3-5 s apart; measure drift, recovery after pause / seek, and reload budget in practice.
4. **Events**: dump the `PlaybackStateChanged` payload (fields assumed, not yet seen); confirm `artwork url` returns a value.

## Milestones
- M1 track info + art, S/M/L, light/dark/monochrome
- M2 prev / play-pause / next
- M3 lyrics: LRCLIB client + cache, widget lines, companion panel
- M4 polish: launch at login (SMAppService), prefs, icon, notarize if sharing

## Verify
```
# AppleScript (Spotify must be running; first run asks for Automation permission)
osascript -e 'tell application "Spotify" to {name of current track, artist of current track, artwork url of current track, player position}'

# Lyrics, exact match (fill the quotes)
curl -s "https://lrclib.net/api/get?track_name=<track>&artist_name=<artist>&album_name=<album>&duration=<seconds>" | jq '{synced: (.syncedLyrics != null)}'

# Event payload (untested), save as listen.swift, run: swift listen.swift
import Foundation
DistributedNotificationCenter.default().addObserver(forName: .init("com.spotify.client.PlaybackStateChanged"), object: nil, queue: nil) { print($0.userInfo ?? [:]) }
RunLoop.main.run()
```

## Open questions
Decided: A Glass, panel in v1, Spotify only, personal use (ad-hoc signed).
Still open: spikes 2-3 on real use (button latency, lyric-line drift in the widget); Apple Music / browsers later.
