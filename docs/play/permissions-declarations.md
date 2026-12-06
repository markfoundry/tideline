# Permission and sensitive access declarations (draft)

The written justifications Google Play asks for, in plain words, plus the exact text of the in-app disclosure. Which declaration forms Play Console shows for these accesses changes over time: `[owner to confirm]` the current list in Play Console under App content, and paste the matching text below into whatever it asks. The same text is useful in the **App access** instructions and in any review appeal.

Paths are under `android/app/src/`. The merged permission list of the play build is: `INTERNET`, `SYSTEM_ALERT_WINDOW`, and four that WorkManager (used by the Glance widget library) adds, see the end. The play build does **not** declare `REQUEST_INSTALL_PACKAGES` and has no code that downloads or installs an app.

## 1. Notification listener access (`BIND_NOTIFICATION_LISTENER_SERVICE`)

**What it is used for:** to find out which song is playing and to control it. Android lets an app read a player's media session only if it holds notification access (`MediaSessionManager.getActiveSessions(component)` throws without it). Tideline reads the song title, artist, album, length and playback position, and sends play, pause, next, previous and seek back to the player. That powers the home-screen widget, the lyrics screen and the optional floating lyric line.

**Why it is core functionality:** Tideline is a now-playing widget with synced lyrics. Without this access it has nothing to show.

**What it does not do:**

- It does not read, keep or send the content of any notification. The service class (`media/NowPlayingListener.kt`) overrides only `onListenerConnected` and `onListenerDisconnected`; there is no `onNotificationPosted` or any other use of notifications.
- It posts no notifications and runs no foreground service.

**What is sent off the phone as a result:** the song title, artist, album and length, to LRCLIB, to find lyrics, and only while **Show lyrics** is on. Separately, when the player supplies a web address for the cover instead of the image, Tideline downloads the image from that address, whatever the lyrics switch says. See `data-safety.md`.

**If the user says no:** the app does not crash. The home screen explains what is missing and offers the setup step again (`ui/SetupChecklist.kt`, `ui/NowPlayingCard.kt`), the widget shows "Nothing playing", and the rest of the settings still work. If access is switched off later, `NowPlayingListener.onListenerDisconnected` stops following, forgets the last song and redraws the widget (`media/MediaTracker.kt` `TrackerHolder.forget`).

**Consent before Android's page opens:** while access is off, the dialog below is shown whenever the user taps a button that would open the notification access page, until it has been accepted once (`MainActivity.openNotificationAccess`, `ui/Disclosure.kt`). Its **Not now** button changes nothing. Once access is on, the Notification access row opens Android's page directly, with no dialog and nothing recorded, so the user can always switch access off.

**Consent before anything is sent:** notification access can also be switched on directly in Android's settings, without the dialog. Access alone is therefore not treated as consent. Tideline keeps its own flag, set only by **Continue** (`Prefs.disclosureAccepted`), and until it is set no lyrics are looked up and no cover is downloaded (`core/Consent.kt`, used by `MediaTracker`). If access is on and the flag is not, Tideline asks by itself once each time it is opened, and again when the user turns Show lyrics on or taps the lyrics button on the widget (which does not change the setting until then). That prompt has the same paragraphs as the dialog below except the last: there is no next screen, so it ends with "Notification access is already on. Continue lets Tideline make these requests. Not now keeps them off: no lyrics are looked up and no cover is downloaded. To switch notification access off, tap Notification access in Tideline at any time. It opens the Android settings page." **Not now** leaves the lookups off.

### Prominent disclosure text, notification access

> **Notification access**
>
> Tideline needs notification access to see which song is playing. It reads what your music player shares for its media controls: the title, artist, album and length of the song, where it is in the song, its cover picture and the name of the player. It also uses the player's play, pause, next and previous controls.
>
> Tideline does not read, keep or send your other notifications or messages.
>
> To find synced lyrics, the title, artist, album and length of the song are sent to the lyrics service LRCLIB (lrclib.net). That happens only while Show lyrics is on.
>
> If your player gives a web address for the cover instead of the picture itself, Tideline downloads the picture from that address. The server it comes from sees the request, as with any download.
>
> Tideline makes no other network requests, and it has no accounts and no analytics.
>
> Only Spotify is followed unless you turn on Any player in the settings. With Any player on, other apps that show media controls are followed too.
>
> On the next screen, switch Tideline on. You can switch it off in Android settings at any time. Tideline then shows nothing playing.

Buttons: **Continue**, **Not now**.

That is the Google Play build, word for word. The dialog lists every network request the build makes, so the GitHub (direct) build, which also has the update check, shows this in place of the paragraph that begins "Tideline makes no other network requests":

> This build of Tideline, from GitHub, also asks GitHub whether a newer version exists: at most once a day when you open the app (you can turn that off in the settings) and when you tap Check for updates. It downloads an update only when you ask. Tideline makes no other network requests, and it has no accounts and no analytics.

The paragraph is the string `disclosure_access_other_requests`, defined once per build (`play/res/values/play_strings.xml`, `direct/res/values/strings.xml`); the rest is in `main/res/values/strings.xml`.

## 2. Display over other apps (`SYSTEM_ALERT_WINDOW`)

**What it is used for:** one optional feature, **Show over other apps** in Tideline's settings. It draws a single small, draggable line of the current lyric over whatever app the user is using, so lyrics stay in view while they use something else (`overlay/FloatingLyrics.kt`, window type `TYPE_APPLICATION_OVERLAY`).

**How it is limited:**

- Off by default. The user switches it on, and Android's permission page opens only after the disclosure below.
- The line appears only while a song is playing, synced lyrics exist, the screen is on and the switch is on, and it hides otherwise (`FloatingLyrics.shouldShow`).
- It has a close button, and it can be dragged. It is not focusable and does not capture input outside its own small pill (`FLAG_NOT_FOCUSABLE`, `FLAG_NOT_TOUCH_MODAL`).
- It does not read, record or capture the screen or other apps, and it shows nothing but the lyric line.

**If the user says no:** the switch stays off and the rest of Tideline works unchanged. If the permission is taken away later, the line disappears and the switch reads off (`MainActivity.onResume`, `Prefs.floatingLyrics && Settings.canDrawOverlays`).

### Prominent disclosure text, display over other apps

> **Show over other apps**
>
> Tideline can float one line of lyrics over other apps while a song plays, so you can keep reading along. For that, Android asks you to allow Display over other apps.
>
> Tideline uses this permission only to draw that one line. It does not read, record or capture what is on your screen or in other apps.
>
> On the next screen, allow Tideline. You can turn the floating line off in Tideline, or take the permission back in Android settings, at any time.

Buttons: **Continue**, **Not now**.

## 3. Internet (`INTERNET`)

Used to fetch lyrics from LRCLIB over HTTPS and, when a player gives a web address for the cover instead of the image, to download that image. Details and exact request fields: `data-safety.md`.

## 4. Package visibility

`AndroidManifest.xml` declares `<queries>` for the package `com.spotify.music` and for the launcher intent (`MAIN` and `LAUNCHER`). It does **not** request `QUERY_ALL_PACKAGES`. They are used for the **Open Spotify** buttons and the widget tap (`getLaunchIntentForPackage`), and for showing the player's name and opening it when **Any player** is on. Nothing is collected about installed apps.

## 5. Permissions added by libraries (not used by Tideline's own code)

The Glance widget library depends on WorkManager 2.7.1, whose manifest adds these (visible in `app/build/outputs/logs/manifest-merger-play-release-report.txt`):

| Permission | Why it is there | Tideline's use |
|---|---|---|
| `WAKE_LOCK` | WorkManager keeps the CPU awake while a job runs | none of its own |
| `ACCESS_NETWORK_STATE` | WorkManager network constraints | none of its own |
| `RECEIVE_BOOT_COMPLETED` | WorkManager reschedules work after a reboot | none of its own |
| `FOREGROUND_SERVICE` | WorkManager's optional foreground service | none: Tideline starts no foreground service, and the merged manifest declares no `foregroundServiceType` |
| `<app id>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | androidx.core, guards dynamically registered receivers | internal, signature level |

`[owner to confirm]` whether Play Console shows a foreground-service declaration for this build. If it does, the honest answer is that Tideline does not use a foreground service. If Play insists on removing the permission, strip `FOREGROUND_SERVICE` and `androidx.work.impl.foreground.SystemForegroundService` in `src/play/AndroidManifest.xml` with `tools:node="remove"` and test the widget on Android 8 to 11 first: WorkManager uses that service for expedited work there.

## 6. App access (instructions for the Play reviewer)

Tideline needs a music player and a permission before it shows anything. Paste this into **App access**:

> Tideline shows the song that is playing in another app. To see it work: (1) Install and open the Spotify app, sign in with any account (a free account is enough) and start playing any song. (2) Open Tideline and tap Allow in the Finish setup card, read the explanation, tap Continue, then switch Tideline on in Android's Notification access list. (3) Go back to Tideline: the song, its cover and, when LRCLIB has synced lyrics for it, the current lyric line appear. (4) Long-press the home screen, open Widgets and add Tideline for the widget. (5) Optional: in Tideline's settings turn on Show over other apps, read the explanation, tap Continue and allow Display over other apps. No sign-in to Tideline is needed because it has no accounts. To test without Spotify, turn on Any player in Tideline's settings and play audio in any app that shows media controls. `[owner to confirm]` a Spotify test account if the reviewer needs one.

## 7. Where the same wording must stay in step

- `ui/Disclosure.kt` (what the user sees), this file (what Play Console and the reviewer see), `docs/play/privacy-policy.md` and `docs/play/data-safety.md`. `DisclosureTest` (and `DisclosureNetworkTest`, one per build) hold the dialog to what the code does: what is read, each network request, no absolute "nothing else leaves" claim, and the GitHub update check in the direct build only. They do not check that this file matches the dialog: after changing the dialog, paste it again here.
