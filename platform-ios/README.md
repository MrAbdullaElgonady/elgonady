# Platform iPhone app source (com.elgonady.platform)

The iOS app is a Capacitor shell that loads the live platform at https://elgonady.com.

## There is no checked-in Xcode project

`ios/` is generated during the build:

1. `npx cap add ios` creates the project from `capacitor.config.json`.
2. `patch-ios.js` rewrites `Info.plist`: display name, camera and microphone usage descriptions, URL schemes, status bar behaviour, `CFBundleShortVersionString` (1.2.0) and `CFBundleVersion` (13).
3. `xcodebuild ... CODE_SIGNING_ALLOWED=NO` builds an **unsigned** archive, packaged as `elgonady-platform.ipa`.

Because the project is regenerated on every build, native changes made only inside a local `ios/` folder are lost. Permission strings, capabilities, background modes and the update check belong in `patch-ios.js` (and in `capacitor.config.json` where plugin config fits).

## Signing

There is no certificate or provisioning profile here, and none should be added. The IPA is unsigned by design; users install it by re-signing on their own device with AltStore or Sideloadly.

## How to send changes back

Edit `patch-ios.js` and/or `capacitor.config.json` here and hand back a diff, or open a PR against this folder. The maintainer applies the same change in the private repo, where the CI builds and publishes the IPA. This public copy is a mirror of the private source; the private repo is authoritative.

## Native behaviour added in `patch-ios.js` (next build)

`patch-ios.js` now appends a Swift layer to `AppDelegate.swift` from
`ElgonadyPlatformNative.swift.txt`. **Both files must be copied together** —
the script stops the build with an error if the `.swift.txt` file is missing,
so a release cannot ship silently without it.

### Notifications
The site calls `new Notification(title, { body, tag })`. A WKWebView has no such
API, so a shim is injected at document start and maps it to
`UNUserNotificationCenter` local notifications. Permission is requested only
when the page asks (the site asks on the user's first tap), never at launch.
`window.IOSNative` also exposes `scheduleReminder(id, title, body, isoDate)`
and `cancelReminder(id)` for real reminders.
No push notifications: those need a paid Apple developer account and APNs.

### Audio route
`window.IOSNative.setAudioRoute('speaker' | 'earpiece' | 'auto' | 'release')`
switches the session between call mode and normal playback, keeps Bluetooth
output when an accessory is connected, and returns to playback when a call ends.

### Update card
The same `platform-version.json` is read once a day; the installed
`CFBundleVersion` is compared with `ios.build`. A newer build shows one
UIAlertController: "فيه نسخة أحدث" with تحديث and لاحقاً. تحديث opens
`https://elgonady.com/apps/platform` in Safari, because iOS apps cannot install
their own update. "لاحقاً" remembers the build.

### Deployment target
`IPHONEOS_DEPLOYMENT_TARGET` is raised to 14.3: `getUserMedia` inside a WKWebView
does not exist on older iOS.

### Not verified
The Swift layer has not been compiled here (no Xcode). It is plain UIKit,
WebKit and UserNotifications code with no third-party dependencies.
