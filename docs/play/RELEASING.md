# Releasing Tideline for Android on Google Play

Tideline for Android ships two ways from one codebase. They share the application id `com.markfoundry.tideline`.

| | `direct` flavour | `play` flavour |
|---|---|---|
| Distributed through | GitHub Releases, sideloading | Google Play |
| In-app updater | Yes (checks GitHub, downloads, hands the APK to Android's installer) | **No code for it at all** |
| `REQUEST_INSTALL_PACKAGES` | Yes | No (and `tools:node="remove"` keeps it out) |
| Home screen last group | Updates | About (version, privacy policy, not-affiliated notice) |
| Built by | `.github/workflows/release.yml` on a `vX.Y.Z` tag | You, by hand, with the commands below |
| Gradle task | `assembleDirectRelease` | `bundlePlayRelease` (the upload file is an `.aab`) |
| Output | `android/app/build/outputs/apk/direct/release/app-direct-release.apk`, published as `TidelineAndroid-<version>.apk` | `android/app/build/outputs/bundle/playRelease/app-play-release.aab` |

Run Gradle from `android/` with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` and `ANDROID_HOME="$HOME/Library/Android/sdk"`.

## The GitHub (direct) release is unchanged

A tag `vX.Y.Z` still builds the Mac app and the direct APK, signs it with the GitHub release key from the repository secrets and publishes `TidelineAndroid-X.Y.Z.apk`, `Tideline-macOS-X.Y.Z.zip` and `SHA256SUMS.txt`. The Gradle task name and the path the workflow copies from changed (`assembleDirectRelease`, `apk/direct/release/app-direct-release.apk`), and so did the published APK name (it was `Tideline-X.Y.Z.apk`): the old app id's updater must not find the new APK. See `docs/RELEASING.md`, "The APK name".

## One-time setup

### 1. The upload key

Google Play signs what users download with an **app signing key** it holds. You sign each upload with a separate **upload key**. Create the upload key once, outside any repository:

```sh
keytool -genkeypair -v -keystore tideline-upload.jks -storetype PKCS12 \
  -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

`keytool` asks for the password and the name fields. Choose a long password, keep it in a password manager, and make a **second copy** of the `.jks` file (encrypted drive or password manager attachment). Never put either in git: `*.jks`, `*.keystore` and `keystore.properties` are git-ignored.

Print its fingerprint and write it next to the backup, so you can recognise it later:

```sh
keytool -list -v -keystore tideline-upload.jks | grep SHA256
```

Then tell Gradle about it, under the play build's own four names: `TIDELINE_PLAY_KEYSTORE_FILE`, `TIDELINE_PLAY_KEYSTORE_PASSWORD`, `TIDELINE_PLAY_KEY_ALIAS` and `TIDELINE_PLAY_KEY_PASSWORD`. Put them in `android/keystore.properties` (git-ignored; start from `android/keystore.properties.example`) or export them. A `-P` Gradle property of the same name wins over the environment, which wins over the file. A relative keystore path is relative to `android/`.

The GitHub (direct) build reads a different set of names (`TIDELINE_KEYSTORE_FILE` and so on, without `PLAY_`), so the two keys cannot be mixed up: with only the GitHub key set, the play bundle is **not** signed with it (it falls back to the debug key and warns, or fails with `-PrequireReleaseSigning`), and the other way round. Every release build prints one line saying which key and alias signed it, for example `Signing: bundlePlayRelease with the Google Play upload key (alias 'upload', ...)`. Read that line before you upload.

**If you set up signing before the play build had its own names:** a `keystore.properties` (or shell environment) that holds the Play upload key under the plain `TIDELINE_` names now signs the GitHub build with it and leaves the play build with the debug key. Rename those four entries to their `TIDELINE_PLAY_` names (`TIDELINE_KEYSTORE_FILE` becomes `TIDELINE_PLAY_KEYSTORE_FILE`, and the same for the other three), and keep the plain names for the GitHub release key only. `-PrequireReleaseSigning` fails the build when the key for the flavour being built is missing.

A release build without a key still succeeds, signed with the debug key, and prints a loud `WARNING ... signed with the DEBUG key` banner. Google Play rejects such a file. Add `-PrequireReleaseSigning` to make a missing key an error.

### 2. Play App Signing: an owner decision

When you create the first release, Play Console asks how to handle the app signing key. **This decides whether a phone can move between the GitHub build and the Play build without reinstalling**, because both use the same application id:

- **Let Google generate the app signing key (Play's default).** The Play build is signed with a key only Google holds. It differs from the GitHub release key, so a phone with one build installed must uninstall it before installing the other (Android refuses an update with a different signature). Your GitHub release key stays private to you.
- **Upload the existing GitHub release key as the app signing key** (Play Console offers to import a key from a Java keystore). Then Play builds and the GitHub APK carry the same signature, and a phone can update from one to the other in place. The cost: the GitHub release key is now also held by Google.

`[owner to decide]`. Either way the upload key from step 1 is separate and can be reset through Play Console if it is lost. Read Play Console's own help for the exact current steps before choosing: the app signing choice is hard to change later.

### 3. The app id changed

The application id used to be `com.priyanshu.tideline` and is now `com.markfoundry.tideline` in both flavours. Android treats them as two different apps. A phone with the old one installed gets **no in-place update**. The old app's updater (v0.2.0) would have installed the new app beside it, giving two Tidelines, two notification listeners and two widgets, so the new APK is published under a name that updater does not match (`TidelineAndroid-<version>.apk`; see `docs/RELEASING.md`, "The APK name"). Old installs therefore stay on 0.2.0 and are told nothing. Whoever has the old one must uninstall it by hand once (there is no account: they lose only widget placement and settings). Put a line like this in the first GitHub release notes:

> Tideline's Android app id changed (`com.priyanshu.tideline` is now `com.markfoundry.tideline`). This release installs as a new app. Uninstall the old Tideline once, then install this one; your widget placement and settings start fresh.

## Each Play release

1. Pick the version. The version and build number come from one place, the tag scheme in `scripts/release-version.sh`:

   ```sh
   scripts/release-version.sh v1.0.0      # prints version=1.0.0 and build=10000
   ```

   Play requires every upload to have a **higher `versionCode`** than any it has seen, including uploads you later drop. The build number is `major*10000 + minor*100 + patch`, so a re-upload of the same version needs a new patch number.

2. Build the bundle (the version values are the ones printed above):

   ```sh
   cd android
   ./gradlew --console=plain testPlayDebugUnitTest testDirectDebugUnitTest bundlePlayRelease \
     -PrequireReleaseSigning -PversionName=1.0.0 -PversionCode=10000
   ```

3. Check what you are about to upload:

   ```sh
   AAB=app/build/outputs/bundle/playRelease/app-play-release.aab
   ls -l "$AAB"
   keytool -printcert -jarfile "$AAB" | grep SHA256        # must be the upload key's fingerprint
   ./gradlew assemblePlayRelease -PrequireReleaseSigning -PversionName=1.0.0 -PversionCode=10000
   APK=app/build/outputs/apk/play/release/app-play-release.apk
   ~/Library/Android/sdk/build-tools/36.0.0/aapt2 dump badging "$APK" | head -1     # package name and version
   ~/Library/Android/sdk/build-tools/36.0.0/aapt2 dump permissions "$APK"
   ```

   The permission list must contain `INTERNET` and `SYSTEM_ALERT_WINDOW`, the four WorkManager ones (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`) and the `...DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` entries, and must **not** contain `REQUEST_INSTALL_PACKAGES`. Check that no updater code is in the play build (every count must be 0):

   ```sh
   for s in 'Lcom/priyanshu/tideline/update/' 'vnd.android.package-archive' 'releases/latest' 'MANAGE_UNKNOWN_APP_SOURCES' 'canRequestPackageInstalls'; do
     printf '%s ' "$s"; unzip -p "$APK" 'classes*.dex' | grep -a -c "$s"
   done
   ```

   (`androidx.core.content.FileProvider` still appears: it is library code, and the play manifest declares no provider.)

   CI runs the same proof on every push (`scripts/check-flavours.sh`: the play APK has no `REQUEST_INSTALL_PACKAGES` and no updater classes, the direct APK has both), and the release workflow refuses to publish an APK that is not the direct build.

4. In Play Console, create a release on the **Internal testing** track and upload the `.aab`. Add yourself and a few people as testers, install from the opt-in link on a real phone and run the checks in `CHECKLIST.md` under "Test on a phone".

5. Move to **Closed testing**. **Verify the current closed-testing rule in Play Console**: for some new developer accounts Google requires a minimum number of testers opted in for a minimum number of days before production access is granted, and the numbers have changed before. Do not rely on this file for them.

6. Apply for **Production** when Play Console allows it, start with a staged rollout, and watch the pre-launch report and Android vitals.

7. Keep the `.aab` you uploaded (or at least the version and build number and the commit) so a release can be reproduced.

## Things that bite

- **Do not publish the debug-signed file.** The warning banner is the signal.
- **The GitHub workflow does not build the Play bundle.** A tag does not release to Play.
- **Switching channels.** Without the "same key" choice above, a phone with the sideloaded build must uninstall it before installing from Play.
- **New dependency, permission or network call?** Update `docs/play/data-safety.md`, `permissions-declarations.md` and the privacy policy in the same change. Play compares the form with the app.
- **The in-app disclosure** (`ui/Disclosure.kt`) and its copy in `permissions-declarations.md` must say the same.
- **targetSdk.** It is 36. Play raises the minimum every year: check the current requirement before each release.
