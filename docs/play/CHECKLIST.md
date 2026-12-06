# Play Console checklist

Tick each box when it is done in Play Console. Section names and their order change, so `[owner to confirm]` against the live Console. Nothing here has been done yet. Draft texts: `privacy-policy.md`, `data-safety.md`, `permissions-declarations.md`, `store-listing.md`. Release steps: `RELEASING.md`.

## Before touching Play Console

- [ ] Decide the app name (30 characters max, no "Spotify" in it) and whether the macOS and Android names should match. `app_name` in `android/app/src/main/res/values/strings.xml` is still `Tideline`.
- [ ] Decide the Play App Signing option (Play-generated key or import the GitHub release key). See `RELEASING.md` step 2.
- [ ] Create the upload key, back it up twice, record its fingerprint (`RELEASING.md` step 1).
- [ ] Fill in the contact email everywhere `[contact email]` appears in `docs/play/`.
- [ ] Publish the privacy policy at https://markfoundry.github.io/tideline/privacy/ (a public page, not a PDF). That is the address `privacy_policy_url` in `android/app/src/play/res/values/play_strings.xml` already points at, and the one to enter in Play Console. The page must be live, with the `[owner to confirm]` items of `docs/play/privacy-policy.md` filled in, before the upload.
- [ ] Fill every other `[owner to confirm]` in `docs/play/`.
- [ ] Export the 512 x 512 icon, make the 1024 x 500 feature graphic, take phone screenshots (`store-listing.md`).
- [ ] Decide the notice for people on the old app id (`RELEASING.md` step 3) and put it in the next GitHub release notes.

## Developer account

- [ ] Developer account created, identity and contact details verified, payments profile set up
- [ ] Developer name decided (shown on the listing) and public contact details chosen

## Create the app

- [ ] App name, default language, **App** (not game), **Free**
- [ ] Developer Program Policies and export-law declarations accepted

## Set up your app (dashboard tasks)

- [ ] Privacy policy address entered
- [ ] **App access**: paste the instructions from `permissions-declarations.md` section 6 (the reviewer needs Spotify and notification access)
- [ ] **Ads**: contains no ads
- [ ] **Content rating** questionnaire (`store-listing.md`)
- [ ] **Target audience and content** (not aimed at children)
- [ ] **Data safety** form (`data-safety.md`)
- [ ] **Advertising ID**: the app does not use it
- [ ] Sensitive permission declarations that Console asks for: notification listener access and display over other apps (`permissions-declarations.md`)
- [ ] Foreground service declaration, only if Console asks (`permissions-declarations.md` section 5)
- [ ] Government apps, financial features, health apps, news app: all "no" or "not applicable", if asked
- [ ] Any other task the dashboard lists that is not named here

## Store presence

- [ ] **Main store listing**: name, short description, full description (`store-listing.md`)
- [ ] App icon 512 x 512, feature graphic 1024 x 500, phone screenshots (2 to 8)
- [ ] Tablet screenshots, if tablets should be listed
- [ ] Category, tags, contact details, website
- [ ] Store settings and **pricing and distribution** (free, countries)

## Release

- [ ] App signing set up on the first upload
- [ ] `bundlePlayRelease` built with the upload key and checked (`RELEASING.md` each Play release, step 3)
- [ ] **Internal testing** release, testers added, installed from the opt-in link
- [ ] **Closed testing** (verify the current rule for tester numbers and days in Console)
- [ ] Pre-launch report read and the problems it shows fixed or understood
- [ ] **Production** release with release notes, staged rollout
- [ ] After release: watch Android vitals and reviews

## Test on a phone (nothing below was tested on a device while writing the code)

- [ ] Fresh install of the play build from the internal track. Home screen shows Setup, the About group at the bottom and **no** update banner, Updates group or "check for updates" text anywhere
- [ ] Tap **Allow** in the setup card: the notification access disclosure appears; **Not now** does nothing; **Continue** opens Android's page; switch Tideline on; come back and the card is done
- [ ] Play a Spotify song: title, cover and lyrics appear in the app and the widget. Notification listener is bound: `adb shell dumpsys notification | grep -i tideline` or just the song showing up
- [ ] Switch **Show over other apps** on: the overlay disclosure appears; **Not now** leaves the switch off; **Continue** opens the permission page; allow it; return, the switch is on and the floating line shows while a song with synced lyrics plays
- [ ] Rotate the phone while a disclosure is open: it stays
- [ ] Switch notification access off in Android settings: the widget goes back to "Nothing playing" and the app does not crash
- [ ] Deny the overlay permission: the app works as before
- [ ] **Show lyrics** off: no network request to `lrclib.net` (check with a proxy or `adb shell dumpsys netstats` if you want proof)
- [ ] Widget placement and tap-to-open Spotify still work with the new application id
- [ ] The direct APK still installs, shows the Updates group and the update banner path, and its notification listener component is `com.markfoundry.tideline/com.priyanshu.tideline.media.NowPlayingListener`
- [ ] Privacy policy row in About opens the policy
