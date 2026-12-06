# Data safety form answers (draft)

Answers for the **Data safety** section of Play Console, each with the code that proves it. Paths are under `android/app/src/`. The form's exact wording and data-type names change over time: check each answer against the live form. Where a category mapping or a policy reading is a judgement call it says `[owner to confirm]`.

## What the app does with data, in one paragraph

Tideline reads the title, artist, album and length of the current song from the player's media session, keeps it on the phone, and sends the title, artist, album and length to **LRCLIB** (`https://lrclib.net`, a third party) to fetch lyrics. Those are the only song details that leave the phone. The one other request is the download of a cover image when the player supplies a web address for it: it carries no song details, but the server it goes to sees the request and the phone's IP address. There are no accounts, no analytics, no ads and no developer server.

## Top-level questions

| Question | Answer | Evidence |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** (song details, sent to LRCLIB) | `main/java/com/priyanshu/tideline/data/LyricsRepository.kt`: `lyrics()` builds `track_name`, `artist_name`, `album_name`, `duration` from `NowPlaying` and calls `request()` |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | The only hosts are `https://lrclib.net/api/...` (hard-coded in `LyricsRepository.request`) and a player-supplied cover address, which `data/CoverDownload.kt` refuses unless it is `https`, at the first address and at every redirect (`CoverDownloadTest`). There is also no `networkSecurityConfig` and `targetSdk` is 36, so the platform blocks cleartext HTTP as well, but the app does not rely on that. |
| Do you provide a way for users to request that their data be deleted? | `[owner to confirm]`. Suggested: **No**, with the explanation that the developer holds no data; users clear local data in Android settings or uninstall | There is no account and no developer server. Local data is in app storage only: `data/TidelineStore.kt`, `data/LyricsRepository.kt` (cache), `Prefs.kt`. `AndroidManifest.xml` has `allowBackup="false"`, and `res/xml/data_extraction_rules.xml` (Android 12 and later) and `res/xml/backup_rules.xml` (older) exclude every storage area from cloud backup and device-to-device transfer. |
| Has the app committed to the Play Families Policy? | No. Not aimed at children | `[owner to confirm]` target audience |
| Independent security review | No | none done |

## Data types

### Collected and shared: song details

| Field in the form | Answer |
|---|---|
| Data type (closest fit) | **App activity, Other actions** (what the user is listening to). Alternatives considered: Audio files, Music files (rejected: Tideline sends no music files). `[owner to confirm the mapping in the live form]` |
| Collected | Yes |
| Shared | Yes, with **LRCLIB** (a third-party lyrics service). `[owner to confirm]` whether the form's "service provider" exception applies: LRCLIB only answers the lookup, but it is not the developer's processor, so the conservative answer is Shared. |
| Processed ephemerally | No: LRCLIB's retention is not known to Tideline, so do not claim ephemeral processing |
| Required or optional | **Optional**: **Show lyrics** off sends nothing to LRCLIB (`MediaTracker.loadLyrics` returns before the request when `Prefs.lyricsEnabled` is false) |
| Purpose | **App functionality** (finding lyrics for the song you are playing). Not advertising, not analytics, not personalisation. |

What exactly is sent (`LyricsRepository.kt`):

- `GET https://lrclib.net/api/get?track_name=...&artist_name=...&album_name=...&duration=<seconds>`
- If that returns 404, `GET https://lrclib.net/api/search?track_name=...&artist_name=...`
- Headers set by Tideline: `User-Agent: Tideline/<versionName> (https://github.com/markfoundry/tideline)` (`data/UserAgent.kt`) and `Accept: application/json`. No cookies, no authorisation header.
- No identifier is included: the player's track id (`MEDIA_ID`) is used only as the local cache key and is not in the request. Spotify ads (`spotify:ad...` ids) are skipped before any request.
- Timeouts: 10 s connect and 10 s read.

### IP address

Every network request exposes the phone's IP address to the server it goes to. Tideline does not collect it and the developer never receives it. Whether the live form wants it declared for the LRCLIB lookups is `[owner to confirm]`: read Play's help text on IP addresses and network requests for the current rule.

### Data types answered "not collected"

| Category | Answer | Why |
|---|---|---|
| Location | Not collected | No location permission or API in the code |
| Personal info (name, email, user id, address, phone, race, politics, orientation, other) | Not collected | No accounts, no forms |
| Financial info | Not collected | No payments |
| Health and fitness | Not collected | n/a |
| Messages (emails, SMS, other in-app messages) | Not collected | `media/NowPlayingListener.kt` overrides only `onListenerConnected` and `onListenerDisconnected`; it never reads notification content |
| Photos and videos | Not collected | Only the cover image the player supplies, which stays on the phone (`data/ArtProcessor.kt`) |
| Audio files (voice, music files, other) | Not collected | No audio is read or recorded |
| Files and docs | Not collected | No storage permission |
| Calendar, Contacts | Not collected | No such permissions |
| Web browsing | Not collected | n/a. With **Any player** on, a browser's media title is treated like any other song, see below. |
| App info and performance (crash logs, diagnostics, other) | Not collected | No crash-reporting or analytics library: the dependencies in `app/build.gradle.kts` are AndroidX, Compose, Glance and coroutines |
| Device or other IDs (advertising id, android id) | Not collected | Not read anywhere in the code |

Note for the answer above: with **Any player** switched on, whatever title and artist another media app reports (a video, a podcast) is looked up on LRCLIB like a song. It is off by default, and it is the same data type, so it does not change the answers above. The privacy policy says so.

## Security practices

- Data is encrypted in transit: **Yes** (see above).
- Deletion request mechanism: see the top-level table.
- Play Families Policy: not applicable.
- Independent security review: **No**.

## Other claims the privacy policy makes, and where they come from

| Claim | Evidence |
|---|---|
| No analytics or ads | No such dependency in `app/build.gradle.kts`; no ad id read |
| Settings and now-playing data are not in cloud backups or phone-to-phone transfers | `AndroidManifest.xml`: `android:allowBackup="false"`, `android:dataExtractionRules` and `android:fullBackupContent`, both excluding every domain (`BackupRulesTest`). `allowBackup="false"` alone does not stop device-to-device transfer on every phone. |
| Now-playing data removed when access is revoked | `media/NowPlayingListener.kt` `onListenerDisconnected` and `media/MediaTracker.kt` `TrackerHolder.forget` |
| Cover images fetched from a player-supplied address use HTTPS only (the first address and every redirect), follow at most 3 redirects, and are limited to 8 MB and 15 s in total, redirects included | `data/CoverDownload.kt` (`isHttps`, `MAX_BYTES`, `TOTAL_MS`): each hop starts only if time is left and gets half of it as its connect and read timeouts, and a watchdog closes a connection still reading at the deadline. Proved by `CoverDownloadTest`, including a slow local server. Called from `media/MediaTracker.kt` `artBitmap`. |
| A redirect is refused when its target name resolves, at that moment, to this phone or a private, link-local or carrier-shared address | `CoverDownload.isPrivate`, `CoverDownloadTest`. What this does not cover: the first address a player supplies is not checked, and a name that resolves differently when the connection is made (DNS rebinding) is not caught. Do not describe this as a guarantee. |
| Nothing is looked up or downloaded before the in-app disclosure is accepted | `core/Consent.kt`, `Prefs.disclosureAccepted`, `ConsentTest` |
| The GitHub (direct) build also contacts `api.github.com` when you check for updates | `direct/java/.../update/GithubReleaseFetcher.kt`. **The Play build has no such code**: see `docs/play/RELEASING.md` for the dex check. |

## Recheck before every release

- Any new dependency, permission or network call changes these answers. Re-run the permission dump in `RELEASING.md` and compare.
- Play compares this form with what the app does. A mismatch is a policy violation, so when in doubt over-declare and say why.
