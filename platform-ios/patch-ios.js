const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');

const infoPlistPath = path.join(__dirname, '..', 'ios', 'App', 'App', 'Info.plist');
const appDelegatePath = path.join(__dirname, '..', 'ios', 'App', 'App', 'AppDelegate.swift');

console.log('Starting iOS App Policies, Info.plist, and Audio Session patching...');

// 1. Patch Info.plist
if (fs.existsSync(infoPlistPath)) {
    const plutilCmds = [
        // 1. Arabic App Display Name
        'plutil -replace CFBundleDisplayName -string "منصة الجنيدي" ios/App/App/Info.plist || plutil -insert CFBundleDisplayName -string "منصة الجنيدي" ios/App/App/Info.plist',
        'plutil -replace CFBundleName -string "منصة الجنيدي" ios/App/App/Info.plist || plutil -insert CFBundleName -string "منصة الجنيدي" ios/App/App/Info.plist',
        
        // 2. Apple App Store Export Compliance (Exempt from Encryption review)
        'plutil -replace ITSAppUsesNonExemptEncryption -bool NO ios/App/App/Info.plist || plutil -insert ITSAppUsesNonExemptEncryption -bool NO ios/App/App/Info.plist',
        
        // 3. Hardware & Media Permissions with clear user-facing Arabic explanations
        'plutil -replace NSCameraUsageDescription -string "نحتاج صلاحية الكاميرا للمشاركة في البث المباشر والحصص التفاعلية" ios/App/App/Info.plist || plutil -insert NSCameraUsageDescription -string "نحتاج صلاحية الكاميرا للمشاركة في البث المباشر والحصص التفاعلية" ios/App/App/Info.plist',
        'plutil -replace NSMicrophoneUsageDescription -string "نحتاج صلاحية المايكروفون للتحدث والمشاركة الصوتية في الحصة المباشرة" ios/App/App/Info.plist || plutil -insert NSMicrophoneUsageDescription -string "نحتاج صلاحية المايكروفون للتحدث والمشاركة الصوتية في الحصة المباشرة" ios/App/App/Info.plist',
        'plutil -replace NSPhotoLibraryUsageDescription -string "نحتاج صلاحية المعرض لرفع الواجبات والملفات والصور" ios/App/App/Info.plist || plutil -insert NSPhotoLibraryUsageDescription -string "نحتاج صلاحية المعرض لرفع الواجبات والملفات والصور" ios/App/App/Info.plist',
        'plutil -replace NSPhotoLibraryAddUsageDescription -string "نحتاج الصلاحية لحفظ الشهادات والصور وملفات الحصة في جهازك" ios/App/App/Info.plist || plutil -insert NSPhotoLibraryAddUsageDescription -string "نحتاج الصلاحية لحفظ الشهادات والصور وملفات الحصة في جهازك" ios/App/App/Info.plist',
        'plutil -replace NSBluetoothAlwaysUsageDescription -string "نحتاج إذن البلوتوث للتوصيل التلقائي مع سماعات الرأس والمايك اللاسلكي" ios/App/App/Info.plist || plutil -insert NSBluetoothAlwaysUsageDescription -string "نحتاج إذن البلوتوث للتوصيل التلقائي مع سماعات الرأس والمايك اللاسلكي" ios/App/App/Info.plist',
        'plutil -replace NSBluetoothPeripheralUsageDescription -string "نحتاج إذن البلوتوث لتوصيل سماعة الرأس أثناء الحصة" ios/App/App/Info.plist || plutil -insert NSBluetoothPeripheralUsageDescription -string "نحتاج إذن البلوتوث لتوصيل سماعة الرأس أثناء الحصة" ios/App/App/Info.plist',
        
        // 4. Background Audio Playback (Lectures & Live Audio Stream)
        'plutil -replace UIBackgroundModes -xml "<array><string>audio</string></array>" ios/App/App/Info.plist || plutil -insert UIBackgroundModes -xml "<array><string>audio</string></array>" ios/App/App/Info.plist',
        
        // 5. Network Security for Live Streaming and Platform API
        'plutil -replace NSAppTransportSecurity -xml "<dict><key>NSAllowsArbitraryLoads</key><true/></dict>" ios/App/App/Info.plist || plutil -insert NSAppTransportSecurity -xml "<dict><key>NSAllowsArbitraryLoads</key><true/></dict>" ios/App/App/Info.plist',
        
        // 6. View Controller Based Status Bar
        'plutil -replace UIViewControllerBasedStatusBarAppearance -bool YES ios/App/App/Info.plist || plutil -insert UIViewControllerBasedStatusBarAppearance -bool YES ios/App/App/Info.plist',
        
        // 7. Custom URL Scheme for Cross-Platform Deep Linking (elgonady://)
        'plutil -replace CFBundleURLTypes -xml "<array><dict><key>CFBundleURLName</key><string>com.elgonady.platform</string><key>CFBundleURLSchemes</key><array><string>elgonady</string></array></dict></array>" ios/App/App/Info.plist || plutil -insert CFBundleURLTypes -xml "<array><dict><key>CFBundleURLName</key><string>com.elgonady.platform</string><key>CFBundleURLSchemes</key><array><string>elgonady</string></array></dict></array>" ios/App/App/Info.plist',

        // 8. Incremental Versioning (v1.2.0)
        'plutil -replace CFBundleShortVersionString -string "1.2.0" ios/App/App/Info.plist || plutil -insert CFBundleShortVersionString -string "1.2.0" ios/App/App/Info.plist',
        'plutil -replace CFBundleVersion -string "13" ios/App/App/Info.plist || plutil -insert CFBundleVersion -string "13" ios/App/App/Info.plist',

        // 9. Apple Package Visibility Queries (WhatsApp & Web links)
        'plutil -replace LSApplicationQueriesSchemes -xml "<array><string>whatsapp</string><string>https</string><string>http</string><string>elgonady</string></array>" ios/App/App/Info.plist || plutil -insert LSApplicationQueriesSchemes -xml "<array><string>whatsapp</string><string>https</string><string>http</string><string>elgonady</string></array>" ios/App/App/Info.plist'
    ];

    for (const cmd of plutilCmds) {
        try {
            execSync(cmd, { stdio: 'inherit' });
        } catch (e) {
            console.warn(`Notice for command [${cmd}]:`, e.message);
        }
    }

    console.log('Successfully patched iOS Info.plist with all required Apple policies and permissions.');
} else {
    console.warn('Info.plist not found at path:', infoPlistPath);
}

// 2. Patch AppDelegate.swift for Full-Duplex Loudspeaker Audio & Bluetooth Routing
if (fs.existsSync(appDelegatePath)) {
    try {
        let appDelegate = fs.readFileSync(appDelegatePath, 'utf8');

        // Ensure AVFoundation is imported
        if (!appDelegate.includes('import AVFoundation')) {
            appDelegate = 'import AVFoundation\n' + appDelegate;
        }

        // Configure audio session to force loud speaker and allow bluetooth
        const audioSetupCode = `
        // ── WebRTC & Live Classroom Loudspeaker & Bluetooth Config ──
        do {
            let audioSession = AVAudioSession.sharedInstance()
            try audioSession.setCategory(.playAndRecord, mode: .videoChat, options: [.defaultToSpeaker, .allowBluetooth, .allowBluetoothA2DP])
            try audioSession.setActive(true, options: .notifyOthersOnDeactivation)
        } catch {
            print("[iOS Audio] Failed to configure audio session: \\(error)")
        }

        NotificationCenter.default.addObserver(forName: AVAudioSession.routeChangeNotification, object: nil, queue: .main) { notification in
            let session = AVAudioSession.sharedInstance()

            let inputsInfo = session.currentRoute.inputs.map { "[\\($0.portType.rawValue): \\($0.portName)]" }.joined(separator: ", ")
            let outputsInfo = session.currentRoute.outputs.map { "[\\($0.portType.rawValue): \\($0.portName)]" }.joined(separator: ", ")

            var reasonStr = "unknown"
            if let reasonValue = notification.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt,
               let reason = AVAudioSession.RouteChangeReason(rawValue: reasonValue) {
                switch reason {
                case .newDeviceAvailable: reasonStr = "newDeviceAvailable"
                case .oldDeviceUnavailable: reasonStr = "oldDeviceUnavailable"
                case .categoryChange: reasonStr = "categoryChange"
                case .override: reasonStr = "override"
                case .wakeFromSleep: reasonStr = "wakeFromSleep"
                case .noSuitableRouteForCategory: reasonStr = "noSuitableRouteForCategory"
                case .routeConfigurationChange: reasonStr = "routeConfigurationChange"
                default: reasonStr = "reason(\\(reasonValue))"
                }
            }

            print("[iOS Audio] RouteChange (\\(reasonStr)) | Inputs: \\(inputsInfo.isEmpty ? "None" : inputsInfo) | Outputs: \\(outputsInfo.isEmpty ? "None" : outputsInfo)")

            // Check if current output is an external peripheral (Bluetooth, Wired, USB, AirPlay)
            let isExternalOutput = session.currentRoute.outputs.contains { output in
                let pt = output.portType
                return pt == .bluetoothHFP ||
                       pt == .bluetoothA2DP ||
                       pt == .bluetoothLE ||
                       pt == .headphones ||
                       pt == .lineOut ||
                       pt == .usbAudio ||
                       pt == .airPlay ||
                       pt == .carAudio ||
                       pt == .hdmi
            }

            // Only force speakerphone if NO external headset/bluetooth/USB are connected!
            // When an external device is connected, clear speaker override (.none) to preserve external routing.
            do {
                if !isExternalOutput {
                    try session.overrideOutputAudioPort(.speaker)
                    print("[iOS Audio] Forced speakerphone (built-in speaker).")
                } else {
                    try session.overrideOutputAudioPort(.none)
                    print("[iOS Audio] External output active; cleared speaker override to preserve accessory route.")
                }
            } catch {
                print("[iOS Audio] Error adjusting overrideOutputAudioPort: \\(error)")
            }
        }
        `;

        if (!appDelegate.includes('WebRTC & Live Classroom Loudspeaker')) {
            if (appDelegate.includes('func application(_ application: UIApplication, didFinishLaunchingWithOptions')) {
                const targetStr = 'func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {';
                appDelegate = appDelegate.replace(targetStr, targetStr + '\n' + audioSetupCode);
                fs.writeFileSync(appDelegatePath, appDelegate, 'utf8');
                console.log('Successfully patched AppDelegate.swift with full-duplex loudspeaker audio session.');
            }
        }
    } catch (err) {
        console.warn('Could not patch AppDelegate.swift:', err.message);
    }
} else {
    console.log('AppDelegate.swift not found yet (will be patched after cap sync in workflow).');
}
