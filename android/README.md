# Tideline for Android

The Android version of Tideline: a Spotify home-screen widget with track info, controls and synced lyrics, plus a full-screen lyrics view. Same glass look and the same lyrics source ([LRCLIB](https://lrclib.net)) as the Mac app.

<p align="center">
  <img src="../docs/android-style-art.png" width="220" alt="Art style">
  <img src="../docs/android-style-clean-light.png" width="220" alt="Clean style, light">
  <img src="../docs/android-style-clean-dark.png" width="220" alt="Clean style, dark">
  <img src="../docs/android-lyrics.png" width="99" alt="Lyrics screen">
</p>

- **Widget** in three styles you pick in settings, each for 2x2, 4x2, 4x1 and taller: **Card** (the default, laid out like the Mac widget: a rounded cover card on a backdrop tinted from the cover, title, the current lyric line, a thin bar with the time played and the time left, round play button; the tall sizes show more lyric lines), **Art** (the cover fills the card, title with a round play button, a hairline progress line with a tick) and **Clean** (a plain white or black card that follows light and dark mode, thin bar with times, big glyph controls). The current lyric line shows on the wide sizes when lyrics are on.
- **Lyrics bubble** in the widget's top right corner (Card and Art): tap it to switch lyrics off or on without opening the app. Filled is on, an outline is off. Off, or a song with no synced lyrics, shows the cover across the whole widget instead of an empty lyric line.
- **Tap the widget** to open Spotify (or whichever player it is showing).
- **Floating lyrics** (optional): one lyric line that floats over other apps while a song plays, so lyrics stay in view when you use something else. Drag it anywhere, tap the cross to close it. It appears only while a song plays and has synced lyrics, and hides when paused, when the screen is off, or when lyrics are off.
- **Lyrics screen**: open it from the app. Lyrics glide so the current line stays near the top, tap a line to jump to it, drag the bar to seek.
- **Settings** (the app icon): widget style, notification access status, "any player" switch (Spotify only by default), **Show lyrics** switch (off: nothing is fetched and the cover art fills the widget), **Floating lyrics** switch, battery hint, add-widget button, **Check for updates** with its daily-check switch (direct build only), and the version number.

## Install

**Ready-built:** download `TidelineAndroid-<version>.apk` from the [Releases page](https://github.com/markfoundry/tideline/releases/latest) and open it on the phone. Allow your browser or file manager to install unknown apps when Android asks. Releases are signed with a release key and your own builds with the debug key, so Android will not update one over the other: remove a self-built Tideline once before installing the download (and the other way round).

**Installed an early version?** The app id changed from `com.priyanshu.tideline` to `com.markfoundry.tideline`. Android sees a different app, so the old one will not update in place (and its in-app update would install the new app beside it). Uninstall the old Tideline once, then install the new one. There is no account: you only lose your widget placement and settings.

**From source:** you need a phone with USB debugging or wireless debugging on, and Android Studio installed (it provides the JDK and the SDK).

```bash
android/scripts/install.sh
```

It builds a release APK, signs it with the debug key (personal use, no keystore in the repo) and installs it on the connected phone. No phone connected: it only builds and prints the APK path.

Wireless debugging: Settings, Developer options, Wireless debugging, Pair device with pairing code, then:

```bash
adb pair <ip>:<pairing-port>
adb connect <ip>:<connect-port>
```

Then on the phone, once:

1. **Notification access.** Open Tideline, tap Grant access, switch Tideline on. Android only shows what is playing to apps with this permission. Tideline uses it for media sessions only.
2. **Greyed-out switch?** Android 13+ blocks notification access for apps installed outside the Play Store. Settings, Apps, Tideline, the three dots at the top right, Allow restricted settings. Then grant access again.
3. **Battery.** Settings, Apps, Tideline, Battery, Unrestricted. Samsung's battery manager otherwise freezes the app and the widget stops moving.
4. **Widget.** Tap Add widget in the app, or touch and hold the home screen, Widgets, Tideline.
5. **Floating lyrics (optional).** Turn on Show over other apps in the app. Android opens Display over other apps: allow Tideline, go back, and the switch is on.

## How it works

- `NowPlayingListener` is a notification listener that does nothing except give the app access to media sessions. `MediaTracker` watches the Spotify session (`com.spotify.music`), works out the playback position from the player's timestamp, and writes the state to `filesDir` as soon as the cover is in (it waits at most 0.5 s for it, so the first draw is not half empty) and again when the lyrics arrive. A player event is acted on at once, with one more read about 80 ms later, and a moment of "no session" in the middle of a track change is ignored for 1.5 s. With "any player" on, a playing session wins, then a paused one that has a track.
- `ArtProcessor` prepares a sharp cover and a pre-blurred backdrop, because widgets cannot blur and have a hard bitmap memory cap.
- `FloatingLyrics` adds a small window of type `TYPE_APPLICATION_OVERLAY` (the `SYSTEM_ALERT_WINDOW` permission) holding a Compose pill. It has its own 100 ms clock so the line stays in step, and the tracker asks it to show or hide whenever playback, lyrics, the screen or the setting change.
- The widget (Jetpack Glance) redraws on each lyric line and every few seconds for the progress bar, only while playing and the screen is on. Play/pause flips the stored state first and redraws, then tells Spotify, so the button changes at once.
- The update check (`update/`, direct build only: the Play build has none) asks GitHub's `releases/latest` (no token, ETag cached) on **Check for updates** and at most once a day when the app opens. It offers the `TidelineAndroid-*.apk` of a newer release that is not a prerelease. **Download** uses DownloadManager into the app's own Download folder, checks the file against the release's `SHA256SUMS.txt`, and opens the system installer through a FileProvider (Android asks once to allow installs from Tideline). The check is mandatory: if the checksum file is missing, cannot be fetched or does not list the APK, or the file does not match, nothing is installed and the banner says why. A download that fails, receives no bytes for a minute or runs longer than 15 minutes is cancelled, its partial file is deleted, and the release page opens in the browser instead.
- Lyric timing is the same as the Mac app: lines show 250 ms early (a late line reads as lag, an early one does not).

## Limits

- Samsung One UI reports a widget bigger than it shows it (`hsResizeRatio`, 0.83 on a Galaxy S24) and honours the font-size setting inside it. The layout undoes both, so sizes are what you see. Other launchers report real sizes.
- A widget is a set of images, not a live view: it cannot animate or blur. The lyric line changes, it does not glide. The lyrics screen does glide.
- Spotify only by default. "Any player" in settings also follows YouTube Music, browsers and others, but lyric matching depends on the app reporting a clean title and artist.
- The floating line is a window over other apps, so Android asks for the Display over other apps permission, and apps that hide overlays (some banking apps, the lock screen) hide it too.
- Spotify's ad breaks report odd metadata, so the widget may show the ad until the next song.

## Develop

```bash
cd android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug testDirectDebugUnitTest testPlayDebugUnitTest lintDirectDebug lintPlayDebug
```

- Two flavours. `direct` is the GitHub release and sideload build, with the in-app updater and the `REQUEST_INSTALL_PACKAGES` permission. `play` is the Google Play build: no updater, no install permission, an About group instead of the Updates group. Their code lives in `app/src/direct` and `app/src/play`, behind `HomeFlavor` (`ui/HomeFlavor.kt`); everything else is shared. `assembleDirectRelease` builds the APK the release workflow publishes (`app/build/outputs/apk/direct/release/app-direct-release.apk`), `bundlePlayRelease` builds the Play bundle. See [`docs/play/RELEASING.md`](../docs/play/RELEASING.md).
- Version and signing come from the build: `-PversionName=1.2.3 -PversionCode=10203` set the version, and the `TIDELINE_KEYSTORE_FILE`, `TIDELINE_KEYSTORE_PASSWORD`, `TIDELINE_KEY_ALIAS` and `TIDELINE_KEY_PASSWORD` environment variables (or `-P` properties) switch the direct release build to the GitHub release key. The play build has its own four names (`TIDELINE_PLAY_...`) for the Play upload key, so neither key can sign the other build. Without them it is version 0.1.0 signed with the debug key, and the build says which key signed what. GitHub Actions does this for releases: see [`docs/RELEASING.md`](../docs/RELEASING.md).
- `core/` is plain Kotlin (models, LRC parser, lyric timeline, JSON) with JVM tests. Everything else depends on it.
- The debug build has `FakePlayerActivity`, which publishes a fake media session so you can see the widget with no Spotify:
  `adb shell am start -f 0x10008000 -n com.markfoundry.tideline/com.priyanshu.tideline.debug.FakePlayerActivity --es mode lyrics` (or `nolyrics`; `--es art pale` gives a light cover, `--es title` and `--es artist` set long names; add `--ez pin true` to request the widget, `--ez floating true` for the floating line; on an emulator allow it first with `adb shell appops set com.markfoundry.tideline SYSTEM_ALERT_WINDOW allow`). Drive it with `adb shell am broadcast -a com.markfoundry.tideline.FAKE --es act toggle` (or `play`, `pause`, `next` for a new track), and the log shows how long the widget took: `adb logcat -s Tideline | grep composed`. On an emulator, grant the listener first:
  `adb shell cmd notification allow_listener com.markfoundry.tideline/com.priyanshu.tideline.media.NowPlayingListener`.
- `WidgetPreviewActivity` (debug) draws the widget at the sizes a Galaxy S24 reports (2x2, 4x2, 4x1, 4x3, 4x4), scaled the way One UI does, so you can iterate on an emulator: run the fake player, then
  `adb shell am start -f 0x10008000 -n com.markfoundry.tideline/com.priyanshu.tideline.debug.WidgetPreviewActivity` (try `adb shell settings put system font_scale 0.8` first; add `--es style CARD`, `ART` or `CLEAN` to pick the style, `--es sizes 2x2,4x2` to draw only some sizes, `--ez lyrics false` on the fake player for the lyrics-off look, and `adb shell cmd uimode night yes` for dark).
- Release is **not minified** on purpose. R8 strips constructors that WorkManager (used by Glance) and Room create by reflection, and the widget then never leaves its loading spinner. The keep rules are in `app/proguard-rules.pro` if you want to try again.
- Glance gotchas that cost time: during an active session `update()` does not re-run `provideGlance`, so the widget reads a revision key from its state and `refresh()` bumps it. `ActionCallback` classes need a public no-argument constructor.

## Troubleshooting

- **Widget says Nothing playing while music plays.** Notification access is off (check the app), or the app is battery-restricted, or Spotify's own "Show on lock screen / notification" media controls are disabled so it publishes no media session.
- **Widget stuck on a spinner.** You installed a minified build. Use `install.sh`.
- **Lyrics wrong or missing.** LRCLIB has no synced lyrics for the track. The cover layout shows instead. Matching uses title, artist and duration (within 2 s).
- Logs: `adb logcat -s Tideline`. The first real Spotify session logs its metadata keys (`MediaTracker.loadArt`).
