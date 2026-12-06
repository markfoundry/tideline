# Tideline privacy policy (draft)

Draft for Google Play. Items in `[owner to confirm]` need the owner's answer before this is published. Publish it at a public web address that is not a PDF, and use that same address in Play Console and in the app (`privacy_policy_url` in `android/app/src/play/res/values/play_strings.xml`).

**Last updated:** [date, owner to confirm]
**Applies to:** Tideline for Android (package `com.markfoundry.tideline`), from Google Play. The build offered on GitHub is the same app plus an update check: it also asks GitHub (`api.github.com`) whether a newer version exists, at most once a day and when you ask, and downloads an update from GitHub when you choose to. The Google Play build has no such code.
**Developer:** [developer name as it will appear on Google Play, owner to confirm]

Tideline shows what is playing in your music app as a home-screen widget, a lyrics screen and an optional floating lyric line. It has no accounts, no ads and no analytics. This page says exactly what it reads, what leaves your phone, what stays on it, and how to remove it.

## What Tideline reads

Tideline reads the media session of your music player. Android only shares media sessions with apps that have **notification access**, which is why Tideline asks for it. From the media session it reads:

- the song title, artist, album and length,
- whether the song is playing or paused, and where it is in the song,
- the cover art the player supplies (an image, or the web address of an image),
- the name of the player app,
- the identifier the player gives the song (for example Spotify's track id). It is used on the phone to remember which lyrics belong to which song, and is never sent anywhere.

Tideline also sends play, pause, next, previous and seek commands to the player when you tap the widget or the lyrics screen.

Tideline does **not** read, keep or send the content of your other notifications. The notification access it holds is used only to reach the media session. By default only Spotify is followed. If you turn on **Any player** in the settings, other apps that show media controls (a video app or a browser, for example) are followed too, and what they report is treated in the same way as described here.

## What leaves your phone

Tideline makes these network requests, all over HTTPS:

| To | When | What is sent |
|---|---|---|
| LRCLIB (`lrclib.net`), a free public lyrics service run by someone else | A new song starts and **Show lyrics** is on | The song title, artist, album and length in seconds, as query parameters. If that finds nothing, a second request with the title and artist. |
| The server a cover image comes from | A new song starts and the player supplies a web address for the cover instead of the image itself. This does not depend on **Show lyrics**. | A plain request for that image |

Every request carries an app name and version in the User-Agent header (`Tideline/<version> (https://github.com/markfoundry/tideline)`), as LRCLIB asks, and, as for any internet request, the server can see your IP address. Tideline sends no account, device identifier, advertising identifier, location or contact detail, because it has none of them. Advertisements in Spotify are skipped and are not looked up.

Lyrics are looked up for the song you are listening to, so the title, artist and album of what you listen to reach LRCLIB. You can stop this at any time with **Show lyrics** off: nothing is then sent to LRCLIB. What LRCLIB does with the requests it receives is governed by LRCLIB, not by Tideline. [owner to confirm: link to LRCLIB's own privacy statement, if it has one]

Nothing is sent to the developer. Tideline has no server of its own.

## What is stored on your phone

Everything below is in Tideline's private storage. Tideline tells Android to leave all of it out of cloud backups and out of phone-to-phone transfers, so it is not copied to a backup or to a new phone.

- The song that is playing now: title, artist, album, length, position, player name, plus the cover image and a blurred copy of it, so the widget can draw them. This is removed when the player stops or when notification access is taken away.
- The lyrics of the current song, and a cache of lyrics already looked up (so a song is not looked up twice). The cache can be cleared in Android settings.
- Your settings: widget style, Show lyrics, Any player, Floating lyrics and where you dragged the floating line.

## What Tideline does not do

- No account, sign-in or profile.
- No analytics, crash-reporting or advertising software, and no advertising identifier.
- No sale of data, and no sharing of data except the lyrics lookups described above. The cover download sends no song details, only the request for the image.
- It does not read your screen, other apps, your messages, contacts, location, photos or files.

## Permissions

- **Notification access:** to read the media session, as above. You switch it on in Android settings after Tideline explains it, and can switch it off there at any time. Without it Tideline shows nothing playing.
- **Display over other apps:** only for the optional floating lyric line. It draws that one line and does not read or record what is on the screen. Off by default.
- **Internet:** for the requests in the table above.

## Your choices and deleting your data

- Turn off **Show lyrics** to stop all lyrics lookups. A cover that the player supplies as a web address is still downloaded; players that hand over the image itself cause no download. Turn off **Floating lyrics** or remove the permission in Android settings to stop the floating line. Take back notification access in Android settings to stop Tideline seeing what plays.
- Everything Tideline stores is on your phone. To delete it, open Android Settings, Apps, Tideline, Storage, and choose **Clear data** (or uninstall Tideline). Tideline holds no data about you anywhere else, so there is nothing for the developer to delete.
- To ask LRCLIB about requests it has received, contact LRCLIB. [owner to confirm: LRCLIB contact or policy link]

## Children

Tideline is not aimed at children. [owner to confirm: target audience answer in Play Console]

## Changes

If this policy changes, the new version is published at this address with a new date.

## Contact

Questions or requests: open an issue at https://github.com/markfoundry/tideline/issues, or write to [contact email].

---

Tideline is an independent project and is not affiliated with or endorsed by Spotify. Spotify is a trademark of Spotify AB.
