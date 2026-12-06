# Store listing (draft)

Text and facts for the Google Play listing. Limits are the ones Play Console enforced when this was written: check them in the live form. Anything marked `[owner to confirm]` is a decision or a fact the code cannot show.

## Basics

| Field | Draft |
|---|---|
| App name (30 characters max) | `[working title: Tideline, owner to decide]`. Do not put "Spotify" in the name: keep it a plain mention in the description only. |
| Default language | English (United Kingdom or United States) `[owner to confirm]` |
| App or game | App |
| Free or paid | Free. No ads, no in-app purchases. |
| Category | Music and Audio `[owner to confirm]` |
| Tags | `[owner to pick from Play's list]` |
| Contact email | `[contact email]` |
| Website | https://github.com/markfoundry/tideline |
| Privacy policy | https://markfoundry.github.io/tideline/privacy/ (the same address the app links to, `privacy_policy_url` in `android/app/src/play/res/values/play_strings.xml`; the page must be live before the upload) |

## Short description (80 characters max)

```
Synced lyrics and a now-playing widget. Works with Spotify.
```

59 characters. "Works with Spotify" says what it works with and does not read as a Spotify product.

## Full description (4000 characters max)

```
Tideline puts what is playing in Spotify on your home screen, with the lyrics shown line by line, in time with the song.

WIDGET
- Song title, artist and cover art, with play, pause, next and previous.
- The current lyric line, updating as the song moves.
- Three looks: Card, Art (the cover fills the widget) and Clean (follows light and dark mode). Sizes from 2x2 up to tall layouts.
- A small bubble in the corner switches lyrics on or off without opening the app.
- Tap the widget to open Spotify.

LYRICS SCREEN
- Full-screen synced lyrics that follow the song. Tap a line to jump to it, drag the bar to seek.

FLOATING LYRICS (OPTIONAL)
- One lyric line that floats over other apps while a song plays, so you can keep reading along while you use something else. Drag it anywhere, tap the cross to close it. Off until you switch it on, and it needs Android's "Display over other apps" permission.

ANY PLAYER (OPTIONAL)
- Tideline follows Spotify by default. Turn on Any player to follow other apps that show media controls too.

PRIVACY, IN PLAIN WORDS
- No account, no ads, no analytics.
- To see what is playing, Tideline needs notification access. It uses it only to read the media session of your player (title, artist, album, length and position) and to send play, pause and skip. It does not read your other notifications.
- To find lyrics, the title, artist, album and length of the song are sent to LRCLIB (lrclib.net), a free public lyrics service. Turn off Show lyrics and nothing is sent to LRCLIB.
- If your player gives a web address for the cover instead of the picture, Tideline downloads the picture from that address. It makes no other network requests.
- Everything Tideline stores stays on your phone. Clear the app's data or uninstall to remove it.

GOOD TO KNOW
- You need the Spotify app, Android 8 or later, and to allow notification access once. Tideline explains each permission before Android's settings page opens, and works with whatever you allow.
- Lyrics come from LRCLIB. Not every song has synced lyrics; Tideline then shows the cover instead.
- Some phones stop background apps. If the widget freezes, set Tideline's battery to Unrestricted.

Tideline is an independent project and is not affiliated with or endorsed by Spotify. Spotify is a trademark of Spotify AB.
```

About 2,200 characters. Before publishing, `[owner to confirm]` each claim against the build you ship (the lyrics-screen and widget details come from `android/README.md`).

## Content rating (IARC questionnaire) and audience

Proposed answers, from what the app itself does. `[owner to confirm]` each one in the live questionnaire.

| Question | Proposed answer | Reason |
|---|---|---|
| Category | Utility or Other, or Music and Audio if offered `[owner to confirm]` | A widget and lyrics viewer |
| Violence, blood, fear | No | None in the app |
| Sexual content or nudity | No (the app itself) | See the lyrics note below |
| Profanity or crude humour | `[owner to confirm]`, suggest Yes | Lyrics come unfiltered from LRCLIB and may contain explicit words |
| Drugs, alcohol, tobacco | `[owner to confirm]`, suggest Yes (references only) | Same reason |
| Gambling | No | None |
| User-generated content or user interaction | `[owner to confirm]` | Users cannot post anything in Tideline. The lyrics database is contributed to by the public, which Tideline only reads |
| Shares the user's location | No | No location access |
| Allows purchases | No | None |
| Unrestricted internet access | No | It calls LRCLIB and one image address, not a browser |
| Target audience | 13 and over, or 18 and over `[owner to confirm]` | Not aimed at children, because of the lyrics |

The lyrics are third-party text. If the rating should reflect the strictest likely lyric, answer the language and substance questions as "mild references".

## Graphics

| Asset | Play requirement (check live) | What exists today |
|---|---|---|
| App icon | 512 x 512 px, 32-bit PNG, up to 1 MB | **Missing as a file.** The launcher icon is an adaptive vector (white music note on indigo `#2B1F63`, `res/drawable/ic_launcher_foreground.xml`). Export a 512 px PNG of the full icon. It uses no Spotify mark or colour. |
| Feature graphic | 1024 x 500 px, JPEG or 24-bit PNG, no alpha | **Missing.** |
| Phone screenshots | 2 to 8, PNG or JPEG, each side 320 to 3840 px, long side at most twice the short side. Larger is better (1080 x 1920 or more) | **Not ready.** `docs/android-lyrics.png` is 252 x 560 (too narrow for the 320 minimum) and `docs/android-style-*.png` are 491 x 520: they are README previews. Take real screenshots on a phone or emulator. |
| 7-inch and 10-inch tablet screenshots | Optional unless the listing should rank for tablets | None `[owner to confirm]` |
| Promo video | Optional | None |

Suggested phone screenshots: the widget on a home screen (Card, Art, Clean), the lyrics screen, the home screen with the setup card, and the floating lyric line over another app. In every image: no Spotify logo, no green circle with arcs, and no screenshot of Spotify's own screens. Cover art in a screenshot should be an image you have the right to show (the debug fake player draws its own: `app/src/debug/.../FakePlayerActivity.kt`).

## Trademark checks done in the code

- No Spotify logo or lookalike in the app: the launcher icon is a note on indigo and the header glyph is four vertical bars.
- The one use of Spotify's brand green (a dot on the lyrics screen and an unused colour constant) was removed.
- "Spotify" appears in the app only as a plain mention: "Open Spotify", "Start a song in Spotify", "Any player ... Spotify only", the widget description "Works with Spotify", the permission disclosure "Only Spotify is followed unless you turn on Any player" and the About group notice "not affiliated with or endorsed by Spotify".
- The app posts no notifications, so there is no notification text to review.
- The app name is a working title `[owner to decide]`. Do not add "Spotify" to it.
