# Platform Android app source (com.elgonady.platform)

The Android app is a Capacitor shell that loads the live platform at https://elgonady.com.

## There is no checked-in Gradle project

`android/` is generated during the build:

1. `npx cap add android` creates the project from `capacitor.config.json`.
2. `patch-android.js` rewrites it: `AndroidManifest.xml` permissions, `MainActivity`, `build.gradle` (versionCode / versionName), release signing config, icons, app name.
3. `./gradlew assembleRelease` builds `elgonady-platform.apk`.

Because the project is regenerated on every build, **native changes made only inside a local `android/` folder are lost**. Runtime permissions, audio routing, notification channels and the update check belong in `patch-android.js` (and in `capacitor.config.json` where the plugin config fits).

## Versioning

`versionCode = 2000 + CI run number`, `versionName = 1.2.<run>`. So versionCode 2114 is run 114, versionName 1.2.114.

## Signing (important)

- The release keystore is **not** in this repository and must never be added to it.
- It lives in the private platform repo at `signing/elgonady-app.keystore`. The passwords are GitHub Actions secrets in that private repo: `KEYSTORE_PASSWORD`, `KEY_ALIAS` (default alias `elgonadykey`), `KEY_PASSWORD`.
- Only a build signed with that same key can update an already-installed copy in place. A build signed with a different key cannot be installed over it: users would have to uninstall first, which wipes the app's local storage (saved session, cached settings).

## How to send changes back

Edit `patch-android.js` and/or `capacitor.config.json` here and hand back a diff, or open a PR against this folder. The maintainer applies the same change in the private repo, where the CI builds, signs and publishes the APK. This public copy is a mirror of the private source; the private repo is authoritative.
