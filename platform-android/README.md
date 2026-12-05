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

## Native behaviour added in `patch-android.js` (next build)

Everything below lives in `patch-android.js`, so it survives `npx cap add android`.

### Microphone and camera
`onPermissionRequest` no longer grants blindly. When the page asks for the mic
(`getUserMedia`), the app first asks Android for `RECORD_AUDIO` (and `CAMERA`),
holds the page's request, then grants or denies it based on the user's answer.
The result is also handed back to the page through
`window.__onNativePermissionResult({ "android.permission.RECORD_AUDIO": true })`.
Granting the page without the Android grant is why the mic used to fail silently.

### Notifications
- Three channels are created at every app start, so the app appears in the
  phone's notification settings: `elgonady_reminders` (الحصص والواجبات),
  `elgonady_alerts` (إشعارات المنصة), `elgonady_updates` (quiet, updates only).
- The site uses the browser `Notification` API, which a WebView does not have.
  After the page loads, the app installs a small shim that turns
  `new Notification(title, { body, tag })` into a real system notification.
  It stays silent if `POST_NOTIFICATIONS` was refused.
- The page can also call the `PlatformNative` bridge directly:
  `notify(title, body, tag)`, `notificationPermission()`,
  `requestNotificationPermission()`, `getVersion()`, `getVersionCode()`,
  `checkForUpdate()`.

### Update check (calm, opt-out by silence)
- `https://elgonady.com/downloads/platform-version.json` is read at most once a
  day, 3.5 seconds after start, with a cache-busting query.
- The installed `versionCode` is compared with `android.versionCode`. Only a
  strictly newer number shows the card.
- The card is a single dialog: "فيه نسخة أحدث" with تحديث and لاحقاً. "لاحقاً"
  remembers that version and never shows it again. No card, no error and no
  retry if the file is missing or the phone is offline.
- تحديث downloads the APK with the system downloader and opens the installer.
  On Android 8+ the first tap may open the "install unknown apps" settings once.

### Required companion file
`https://elgonady.com/downloads/platform-version.json` must exist before a
release, otherwise the check simply stays quiet:

```json
{
  "android": { "versionCode": 2115, "versionName": "1.2.115", "url": "https://elgonady.com/downloads/elgonady-platform.apk" },
  "ios":     { "build": 14, "version": "1.2.1", "url": "https://elgonady.com/downloads/elgonady-platform.ipa" }
}
```

### Verified
`node scripts/patch-android.js` followed by `./gradlew assembleRelease` completes
on a fresh `cap add android` project (unsigned, no keystore). Not verified on a
device: the dialogs, the install flow and the audio behaviour.
