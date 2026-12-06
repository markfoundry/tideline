# Releasing

A release is a git tag. Pushing it builds the Mac app and the Android app on GitHub Actions and publishes them on the [Releases page](https://github.com/markfoundry/tideline/releases).

## Cut a release

Bump nothing by hand: the version comes from the tag.

```sh
git switch main && git pull
git tag v0.2.0
git push markfoundry v0.2.0
```

Watch the **Release** workflow in the Actions tab. When it is green, the release is on the Releases page with the notes generated from the merged pull requests and these files:

- `Tideline-macOS-0.2.0.zip`
- `TidelineAndroid-0.3.0.apk` (up to v0.2.0 it was `Tideline-0.2.0.apk`; see "The APK name" below)
- `SHA256SUMS.txt`

A tag with a hyphen (`v0.2.0-rc1`) is published as a **prerelease**. The apps' update check ignores prereleases.

The apps find their updates by the file names above and by `releases/latest`, so do not rename the files.

### The APK name

Up to v0.2.0 the Android app id was `com.priyanshu.tideline` and the APK was published as `Tideline-<version>.apk`. The app id is now `com.markfoundry.tideline`, which Android treats as a different app. The v0.2.0 updater offers any asset whose name starts with `Tideline-` and ends with `.apk`, so under the old name it would have downloaded the new APK and installed a second Tideline beside itself (two icons, two notification listeners, two widgets), and offered it again on every launch.

So the APK is now published as `TidelineAndroid-<version>.apk`. The old updater does not match that name, and the new updater matches only that name (`ReleaseInfo.isUpdateApk`, with tests for both).

What this means, plainly: **installs with the old app id stay on 0.2.0 for good.** Their update check finds no APK and says they are up to date. Nothing tells them to move. Whoever has the old app uninstalls it by hand and installs the new one (there is no account: only widget placement and settings start fresh). Say so in the notes of the first release with the new id.

Do not rename the APK back, and do not add any other asset that starts with `Tideline-` and ends with `.apk`.

The site's download button (`site/app.js`) accepts both names, `TidelineAndroid-*.apk` and the older `Tideline-*.apk`, so it finds the Android download of an old and a new release alike.

## Version numbers

| From the tag `v1.2.3` | macOS | Android |
|---|---|---|
| Shown version | `MARKETING_VERSION` = `1.2.3` | `versionName` = `1.2.3` |
| Build number | `CURRENT_PROJECT_VERSION` = `10203` | `versionCode` = `10203` |

The build number is `major * 10000 + minor * 100 + patch`, so it only goes up when the version does. That is why minor and patch must stay below 100 (`scripts/release-version.sh` rejects anything else, and `v0.0.0`). A prerelease has the build number of its final version. Without a tag (a local build) the app is `0.1.0`, build `1`, the values in `project.yml` and `android/app/build.gradle.kts`.

## What the workflow does

`.github/workflows/release.yml`, on a tag `v*.*.*`:

1. **version**: turns the tag into version, build number and prerelease flag, and stops on a bad tag.
2. **macos** (`macos-26`, Xcode 26.5): runs `swift test`, builds Release ad-hoc signed like `scripts/install.sh`, checks the bundle (widget extension present, ad-hoc signature, version in both Info.plists), and packs it with `ditto -c -k --keepParent`. A plain `zip` would damage the bundle.
3. **android** (`ubuntu-24.04`, JDK 17): decodes the release keystore from the secrets into the runner's temp folder, runs the unit tests and `assembleDirectRelease` with the version, deletes the keystore, then checks the APK (version, signed, not with the debug key).
4. **publish**: writes `SHA256SUMS.txt`, creates the release as a draft with the three files, then publishes it, so nobody sees a release without its files. Only this job can write to the repository.

If a release fails halfway, delete the draft or release (`gh release delete vX.Y.Z --repo markfoundry/tideline`) and run the failed workflow again from the Actions tab. If a published release is bad, delete it and its tag and cut a new version. Do not reuse a version number.

## Dry run

Actions tab, **Release**, **Run workflow**, pick a version (the default is `0.2.3-dryrun`). It builds both apps exactly like a release and keeps them as workflow artifacts for 14 days (`macos` and `android` on the run page). It never creates a release or a tag. Running from a tag in the branch picker still does not publish: only a pushed tag does.

To check the artifacts, unzip them in a fresh folder and look, without running anything:

```sh
codesign -dv Tideline.app                              # Signature=adhoc
plutil -extract CFBundleShortVersionString raw Tideline.app/Contents/Info.plist
ls Tideline.app/Contents/PlugIns                       # TidelineWidget.appex
apksigner verify --print-certs TidelineAndroid-0.2.3-dryrun.apk   # the release key, not "Android Debug"
aapt2 dump badging TidelineAndroid-0.2.3-dryrun.apk | head -1      # versionCode and versionName
```

## The Android release key

This is the key for the GitHub APK (the `direct` flavour). The Google Play build (`play` flavour) has its own upload key and steps: see [`docs/play/RELEASING.md`](play/RELEASING.md). The Android application id is `com.markfoundry.tideline` in both.

Android updates an installed app only when the new APK is signed with the same key. **If the key is lost, nobody can update in place any more**: everyone must uninstall Tideline and install it fresh.

- The key and its passwords are in a folder outside any repository on the maintainer's Mac, with a `README.txt` that says the same. Keep a second, private copy (a password manager attachment or an encrypted drive). Never commit it. `*.jks`, `*.keystore`, `*.p12` and `*.env` are git-ignored.
- GitHub Actions gets it from four repository secrets: `ANDROID_KEYSTORE_BASE64` (the `.jks`, base64 on one line), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`tideline`) and `ANDROID_KEY_PASSWORD`. The keystore is PKCS12, which has one password, so the two password secrets are the same value. Set or replace a secret from the folder:

  ```sh
  base64 < tideline-release.jks | tr -d '\n' | gh secret set ANDROID_KEYSTORE_BASE64 --repo markfoundry/tideline
  ```
  (A password is set the same way, piped from the file into `gh secret set`, so it never appears on a command line.)
- To rotate the key, create a new keystore with `keytool -genkeypair -keystore new.jks -alias tideline -keyalg RSA -keysize 4096 -validity 10000`, then replace the four secrets. Phones with the old key must uninstall once. Android 9 and later can follow a key rotation made with `apksigner rotate`, but Android 8 (the minimum here) cannot.
- Print the fingerprint of the key in use with `keytool -list -v -keystore tideline-release.jks`, and compare it with `apksigner verify --print-certs` on a downloaded APK.

To build a release-signed APK on your own machine, set these before `./gradlew assembleDirectRelease` (and add `-PrequireReleaseSigning` to make a missing value an error instead of falling back to the debug key):

```sh
export TIDELINE_KEYSTORE_FILE=/path/to/tideline-release.jks
export TIDELINE_KEYSTORE_PASSWORD=...
export TIDELINE_KEY_ALIAS=tideline
export TIDELINE_KEY_PASSWORD=...
```

These four names are the direct build's only. The play build reads its upload key from `TIDELINE_PLAY_...` names and never from these, so exporting the GitHub key cannot sign a Play bundle by accident (and `android/keystore.properties` with only the upload key cannot sign the GitHub APK). The build prints which key and alias signed each release output.

An older `keystore.properties` that holds the Play upload key under these plain names has to be changed: rename its four entries to the `TIDELINE_PLAY_` names. See docs/play/RELEASING.md.

## The Mac build

It is ad-hoc signed, with no Apple account, exactly like `scripts/install.sh`. People who download it have to get past Gatekeeper once (see the README), and macOS may ask again for the Spotify Automation permission after an update, because that grant is tied to the signature. Signing and notarizing with a Developer ID would fix both, and would only need new secrets and a different `CODE_SIGN_IDENTITY` in the workflow.
