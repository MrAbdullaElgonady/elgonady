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
