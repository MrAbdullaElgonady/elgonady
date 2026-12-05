# نور الجنيدي على الآيفون

Capacitor wrapper around the same web build that is published at nur-elgonady.pages.dev. The UI, data and fonts are identical; `www/ios.js` adds one panel ("الأذان على الآيفون") that schedules local notifications for the five prayers with a 30 second adhan sound, seven days ahead, refreshed every time the app opens.

## Build
The IPA is built on GitHub Actions (macOS runner), see `.github/workflows/ios.yml`:

```
npm install
test -d ios/App || npx cap add ios
npx cap sync ios
cd ios/App && xcodebuild -workspace App.xcworkspace -scheme App -configuration Release -sdk iphoneos CODE_SIGNING_ALLOWED=NO
```

The workflow copies `resources/adhan-notify.wav` into the built app bundle (iOS looks up notification sounds there), packages `Payload/App.app` into `Nur-Elgonady-unsigned.ipa`, and attaches it to a release tagged `ios-v<version>.<run>`.

## Limits that are iOS, not ours
- An unsigned IPA does not install on a normal iPhone. It must be re-signed with the user's Apple ID (AltStore / Sideloadly): a free Apple ID gives 7 days per signing and 3 apps at a time; a paid developer account gives a year.
- No lock-screen wallpaper and no unlock sound: iOS does not let any app change the wallpaper or detect the unlock.
- Notification sounds are capped at 30 seconds, so the adhan is a 29 second clip, not the full call.
- No start-with-the-system concept; the app has to be opened again after each re-sign.
