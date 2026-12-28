const fs = require('fs');
const path = require('path');

const manifestPath = path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'AndroidManifest.xml');

// 1. Patch AndroidManifest.xml
if (fs.existsSync(manifestPath)) {
    let manifest = fs.readFileSync(manifestPath, 'utf8');

    const permissions = `
    <!-- Video and Audio WebRTC Permissions (Full Duplex Mic + Speaker) -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.CAMERA" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    
    <!-- Audio Bluetooth & Headset Permissions (Full Duplex Wireless Audio) -->
    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />
    
    <!-- Push Notifications (Android 13+) & Haptics -->
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <!-- Self update: the app downloads the newer APK and opens the system installer -->
    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.CHANGE_NETWORK_STATE" />

    <!-- Storage & Media Permissions (All Android versions) -->
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="29" />
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
    <uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />
    <uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />

    <!-- Screen Capture & Foreground Service Permissions (Native Screen Sharing) -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_CAMERA" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />

    <!-- Android 11+ Package Visibility Queries for External Browser and Apps -->
    <queries>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <category android:name="android.intent.category.BROWSABLE" />
            <data android:scheme="https" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <category android:name="android.intent.category.BROWSABLE" />
            <data android:scheme="http" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="whatsapp" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="elgonady" />
        </intent>
    </queries>

    <!-- Optional Hardware Features so app installs on all devices without restrictions -->
    <uses-feature android:name="android.hardware.microphone" android:required="false" />
    <uses-feature android:name="android.hardware.camera" android:required="false" />
    <uses-feature android:name="android.hardware.camera.autofocus" android:required="false" />
    <uses-feature android:name="android.hardware.bluetooth" android:required="false" />
    `;

    // Only inject if not already injected
    if (!manifest.includes('android.permission.MODIFY_AUDIO_SETTINGS')) {
        manifest = manifest.replace('<application', permissions + '\n    <application');
    }

    // Add ScreenCaptureService inside <application>
    const serviceTag = `
        <service
            android:name="com.elgonady.platform.ScreenCaptureService"
            android:foregroundServiceType="mediaProjection"
            android:exported="false" />
    `;
    if (!manifest.includes('com.elgonady.platform.ScreenCaptureService')) {
        manifest = manifest.replace('</application>', serviceTag + '\n    </application>');
    }

    // Enable hardware acceleration for smooth 60fps whiteboard
    if (!manifest.includes('android:hardwareAccelerated')) {
        manifest = manifest.replace('<application', '<application android:hardwareAccelerated="true"');
    }

    // Enable cleartext traffic for local loopback MJPEG screen stream (http://127.0.0.1:49152)
    if (!manifest.includes('android:usesCleartextTraffic')) {
        manifest = manifest.replace('<application', '<application android:usesCleartextTraffic="true"');
    }

    // Enable Picture-in-Picture for seamless background screen sharing and multitasking
    if (!manifest.includes('android:supportsPictureInPicture="true"')) {
        manifest = manifest.replace('<activity', '<activity android:supportsPictureInPicture="true"');
    }

    // Add deep linking scheme (elgonady://) to MainActivity for Google Cross-Platform Auth
    const deepLinkFilter = `
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="elgonady" />
            </intent-filter>
    `;
    if (!manifest.includes('android:scheme="elgonady"')) {
        manifest = manifest.replace('</activity>', deepLinkFilter + '\n        </activity>');
    }

    fs.writeFileSync(manifestPath, manifest);
    console.log('Successfully patched AndroidManifest.xml with required permissions and ScreenCaptureService.');
} else {
    console.warn('AndroidManifest.xml not found yet.');
}

// 2. Create ScreenCaptureService.java
const platformJavaDir = path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'java', 'com', 'elgonady', 'platform');
if (!fs.existsSync(platformJavaDir)) {
    fs.mkdirSync(platformJavaDir, { recursive: true });
}

const screenCaptureServicePath = path.join(platformJavaDir, 'ScreenCaptureService.java');
const screenCaptureServiceSource = `package com.elgonady.platform;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ScreenCaptureService extends Service {
    private static final String TAG = "ScreenCaptureService";
    private static final String CHANNEL_ID = "elgonady_screen_share";
    private static final int NOTIFICATION_ID = 2026;
    public static final int PORT = 49152;

    public static Intent sMediaProjectionData = null;
    public static int sMediaProjectionResultCode = 0;
    public static volatile byte[] sLatestJpeg = null;
    public static volatile int sFrameWidth = 720;
    public static volatile int sFrameHeight = 1280;

    private static volatile boolean sIsStreaming = false;
    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private HandlerThread handlerThread;
    private Handler backgroundHandler;

    private ServerSocket serverSocket;
    private Thread serverThread;
    private final Set<OutputStream> activeClients = Collections.newSetFromMap(new ConcurrentHashMap<OutputStream, Boolean>());
    private volatile byte[] latestJpeg = null;
    private long lastFrameTime = 0;

    public static boolean isStreaming() {
        return sIsStreaming;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        try {
            startForegroundWithNotification();
        } catch (Throwable t) {
            Log.e(TAG, "Failed startForeground in onCreate: " + t.getMessage(), t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopScreenCapture();
            stopSelf();
            return START_NOT_STICKY;
        }

        // MANDATORY ON ANDROID 14+ (API 34+): Foreground service MUST be started before getMediaProjection
        startForegroundWithNotification();

        int resultCode = sMediaProjectionResultCode != 0 ? sMediaProjectionResultCode : (intent != null ? intent.getIntExtra("resultCode", 0) : 0);
        Intent data = sMediaProjectionData != null ? sMediaProjectionData : (intent != null ? (Intent) intent.getParcelableExtra("data") : null);

        // Tokens in Android 14+ are strictly single-use; clear references immediately
        sMediaProjectionData = null;
        sMediaProjectionResultCode = 0;

        if (resultCode != 0 && data != null) {
            try {
                MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
                if (mpm == null) {
                    stopSelf();
                    return START_NOT_STICKY;
                }

                mediaProjection = mpm.getMediaProjection(resultCode, data);
                if (mediaProjection == null) {
                    Log.e(TAG, "mediaProjection is null");
                    stopSelf();
                    return START_NOT_STICKY;
                }

                handlerThread = new HandlerThread("ScreenCaptureThread");
                handlerThread.start();
                backgroundHandler = new Handler(handlerThread.getLooper());

                // MANDATORY FOR ANDROID 14+ (API 34+): Register callback BEFORE createVirtualDisplay
                mediaProjection.registerCallback(new MediaProjection.Callback() {
                    @Override
                    public void onStop() {
                        Log.i(TAG, "MediaProjection stopped by system callback");
                        stopScreenCapture();
                        stopSelf();
                    }

                    // Android 14 Partial Screen Share / Window Resize handling
                    public void onCapturedContentResize(int width, int height) {
                        try {
                            Log.i(TAG, "Captured content resized: " + width + "x" + height);
                            if (virtualDisplay != null && width > 0 && height > 0) {
                                virtualDisplay.resize(width, height, getResources().getDisplayMetrics().densityDpi);
                            }
                        } catch (Throwable ignored) {}
                    }

                    public void onCapturedContentVisibilityChanged(boolean isVisible) {
                        Log.i(TAG, "Captured content visibility changed: " + isVisible);
                    }
                }, backgroundHandler);

                startHttpMjpegServer();
                startVirtualDisplayCapture();
                sIsStreaming = true;
            } catch (Throwable t) {
                Log.e(TAG, "Screen capture service failed to start: " + t.getMessage(), t);
                stopScreenCapture();
                stopSelf();
            }
        } else {
            stopSelf();
        }

        return START_NOT_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "بث ومشاركة الشاشة",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("إشعار مشاركة شاشة الهاتف المباشرة لمنصة الجنيدي");
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundWithNotification() {
        try {
            Intent stopIntent = new Intent(this, ScreenCaptureService.class);
            stopIntent.setAction("STOP");
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, flags);

            Intent openAppIntent = new Intent(this, MainActivity.class);
            PendingIntent openPendingIntent = PendingIntent.getActivity(this, 0, openAppIntent, flags);

            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder = new Notification.Builder(this, CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
            }

            builder.setContentTitle("منصة الجنيدي — جاري بث الشاشة")
                    .setContentText("يتم الآن بث ومشاركة شاشة هاتفك مباشرة للطلاب 🟢")
                    .setSmallIcon(android.R.drawable.ic_menu_camera)
                    .setContentIntent(openPendingIntent)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف البث ✕", stopPendingIntent)
                    .setOngoing(true);

            Notification notification = builder.build();

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Throwable t) {
            Log.e(TAG, "startForegroundWithNotification error: " + t.getMessage(), t);
        }
    }

    private void startVirtualDisplayCapture() {
        if (mediaProjection == null) return;
        try {
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            DisplayMetrics metrics = new DisplayMetrics();
            if (wm != null && wm.getDefaultDisplay() != null) {
                wm.getDefaultDisplay().getRealMetrics(metrics);
            } else {
                metrics.widthPixels = 720;
                metrics.heightPixels = 1280;
                metrics.densityDpi = 320;
            }

            int width = metrics.widthPixels;
            int height = metrics.heightPixels;
            if (width > 720) {
                float ratio = 720.0f / width;
                width = 720;
                height = (int) (height * ratio);
            }
            width = Math.max(320, (width / 2) * 2);
            height = Math.max(320, (height / 2) * 2);
            sFrameWidth = width;
            sFrameHeight = height;
            int dpi = metrics.densityDpi > 0 ? metrics.densityDpi : 320;

            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3);
            final int finalWidth = width;
            final int finalHeight = height;

            imageReader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader reader) {
                    Image image = null;
                    try {
                        image = reader.acquireLatestImage();
                        if (image == null) return;

                        long now = System.currentTimeMillis();
                        if (now - lastFrameTime < 38) {
                            image.close();
                            return;
                        }
                        lastFrameTime = now;

                        int imgWidth = image.getWidth();
                        int imgHeight = image.getHeight();
                        if (imgWidth <= 0 || imgHeight <= 0) return;

                        Image.Plane[] planes = image.getPlanes();
                        if (planes == null || planes.length == 0) return;
                        ByteBuffer buffer = planes[0].getBuffer();
                        int pixelStride = planes[0].getPixelStride();
                        int rowStride = planes[0].getRowStride();
                        int rowPadding = rowStride - pixelStride * imgWidth;

                        int bitmapWidth = imgWidth + (pixelStride > 0 ? Math.max(0, rowPadding / pixelStride) : 0);
                        Bitmap bitmap = Bitmap.createBitmap(bitmapWidth, imgHeight, Bitmap.Config.ARGB_8888);
                        
                        buffer.rewind();
                        int bytesNeeded = bitmap.getByteCount();
                        if (buffer.remaining() >= bytesNeeded) {
                            bitmap.copyPixelsFromBuffer(buffer);
                        } else {
                            ByteBuffer temp = ByteBuffer.allocateDirect(bytesNeeded);
                            temp.put(buffer);
                            temp.rewind();
                            bitmap.copyPixelsFromBuffer(temp);
                        }

                        Bitmap cleanBitmap = bitmap;
                        if (bitmapWidth != imgWidth) {
                            cleanBitmap = Bitmap.createBitmap(bitmap, 0, 0, imgWidth, imgHeight);
                        }

                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        cleanBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
                        byte[] jpeg = baos.toByteArray();

                        latestJpeg = jpeg;
                        sLatestJpeg = jpeg;
                        broadcastFrame(jpeg);

                        if (cleanBitmap != bitmap) {
                            cleanBitmap.recycle();
                        }
                        bitmap.recycle();
                    } catch (Throwable e) {
                        Log.w(TAG, "Frame capture error: " + e.getMessage());
                    } finally {
                        if (image != null) {
                            try { image.close(); } catch (Throwable ignored) {}
                        }
                    }
                }
            }, backgroundHandler);

            try {
                virtualDisplay = mediaProjection.createVirtualDisplay(
                        "ElgonadyScreenShare",
                        width,
                        height,
                        dpi,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        imageReader.getSurface(),
                        null,
                        backgroundHandler
                );
            } catch (Throwable t) {
                Log.e(TAG, "createVirtualDisplay rejected: " + t.getMessage(), t);
                stopScreenCapture();
                stopSelf();
            }
        } catch (Throwable t) {
            Log.e(TAG, "startVirtualDisplayCapture error: " + t.getMessage(), t);
        }
    }

    private void broadcastFrame(byte[] jpegData) {
        if (jpegData == null) return;
        sLatestJpeg = jpegData;
        if (activeClients.isEmpty()) return;

        String header = "--frame\\r\\nContent-Type: image/jpeg\\r\\nContent-Length: " + jpegData.length + "\\r\\n\\r\\n";
        byte[] headerBytes = header.getBytes();
        byte[] footerBytes = "\\r\\n".getBytes();

        for (OutputStream out : activeClients) {
            try {
                out.write(headerBytes);
                out.write(jpegData);
                out.write(footerBytes);
                out.flush();
            } catch (Exception e) {
                activeClients.remove(out);
                try { out.close(); } catch (Exception ignored) {}
            }
        }
    }

    private void startHttpMjpegServer() {
        serverThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = new ServerSocket(PORT, 10, InetAddress.getByName("127.0.0.1"));
                    Log.i(TAG, "MJPEG Server listening on 127.0.0.1:" + PORT);
                    while (!Thread.interrupted() && serverSocket != null && !serverSocket.isClosed()) {
                        final Socket client = serverSocket.accept();
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                handleClient(client);
                            }
                        }).start();
                    }
                } catch (Exception e) {
                    Log.i(TAG, "MJPEG server closed: " + e.getMessage());
                }
            }
        });
        serverThread.start();
    }

    private void handleClient(Socket client) {
        try {
            client.setTcpNoDelay(true);
            BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream()));
            String line = reader.readLine();
            if (line == null) {
                client.close();
                return;
            }

            if (line.startsWith("OPTIONS")) {
                OutputStream os = client.getOutputStream();
                String corsHeaders = "HTTP/1.1 200 OK\\r\\n" +
                        "Access-Control-Allow-Origin: *\\r\\n" +
                        "Access-Control-Allow-Methods: GET, OPTIONS\\r\\n" +
                        "Access-Control-Allow-Headers: *\\r\\n" +
                        "Content-Length: 0\\r\\n" +
                        "Connection: close\\r\\n\\r\\n";
                os.write(corsHeaders.getBytes());
                os.flush();
                client.close();
                return;
            }

            OutputStream os = client.getOutputStream();
            String responseHeaders = "HTTP/1.1 200 OK\\r\\n" +
                    "Content-Type: multipart/x-mixed-replace; boundary=frame\\r\\n" +
                    "Cache-Control: no-cache, no-store, must-revalidate\\r\\n" +
                    "Pragma: no-cache\\r\\n" +
                    "Expires: 0\\r\\n" +
                    "Access-Control-Allow-Origin: *\\r\\n" +
                    "Access-Control-Allow-Methods: GET, OPTIONS\\r\\n" +
                    "Access-Control-Allow-Headers: *\\r\\n" +
                    "Connection: keep-alive\\r\\n\\r\\n";
            os.write(responseHeaders.getBytes());
            os.flush();

            byte[] currentJpeg = latestJpeg != null ? latestJpeg : sLatestJpeg;
            if (currentJpeg != null) {
                String header = "--frame\\r\\nContent-Type: image/jpeg\\r\\nContent-Length: " + currentJpeg.length + "\\r\\n\\r\\n";
                os.write(header.getBytes());
                os.write(currentJpeg);
                os.write("\\r\\n".getBytes());
                os.flush();
            }

            activeClients.add(os);
        } catch (Exception e) {
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    private void stopScreenCapture() {
        sIsStreaming = false;
        sMediaProjectionData = null;
        sMediaProjectionResultCode = 0;
        sLatestJpeg = null;
        latestJpeg = null;
        try {
            if (virtualDisplay != null) {
                virtualDisplay.release();
                virtualDisplay = null;
            }
            if (imageReader != null) {
                imageReader.close();
                imageReader = null;
            }
            if (mediaProjection != null) {
                mediaProjection.stop();
                mediaProjection = null;
            }
            if (handlerThread != null) {
                handlerThread.quitSafely();
                handlerThread = null;
            }
            if (serverSocket != null) {
                serverSocket.close();
                serverSocket = null;
            }
            if (serverThread != null) {
                serverThread.interrupt();
                serverThread = null;
            }
            for (OutputStream out : activeClients) {
                try { out.close(); } catch (Exception ignored) {}
            }
            activeClients.clear();
        } catch (Exception e) {
            Log.w(TAG, "Error stopping screen capture: " + e.getMessage());
        }
    }

    @Override
    public void onDestroy() {
        stopScreenCapture();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
`;
fs.writeFileSync(screenCaptureServicePath, screenCaptureServiceSource, 'utf8');
console.log('Successfully wrote ScreenCaptureService.java.');

// 3. Patch MainActivity.java
const mainActivityPath = path.join(platformJavaDir, 'MainActivity.java');

if (fs.existsSync(mainActivityPath)) {
    let javaContent = fs.readFileSync(mainActivityPath, 'utf8');
    
    const imports = `
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.content.Context;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.webkit.WebView;
import android.webkit.JavascriptInterface;
import android.media.AudioManager;
import android.media.AudioDeviceInfo;
import android.media.AudioDeviceCallback;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.bluetooth.BluetoothHeadset;
import android.webkit.DownloadListener;
import android.content.Intent;
import android.net.Uri;
import android.media.projection.MediaProjectionManager;
import android.widget.FrameLayout;
import android.view.ViewGroup;
import android.view.View;
import android.graphics.Color;
import android.content.pm.ActivityInfo;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import com.getcapacitor.BridgeWebChromeClient;
import android.app.PictureInPictureParams;
import android.util.Rational;
import android.content.res.Configuration;
import java.io.File;
import java.io.FileOutputStream;
import android.os.Environment;
import android.widget.Toast;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import org.json.JSONObject;
import org.json.JSONArray;
import android.media.AudioRecordingConfiguration;
`;
    
    const bridgesClass = `
    public static volatile String sUserPreferredMic = null;
    public static volatile String sUserPreferredSpeaker = null;
    public static volatile String sLastAutoRouteSource = "none";
    public static volatile long sLastAutoRouteTime = 0;
    public static volatile String sCachedBrowserMicRoute = "not_fetched";
    public static volatile String sCachedBrowserAudioRoute = "not_fetched";
    public static volatile String sCachedBrowserDeviceLabels = "[]";

    public static String getAudioModeName(int mode) {
        switch (mode) {
            case AudioManager.MODE_NORMAL: return "MODE_NORMAL (0)";
            case AudioManager.MODE_RINGTONE: return "MODE_RINGTONE (1)";
            case AudioManager.MODE_IN_CALL: return "MODE_IN_CALL (2)";
            case AudioManager.MODE_IN_COMMUNICATION: return "MODE_IN_COMMUNICATION (3)";
            case 4: return "MODE_CALL_SCREENING (4)";
            default: return "MODE_" + mode;
        }
    }

    public static String getAudioDeviceTypeName(int type) {
        switch (type) {
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE: return "BUILTIN_EARPIECE";
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER: return "BUILTIN_SPEAKER";
            case AudioDeviceInfo.TYPE_WIRED_HEADSET: return "WIRED_HEADSET";
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: return "WIRED_HEADPHONES";
            case AudioDeviceInfo.TYPE_LINE_ANALOG: return "LINE_ANALOG";
            case AudioDeviceInfo.TYPE_LINE_DIGITAL: return "LINE_DIGITAL";
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: return "BLUETOOTH_SCO";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: return "BLUETOOTH_A2DP";
            case AudioDeviceInfo.TYPE_HDMI: return "HDMI";
            case AudioDeviceInfo.TYPE_HDMI_ARC: return "HDMI_ARC";
            case AudioDeviceInfo.TYPE_USB_DEVICE: return "USB_DEVICE";
            case AudioDeviceInfo.TYPE_USB_ACCESSORY: return "USB_ACCESSORY";
            case AudioDeviceInfo.TYPE_USB_HEADSET: return "USB_HEADSET";
            case AudioDeviceInfo.TYPE_TELEPHONY: return "TELEPHONY";
            case AudioDeviceInfo.TYPE_AUX_LINE: return "AUX_LINE";
            case AudioDeviceInfo.TYPE_IP: return "IP";
            case AudioDeviceInfo.TYPE_BUS: return "BUS";
            case AudioDeviceInfo.TYPE_HEARING_AID: return "HEARING_AID";
            case AudioDeviceInfo.TYPE_BUILTIN_MIC: return "BUILTIN_MIC";
            case 26: return "BLE_HEADSET";
            case 27: return "BLE_SPEAKER";
            case 28: return "BLE_BROADCAST";
            default: return "TYPE_" + type;
        }
    }
    public static final String MEDIA_CHANNEL_ID = "elgonady_media_playback";
    public static final int MEDIA_NOTIFICATION_ID = 2027;
    public static volatile boolean isBackgroundMediaActive = false;
    public static volatile boolean isPipActive = false;
    public static volatile String sCurrentMediaTitle = "منصة الجنيدي";
    public static volatile String sCurrentMediaArtist = "مشغل الوسائط";

    public void showMediaNotification(String title, String artist, boolean isPlaying) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(
                    MEDIA_CHANNEL_ID,
                    "مشغل الصوتيات — منصة الجنيدي",
                    NotificationManager.IMPORTANCE_LOW
                );
                channel.setDescription("تشغيل الدروس والصوتيات في الخلفية");
                channel.setShowBadge(false);
                channel.setSound(null, null);
                nm.createNotificationChannel(channel);
            }
            Intent openAppIntent = new Intent(this, MainActivity.class);
            openAppIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent contentPendingIntent = PendingIntent.getActivity(
                this, 0, openAppIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT
            );
            Intent toggleIntent = new Intent("com.elgonady.platform.MEDIA_TOGGLE");
            PendingIntent togglePendingIntent = PendingIntent.getBroadcast(
                this, 1, toggleIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT
            );
            Intent stopIntent = new Intent("com.elgonady.platform.MEDIA_STOP");
            PendingIntent stopPendingIntent = PendingIntent.getBroadcast(
                this, 2, stopIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT
            );
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder = new Notification.Builder(this, MEDIA_CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
            }
            String displayTitle = (title != null && !title.isEmpty()) ? title : "مقطع صوتي تعليمي";
            String displayArtist = (artist != null && !artist.isEmpty()) ? artist : "منصة الجنيدي التعليمية";
            builder.setContentTitle(displayTitle)
                   .setContentText(displayArtist)
                   .setSmallIcon(R.mipmap.ic_launcher)
                   .setContentIntent(contentPendingIntent)
                   .setOngoing(isPlaying)
                   .setAutoCancel(false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                builder.setVisibility(Notification.VISIBILITY_PUBLIC);
                if (isPlaying) {
                    builder.addAction(android.R.drawable.ic_media_pause, "إيقاف مؤقت", togglePendingIntent);
                } else {
                    builder.addAction(android.R.drawable.ic_media_play, "تشغيل", togglePendingIntent);
                }
                builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "إغلاق", stopPendingIntent);
                builder.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1));
            }
            nm.notify(MEDIA_NOTIFICATION_ID, builder.build());
        } catch (Throwable e) {
            android.util.Log.e("MediaNotification", "Error: " + e.getMessage(), e);
        }
    }

    public void hideMediaNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(MEDIA_NOTIFICATION_ID);
            }
        } catch (Exception ignored) {}
    }

    public boolean isUsbAudioConnected() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return false;
            for (AudioDeviceInfo dev : am.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
                int t = dev.getType();
                if (t == AudioDeviceInfo.TYPE_USB_DEVICE || 
                    t == AudioDeviceInfo.TYPE_USB_HEADSET || 
                    t == AudioDeviceInfo.TYPE_USB_ACCESSORY ||
                    t == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    t == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                    t == AudioDeviceInfo.TYPE_LINE_ANALOG) {
                    return true;
                }
            }
            for (AudioDeviceInfo dev : am.getDevices(AudioManager.GET_DEVICES_ALL)) {
                int t = dev.getType();
                if (t == AudioDeviceInfo.TYPE_USB_DEVICE || 
                    t == AudioDeviceInfo.TYPE_USB_HEADSET || 
                    t == AudioDeviceInfo.TYPE_USB_ACCESSORY) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public boolean isBluetoothAudioAvailable() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return false;
            if (Build.VERSION.SDK_INT >= 31) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    return false;
                }
                for (AudioDeviceInfo device : am.getAvailableCommunicationDevices()) {
                    int t = device.getType();
                    if (t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        t == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                        return true;
                    }
                }
            }
            return am.isBluetoothScoAvailableOffCall() || am.isBluetoothA2dpOn();
        } catch (Exception ignored) {
            return false;
        }
    }

    public void applySplitAudioRoute(final String micTarget, final String speakerTarget) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) return;
                    am.setMode(AudioManager.MODE_IN_COMMUNICATION);

                    // أول ما صوت الحصة يبدأ: فوكس + أزرار الصوت للحصة + الشاشة تفضل صاحية
                    if (!classAudioMode) {
                        classAudioMode = true;
                        requestClassAudioFocus();
                        setVolumeControlStream(AudioManager.STREAM_MUSIC);
                        try { getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); } catch (Throwable ignored) {}
                    }

                    // ── DIAGNOSTIC LOGGING (Requirement 1 & 1-b) ──
                    android.util.Log.i("AudioDiagnostic", "=== [applySplitAudioRoute] START ===");
                    android.util.Log.i("AudioDiagnostic", "Targets: micTarget=" + micTarget + ", speakerTarget=" + speakerTarget + ", am.getMode()=" + getAudioModeName(am.getMode()));
                    android.util.Log.i("AudioDiagnostic", "Build.VERSION.SDK_INT=" + Build.VERSION.SDK_INT + ", sUserPreferredMic=" + sUserPreferredMic + ", sUserPreferredSpeaker=" + sUserPreferredSpeaker);

                    // 1. Available Communication Devices (API 31+)
                    if (Build.VERSION.SDK_INT >= 31) {
                        try {
                            java.util.List<AudioDeviceInfo> commDevs = am.getAvailableCommunicationDevices();
                            android.util.Log.i("AudioDiagnostic", "getAvailableCommunicationDevices (" + (commDevs != null ? commDevs.size() : 0) + "):");
                            if (commDevs != null) {
                                for (AudioDeviceInfo dev : commDevs) {
                                    android.util.Log.i("AudioDiagnostic", "  -> CommDev: id=" + dev.getId() + ", name=\\"" + dev.getProductName() + "\\", type=" + dev.getType() + " (" + getAudioDeviceTypeName(dev.getType()) + ")");
                                }
                            }
                        } catch (Throwable t) {
                            android.util.Log.e("AudioDiagnostic", "Error reading getAvailableCommunicationDevices: " + t.getMessage());
                        }
                    } else {
                        android.util.Log.i("AudioDiagnostic", "getAvailableCommunicationDevices: Not supported on API < 31 (current SDK=" + Build.VERSION.SDK_INT + ")");
                    }

                    // 2. Hardware Input & Output Devices
                    try {
                        AudioDeviceInfo[] inDevs = am.getDevices(AudioManager.GET_DEVICES_INPUTS);
                        android.util.Log.i("AudioDiagnostic", "getDevices(GET_DEVICES_INPUTS) (" + (inDevs != null ? inDevs.length : 0) + "):");
                        if (inDevs != null) {
                            for (AudioDeviceInfo dev : inDevs) {
                                android.util.Log.i("AudioDiagnostic", "  -> Input: id=" + dev.getId() + ", name=\\"" + dev.getProductName() + "\\", type=" + dev.getType() + " (" + getAudioDeviceTypeName(dev.getType()) + ")");
                            }
                        }
                    } catch (Throwable t) {
                        android.util.Log.e("AudioDiagnostic", "Error reading GET_DEVICES_INPUTS: " + t.getMessage());
                    }

                    try {
                        AudioDeviceInfo[] outDevs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                        android.util.Log.i("AudioDiagnostic", "getDevices(GET_DEVICES_OUTPUTS) (" + (outDevs != null ? outDevs.length : 0) + "):");
                        if (outDevs != null) {
                            for (AudioDeviceInfo dev : outDevs) {
                                android.util.Log.i("AudioDiagnostic", "  -> Output: id=" + dev.getId() + ", name=\\"" + dev.getProductName() + "\\", type=" + dev.getType() + " (" + getAudioDeviceTypeName(dev.getType()) + ")");
                            }
                        }
                    } catch (Throwable t) {
                        android.util.Log.e("AudioDiagnostic", "Error reading GET_DEVICES_OUTPUTS: " + t.getMessage());
                    }

                    boolean wantsBluetoothMic = "bluetooth".equalsIgnoreCase(micTarget);
                    boolean isUsbMic = "usb".equalsIgnoreCase(micTarget);

                    // 1. Microphone routing
                    if (wantsBluetoothMic) {
                        try {
                            if (Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                am.startBluetoothSco();
                                am.setBluetoothScoOn(true);
                                android.util.Log.i("MainActivity", "SplitRoute: Bluetooth SCO activated for mic");
                            }
                        } catch (Exception ignored) {}
                    } else {
                        // CRITICAL: Stop Bluetooth SCO so external USB mic or phone mic is NOT hijacked by bluetooth!
                        try {
                            am.stopBluetoothSco();
                            am.setBluetoothScoOn(false);
                            android.util.Log.i("MainActivity", "SplitRoute: Bluetooth SCO stopped to prioritize USB/builtin mic");
                        } catch (Exception ignored) {}
                    }

                    boolean wantsSpeaker = "speaker".equalsIgnoreCase(speakerTarget);
                    boolean wantsBluetoothSpeaker = "bluetooth".equalsIgnoreCase(speakerTarget);
                    boolean wantsEarpiece = "earpiece".equalsIgnoreCase(speakerTarget);

                    // 2. Hardware Communication Device Routing (Android 12+ API 31+)
                    if (Build.VERSION.SDK_INT >= 31) {
                        AudioDeviceInfo targetDevice = null;
                        java.util.List<AudioDeviceInfo> available = am.getAvailableCommunicationDevices();

                        // A. User wants USB Mic: prioritize USB audio input peripheral
                        if (isUsbMic) {
                            for (AudioDeviceInfo dev : available) {
                                int t = dev.getType();
                                if (t == AudioDeviceInfo.TYPE_USB_HEADSET || 
                                    t == AudioDeviceInfo.TYPE_USB_DEVICE || 
                                    t == AudioDeviceInfo.TYPE_USB_ACCESSORY || 
                                    t == AudioDeviceInfo.TYPE_WIRED_HEADSET) {
                                    targetDevice = dev;
                                    break;
                                }
                            }
                        }

                        // B. User wants Bluetooth Mic:
                        if (targetDevice == null && wantsBluetoothMic) {
                            for (AudioDeviceInfo dev : available) {
                                int t = dev.getType();
                                if (t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                                    targetDevice = dev;
                                    break;
                                }
                            }
                        }

                        // C. User wants Speaker (and no USB communication peripheral active):
                        if (targetDevice == null && wantsSpeaker) {
                            for (AudioDeviceInfo dev : available) {
                                if (dev.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                                    targetDevice = dev;
                                    break;
                                }
                            }
                        } else if (targetDevice == null && wantsEarpiece) {
                            for (AudioDeviceInfo dev : available) {
                                if (dev.getType() == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
                                    targetDevice = dev;
                                    break;
                                }
                            }
                        }

                        if (targetDevice != null) {
                            am.setCommunicationDevice(targetDevice);
                            android.util.Log.i("MainActivity", "setCommunicationDevice: " + targetDevice.getProductName() + " (type=" + targetDevice.getType() + ")");
                        } else {
                            am.clearCommunicationDevice();
                        }
                    }

                    // 3. Speakerphone flag
                    am.setSpeakerphoneOn(wantsSpeaker);
                    android.util.Log.i("MainActivity", "applySplitAudioRoute: mic=" + micTarget + " (isUsb=" + isUsbMic + "), speaker=" + speakerTarget);

                    // 4. Delayed 1500ms audit of getCommunicationDevice() (Requirement 1)
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                AudioManager amDelayed = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                                if (amDelayed == null) return;
                                if (Build.VERSION.SDK_INT >= 31) {
                                    AudioDeviceInfo activeComm = amDelayed.getCommunicationDevice();
                                    if (activeComm != null) {
                                        android.util.Log.i("AudioDiagnostic", "=== [applySplitAudioRoute +1500ms] getCommunicationDevice: id=" + activeComm.getId() + ", name=\\"" + activeComm.getProductName() + "\\", type=" + activeComm.getType() + " (" + getAudioDeviceTypeName(activeComm.getType()) + "), isSpeakerphoneOn=" + amDelayed.isSpeakerphoneOn() + ", isBluetoothScoOn=" + amDelayed.isBluetoothScoOn());
                                    } else {
                                        android.util.Log.i("AudioDiagnostic", "=== [applySplitAudioRoute +1500ms] getCommunicationDevice: NULL (System Default Routing), isSpeakerphoneOn=" + amDelayed.isSpeakerphoneOn() + ", isBluetoothScoOn=" + amDelayed.isBluetoothScoOn());
                                    }
                                } else {
                                    android.util.Log.i("AudioDiagnostic", "=== [applySplitAudioRoute +1500ms] Legacy Output Mode: isSpeakerphoneOn=" + amDelayed.isSpeakerphoneOn() + ", isBluetoothScoOn=" + amDelayed.isBluetoothScoOn() + ", isBluetoothA2dpOn=" + amDelayed.isBluetoothA2dpOn());
                                }

                                // Dual Verification: Active Recording Device from AudioManager (API 24+)
                                if (Build.VERSION.SDK_INT >= 24) {
                                    try {
                                        java.util.List<AudioRecordingConfiguration> configs = amDelayed.getActiveRecordingConfigurations();
                                        android.util.Log.i("AudioDiagnostic", "=== [applySplitAudioRoute +1500ms] getActiveRecordingConfigurations (Active Input Source count=" + (configs != null ? configs.size() : 0) + "):");
                                        if (configs != null && configs.size() > 0) {
                                            for (AudioRecordingConfiguration config : configs) {
                                                AudioDeviceInfo inDev = config.getAudioDevice();
                                                if (inDev != null) {
                                                    android.util.Log.i("AudioDiagnostic", "  -> ActiveRecordingDev: id=" + inDev.getId() + ", name=\\"" + inDev.getProductName() + "\\", type=" + inDev.getType() + " (" + getAudioDeviceTypeName(inDev.getType()) + "), clientAudioSource=" + config.getClientAudioSource());
                                                }
                                            }
                                        } else {
                                            android.util.Log.i("AudioDiagnostic", "  -> ActiveRecordingDev: No active recording session currently running (mic stream not open yet)");
                                        }
                                    } catch (Throwable t) {
                                        android.util.Log.e("AudioDiagnostic", "Error reading getActiveRecordingConfigurations: " + t.getMessage());
                                    }
                                }
                            } catch (Throwable t) {
                                android.util.Log.e("AudioDiagnostic", "Error in 1500ms delayed getCommunicationDevice audit: " + t.getMessage());
                            }
                        }
                    }, 1500);

                } catch (Exception e) {
                    android.util.Log.e("MainActivity", "applySplitAudioRoute error: " + e.getMessage());
                }
            }
        });
    }

    public void autoRouteAudio() {
        autoRouteAudio("unspecified");
    }

    public void autoRouteAudio(final String source) {
        final long callTime = System.currentTimeMillis();
        sLastAutoRouteSource = source;
        sLastAutoRouteTime = callTime;

        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) return;
                    am.setMode(AudioManager.MODE_IN_COMMUNICATION);

                    // Permissions check
                    boolean hasRecordAudio = ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
                    boolean hasBtConnect = Build.VERSION.SDK_INT >= 31 ? (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) : true;

                    // Log Requirement 1-b
                    android.util.Log.i("AudioDiagnostic", "=== [autoRouteAudio] INVOKED ===");
                    android.util.Log.i("AudioDiagnostic", "Source/Reason: " + source + " at timestamp " + callTime + " (" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date(callTime)) + ")");
                    android.util.Log.i("AudioDiagnostic", "Build.VERSION.SDK_INT=" + Build.VERSION.SDK_INT + ", Permissions: RECORD_AUDIO=" + hasRecordAudio + ", BLUETOOTH_CONNECT=" + hasBtConnect);
                    android.util.Log.i("AudioDiagnostic", "Preferred in MainActivity: sUserPreferredMic=" + sUserPreferredMic + ", sUserPreferredSpeaker=" + sUserPreferredSpeaker);
                    android.util.Log.i("AudioDiagnostic", "LocalStorage Cached: aljunaidi_mobile_mic_route=" + sCachedBrowserMicRoute + ", aljunaidi_mobile_audio_route=" + sCachedBrowserAudioRoute);
                    android.util.Log.i("AudioDiagnostic", "Browser enumerateDevices labels: " + sCachedBrowserDeviceLabels);

                    // Trigger background query to WebView to refresh localStorage and enumerateDevices labels
                    try {
                        final WebView webView = MainActivity.this.bridge != null ? MainActivity.this.bridge.getWebView() : null;
                        if (webView != null) {
                            webView.evaluateJavascript(
                                "(function() {" +
                                "  try {" +
                                "    var mic = localStorage.getItem('aljunaidi_mobile_mic_route') || '';" +
                                "    var spk = localStorage.getItem('aljunaidi_mobile_audio_route') || '';" +
                                "    if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {" +
                                "      navigator.mediaDevices.enumerateDevices().then(function(devs) {" +
                                "        var labels = devs.map(function(d) { return d.kind + ': ' + (d.label || '(no_label)') + ' [' + d.deviceId + ']'; });" +
                                "        if (window.AndroidAudio && window.AndroidAudio.updateBrowserAudioDiagnostics) {" +
                                "          window.AndroidAudio.updateBrowserAudioDiagnostics(mic, spk, JSON.stringify(labels));" +
                                "        }" +
                                "      }).catch(function(err) {" +
                                "        if (window.AndroidAudio && window.AndroidAudio.updateBrowserAudioDiagnostics) {" +
                                "          window.AndroidAudio.updateBrowserAudioDiagnostics(mic, spk, JSON.stringify(['error: ' + err.message]));" +
                                "        }" +
                                "      });" +
                                "    } else if (window.AndroidAudio && window.AndroidAudio.updateBrowserAudioDiagnostics) {" +
                                "      window.AndroidAudio.updateBrowserAudioDiagnostics(mic, spk, JSON.stringify(['mediaDevices not available']));" +
                                "    }" +
                                "  } catch (e) {}" +
                                "})();", null
                            );
                        }
                    } catch (Throwable t) {
                        android.util.Log.w("AudioDiagnostic", "Could not trigger browser audio sync: " + t.getMessage());
                    }

                    boolean hasUsb = isUsbAudioConnected();
                    boolean hasBt = isBluetoothAudioAvailable();

                    String mic = sUserPreferredMic != null ? sUserPreferredMic : (hasUsb ? "usb" : (hasBt ? "bluetooth" : "phone"));
                    String speaker = sUserPreferredSpeaker != null ? sUserPreferredSpeaker : (hasBt ? "bluetooth" : "speaker");

                    applySplitAudioRoute(mic, speaker);
                } catch (Exception e) {
                    android.util.Log.e("MainActivity", "autoRouteAudio error: " + e.getMessage());
                }
            }
        });
    }

    public class AndroidAudioBridge {
        @JavascriptInterface
        public void autoRoute() {
            MainActivity.this.autoRouteAudio("bridge_autoRoute");
        }

        @JavascriptInterface
        public void autoRouteAudio() {
            MainActivity.this.autoRouteAudio("bridge_autoRouteAudio");
        }

        @JavascriptInterface
        public boolean isUsbConnected() {
            return isUsbAudioConnected();
        }

        @JavascriptInterface
        public boolean isBluetoothAvailable() {
            return isBluetoothAudioAvailable();
        }

        @JavascriptInterface
        public void updateBrowserAudioDiagnostics(String micRoute, String audioRoute, String deviceLabelsJson) {
            sCachedBrowserMicRoute = micRoute != null ? micRoute : "";
            sCachedBrowserAudioRoute = audioRoute != null ? audioRoute : "";
            sCachedBrowserDeviceLabels = deviceLabelsJson != null ? deviceLabelsJson : "[]";
            android.util.Log.i("AudioDiagnostic", "Browser Audio Sync: micRoute=" + sCachedBrowserMicRoute + ", audioRoute=" + sCachedBrowserAudioRoute + ", browserLabels=" + sCachedBrowserDeviceLabels);
        }

        @JavascriptInterface
        public String getAudioDebugInfo() {
            try {
                JSONObject json = new JSONObject();
                long now = System.currentTimeMillis();
                json.put("timestamp", now);
                json.put("formattedTime", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date(now)));
                json.put("sdkInt", Build.VERSION.SDK_INT);

                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    json.put("audioMode", am.getMode());
                    json.put("audioModeName", getAudioModeName(am.getMode()));
                    json.put("isSpeakerphoneOn", am.isSpeakerphoneOn());
                    json.put("isBluetoothScoOn", am.isBluetoothScoOn());
                    json.put("isBluetoothA2dpOn", am.isBluetoothA2dpOn());

                    if (Build.VERSION.SDK_INT >= 31) {
                        AudioDeviceInfo currentComm = am.getCommunicationDevice();
                        if (currentComm != null) {
                            JSONObject curJson = new JSONObject();
                            curJson.put("id", currentComm.getId());
                            curJson.put("name", String.valueOf(currentComm.getProductName()));
                            curJson.put("type", currentComm.getType());
                            curJson.put("typeName", getAudioDeviceTypeName(currentComm.getType()));
                            json.put("currentCommunicationDevice", curJson);
                        } else {
                            json.put("currentCommunicationDevice", JSONObject.NULL);
                        }

                        JSONArray availArr = new JSONArray();
                        java.util.List<AudioDeviceInfo> commList = am.getAvailableCommunicationDevices();
                        if (commList != null) {
                            for (AudioDeviceInfo dev : commList) {
                                JSONObject d = new JSONObject();
                                d.put("id", dev.getId());
                                d.put("name", String.valueOf(dev.getProductName()));
                                d.put("type", dev.getType());
                                d.put("typeName", getAudioDeviceTypeName(dev.getType()));
                                availArr.put(d);
                            }
                        }
                        json.put("availableCommunicationDevices", availArr);
                    } else {
                        json.put("availableCommunicationDevices", new JSONArray());
                        json.put("currentCommunicationDevice", JSONObject.NULL);
                    }

                    JSONArray inArr = new JSONArray();
                    AudioDeviceInfo[] inDevs = am.getDevices(AudioManager.GET_DEVICES_INPUTS);
                    if (inDevs != null) {
                        for (AudioDeviceInfo dev : inDevs) {
                            JSONObject d = new JSONObject();
                            d.put("id", dev.getId());
                            d.put("name", String.valueOf(dev.getProductName()));
                            d.put("type", dev.getType());
                            d.put("typeName", getAudioDeviceTypeName(dev.getType()));
                            inArr.put(d);
                        }
                    }
                    json.put("inputDevices", inArr);

                    JSONArray outArr = new JSONArray();
                    AudioDeviceInfo[] outDevs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                    if (outDevs != null) {
                        for (AudioDeviceInfo dev : outDevs) {
                            JSONObject d = new JSONObject();
                            d.put("id", dev.getId());
                            d.put("name", String.valueOf(dev.getProductName()));
                            d.put("type", dev.getType());
                            d.put("typeName", getAudioDeviceTypeName(dev.getType()));
                            outArr.put(d);
                        }
                    }
                    json.put("outputDevices", outArr);

                    // Dual Verification: Active Recording Device (API 24+)
                    JSONArray recArr = new JSONArray();
                    if (Build.VERSION.SDK_INT >= 24) {
                        try {
                            java.util.List<AudioRecordingConfiguration> recConfigs = am.getActiveRecordingConfigurations();
                            if (recConfigs != null) {
                                for (AudioRecordingConfiguration config : recConfigs) {
                                    AudioDeviceInfo inDev = config.getAudioDevice();
                                    if (inDev != null) {
                                        JSONObject r = new JSONObject();
                                        r.put("id", inDev.getId());
                                        r.put("name", String.valueOf(inDev.getProductName()));
                                        r.put("type", inDev.getType());
                                        r.put("typeName", getAudioDeviceTypeName(inDev.getType()));
                                        r.put("clientAudioSource", config.getClientAudioSource());
                                        recArr.put(r);
                                    }
                                }
                            }
                        } catch (Throwable t) {}
                    }
                    json.put("activeRecordingDevices", recArr);
                }

                JSONObject perms = new JSONObject();
                perms.put("RECORD_AUDIO", ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED);
                perms.put("BLUETOOTH_CONNECT", Build.VERSION.SDK_INT >= 31 ? (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) : true);
                json.put("permissions", perms);

                JSONObject prefs = new JSONObject();
                prefs.put("sUserPreferredMic", sUserPreferredMic != null ? sUserPreferredMic : JSONObject.NULL);
                prefs.put("sUserPreferredSpeaker", sUserPreferredSpeaker != null ? sUserPreferredSpeaker : JSONObject.NULL);
                json.put("preferences", prefs);

                JSONObject hwStatus = new JSONObject();
                hwStatus.put("isUsbConnected", isUsbAudioConnected());
                hwStatus.put("isBluetoothAvailable", isBluetoothAudioAvailable());
                json.put("hardwareStatus", hwStatus);

                JSONObject lastRoute = new JSONObject();
                lastRoute.put("source", sLastAutoRouteSource);
                lastRoute.put("timestamp", sLastAutoRouteTime);
                json.put("lastAutoRoute", lastRoute);

                JSONObject lsJson = new JSONObject();
                lsJson.put("aljunaidi_mobile_mic_route", sCachedBrowserMicRoute);
                lsJson.put("aljunaidi_mobile_audio_route", sCachedBrowserAudioRoute);
                json.put("localStorage", lsJson);

                try {
                    json.put("browserDeviceLabels", new JSONArray(sCachedBrowserDeviceLabels));
                } catch (Exception e) {
                    json.put("browserDeviceLabels", new JSONArray());
                }

                return json.toString();
            } catch (Throwable t) {
                return "{\\"error\\":\\"" + t.getMessage() + "\\"}";
            }
        }

        @JavascriptInterface
        public void setSplitRoute(final String micTarget, final String speakerTarget) {
            sUserPreferredMic = micTarget;
            sUserPreferredSpeaker = speakerTarget;
            applySplitAudioRoute(micTarget, speakerTarget);
        }

        @JavascriptInterface
        public void enableBluetoothMic() {
            sUserPreferredMic = "bluetooth";
            sUserPreferredSpeaker = "bluetooth";
            applySplitAudioRoute("bluetooth", "bluetooth");
        }

        @JavascriptInterface
        public void forceSpeaker(final boolean enabled) {
            sUserPreferredSpeaker = enabled ? "speaker" : "earpiece";
            applySplitAudioRoute(sUserPreferredMic != null ? sUserPreferredMic : "auto", enabled ? "speaker" : "earpiece");
        }

        @JavascriptInterface
        public void setRoute(final String target) {
            if ("usb".equalsIgnoreCase(target) || "usb_mic".equalsIgnoreCase(target)) {
                sUserPreferredMic = "usb";
                sUserPreferredSpeaker = "speaker";
                applySplitAudioRoute("usb", "speaker");
            } else if ("usb_bluetooth".equalsIgnoreCase(target)) {
                sUserPreferredMic = "usb";
                sUserPreferredSpeaker = "bluetooth";
                applySplitAudioRoute("usb", "bluetooth");
            } else if ("bluetooth".equalsIgnoreCase(target)) {
                sUserPreferredMic = "bluetooth";
                sUserPreferredSpeaker = "bluetooth";
                applySplitAudioRoute("bluetooth", "bluetooth");
            } else if ("speaker".equalsIgnoreCase(target)) {
                sUserPreferredSpeaker = "speaker";
                applySplitAudioRoute(sUserPreferredMic != null ? sUserPreferredMic : "auto", "speaker");
            } else if ("earpiece".equalsIgnoreCase(target)) {
                sUserPreferredSpeaker = "earpiece";
                applySplitAudioRoute(sUserPreferredMic != null ? sUserPreferredMic : "auto", "earpiece");
            } else {
                MainActivity.this.autoRouteAudio("bridge_setRoute_fallback:" + target);
            }
        }
        @JavascriptInterface
        public void requestClassroomPermissions() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            java.util.List<String> perms = new java.util.ArrayList<>();
                            if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                perms.add(Manifest.permission.RECORD_AUDIO);
                            }
                            if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                perms.add(Manifest.permission.CAMERA);
                            }
                            if (Build.VERSION.SDK_INT >= 31 && ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                                perms.add(Manifest.permission.BLUETOOTH_CONNECT);
                            }
                            if (perms.size() > 0) {
                                ActivityCompat.requestPermissions(MainActivity.this, perms.toArray(new String[0]), 102);
                            }
                        }
                    } catch (Exception ignored) {}
                    enterClassAudioMode("classroom_permissions");
                }
            });
        }

        @JavascriptInterface
        public void enterPip() {
            enterPipMode();
        }

        @JavascriptInterface
        public void setPipActive(final boolean active) {
            MainActivity.isPipActive = active;
        }

        @JavascriptInterface
        public void startBackgroundPlayback(final String title, final String artist) {
            MainActivity.isBackgroundMediaActive = true;
            MainActivity.sCurrentMediaTitle = title != null ? title : "منصة الجنيدي";
            MainActivity.sCurrentMediaArtist = artist != null ? artist : "مشغل الوسائط";
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showMediaNotification(title, artist, true);
                }
            });
        }

        @JavascriptInterface
        public void updatePlaybackState(final boolean isPlaying) {
            if (MainActivity.isBackgroundMediaActive) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        showMediaNotification(MainActivity.sCurrentMediaTitle, MainActivity.sCurrentMediaArtist, isPlaying);
                    }
                });
            }
        }

        @JavascriptInterface
        public void stopBackgroundPlayback() {
            MainActivity.isBackgroundMediaActive = false;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    hideMediaNotification();
                }
            });
        }

        @JavascriptInterface
        public void openExternal(final String url) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                    } catch (Exception e) {
                        android.util.Log.e("AndroidAudioBridge", "openExternal error: " + e.getMessage());
                    }
                }
            });
        }
    }

    public class AndroidScreenShareBridge {
        @JavascriptInterface
        public boolean isAvailable() {
            return true;
        }

        @JavascriptInterface
        public String getLatestFrame() {
            byte[] jpeg = ScreenCaptureService.sLatestJpeg;
            if (jpeg == null || jpeg.length == 0) return "";
            return android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP);
        }

        @JavascriptInterface
        public boolean hasNewFrame() {
            return ScreenCaptureService.sLatestJpeg != null;
        }

        @JavascriptInterface
        public int getFrameWidth() {
            return ScreenCaptureService.sFrameWidth > 0 ? ScreenCaptureService.sFrameWidth : 720;
        }

        @JavascriptInterface
        public int getFrameHeight() {
            return ScreenCaptureService.sFrameHeight > 0 ? ScreenCaptureService.sFrameHeight : 1280;
        }

        @JavascriptInterface
        public String getStreamUrl() {
            return "http://127.0.0.1:49152/stream";
        }

        @JavascriptInterface
        public void startScreenShare() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
                        if (mpm != null) {
                            Intent captureIntent;
                            if (Build.VERSION.SDK_INT >= 34) {
                                // In Android 14+, default display restricts to entire screen, preventing single-app self-capture crash
                                captureIntent = mpm.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay());
                            } else {
                                captureIntent = mpm.createScreenCaptureIntent();
                            }
                            startActivityForResult(captureIntent, 1002);
                        }
                    } catch (Throwable e) {
                        android.util.Log.e("AndroidScreenShare", "Start error: " + e.getMessage());
                        final WebView webView = MainActivity.this.bridge.getWebView();
                        if (webView != null) {
                            webView.evaluateJavascript("if (typeof window.__onAndroidScreenShareFailed === 'function') window.__onAndroidScreenShareFailed('INTENT_ERROR');", null);
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public void minimizeApp() {
            enterPipMode();
        }

        @JavascriptInterface
        public void saveVideoToGallery(final String base64Data, final String fileName) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (base64Data == null || base64Data.isEmpty()) {
                            Toast.makeText(MainActivity.this, "لا توجد بيانات فيديو للحفظ", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        byte[] videoBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        if (!downloadsDir.exists()) {
                            downloadsDir.mkdirs();
                        }
                        String cleanName = (fileName != null && !fileName.isEmpty()) ? fileName : ("lesson_recording_" + System.currentTimeMillis() + ".mp4");
                        File videoFile = new File(downloadsDir, cleanName);
                        FileOutputStream fos = new FileOutputStream(videoFile);
                        fos.write(videoBytes);
                        fos.flush();
                        fos.close();

                        // Notify system media scanner so it appears in Gallery/Videos/Files immediately
                        Intent scanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                        scanIntent.setData(Uri.fromFile(videoFile));
                        sendBroadcast(scanIntent);

                        Toast.makeText(MainActivity.this, "🎬 تم حفظ تسجيل الحصة بنجاح في مجلد التنزيلات (Downloads): " + cleanName, Toast.LENGTH_LONG).show();
                    } catch (Throwable e) {
                        android.util.Log.e("SaveVideo", "Error saving video: " + e.getMessage(), e);
                        Toast.makeText(MainActivity.this, "تعذّر حفظ الفيديو تلقائياً، يمكنك استخدام زر المشاركة المباشرة", Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void savePdfToDownloads(final String base64Data, final String fileName) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (base64Data == null || base64Data.isEmpty()) {
                            Toast.makeText(MainActivity.this, "لا توجد بيانات PDF للحفظ", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        byte[] pdfBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        if (!downloadsDir.exists()) {
                            downloadsDir.mkdirs();
                        }
                        String cleanName = (fileName != null && !fileName.isEmpty()) ? fileName : ("poster_" + System.currentTimeMillis() + ".pdf");
                        File pdfFile = new File(downloadsDir, cleanName);
                        FileOutputStream fos = new FileOutputStream(pdfFile);
                        fos.write(pdfBytes);
                        fos.flush();
                        fos.close();

                        Intent scanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                        scanIntent.setData(Uri.fromFile(pdfFile));
                        sendBroadcast(scanIntent);

                        Toast.makeText(MainActivity.this, "📄 تم حفظ ملف الـ PDF بنجاح في مجلد التنزيلات (Downloads): " + cleanName, Toast.LENGTH_LONG).show();
                    } catch (Throwable e) {
                        android.util.Log.e("SavePdf", "Error saving pdf: " + e.getMessage(), e);
                        Toast.makeText(MainActivity.this, "تعذّر حفظ الـ PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void saveFileToDownloads(final String base64Data, final String fileName, final String mimeType) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (base64Data == null || base64Data.isEmpty()) {
                            Toast.makeText(MainActivity.this, "لا توجد بيانات للحفظ", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        byte[] fileBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        if (!downloadsDir.exists()) {
                            downloadsDir.mkdirs();
                        }
                        String cleanName = (fileName != null && !fileName.isEmpty()) ? fileName : ("file_" + System.currentTimeMillis());
                        File targetFile = new File(downloadsDir, cleanName);
                        FileOutputStream fos = new FileOutputStream(targetFile);
                        fos.write(fileBytes);
                        fos.flush();
                        fos.close();

                        Intent scanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                        scanIntent.setData(Uri.fromFile(targetFile));
                        sendBroadcast(scanIntent);

                        Toast.makeText(MainActivity.this, "📥 تم حفظ الملف بنجاح في مجلد التنزيلات (Downloads): " + cleanName, Toast.LENGTH_LONG).show();
                    } catch (Throwable e) {
                        android.util.Log.e("SaveFile", "Error saving file: " + e.getMessage(), e);
                        Toast.makeText(MainActivity.this, "تعذّر حفظ الملف: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void printPdf(final String base64Data, final String jobName) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (base64Data == null || base64Data.isEmpty()) {
                            Toast.makeText(MainActivity.this, "لا توجد بيانات للطباعة", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        byte[] pdfBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                        final File tempFile = new File(getCacheDir(), "print_poster_temp.pdf");
                        FileOutputStream fos = new FileOutputStream(tempFile);
                        fos.write(pdfBytes);
                        fos.flush();
                        fos.close();

                        android.print.PrintManager printManager = (android.print.PrintManager) getSystemService(Context.PRINT_SERVICE);
                        if (printManager != null) {
                            String name = (jobName != null && !jobName.isEmpty()) ? jobName : "طباعة البوستر";
                            printManager.print(name, new android.print.PrintDocumentAdapter() {
                                @Override
                                public void onLayout(android.print.PrintAttributes oldAttributes, android.print.PrintAttributes newAttributes, android.os.CancellationSignal cancellationSignal, LayoutResultCallback callback, android.os.Bundle extras) {
                                    if (cancellationSignal != null && cancellationSignal.isCanceled()) {
                                        callback.onLayoutCancelled();
                                        return;
                                    }
                                    android.print.PrintDocumentInfo info = new android.print.PrintDocumentInfo.Builder("poster.pdf")
                                            .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                                            .build();
                                    callback.onLayoutFinished(info, true);
                                }

                                @Override
                                public void onWrite(android.print.PageRange[] pages, android.os.ParcelFileDescriptor destination, android.os.CancellationSignal cancellationSignal, WriteResultCallback callback) {
                                    try (java.io.FileInputStream in = new java.io.FileInputStream(tempFile);
                                         java.io.FileOutputStream out = new java.io.FileOutputStream(destination.getFileDescriptor())) {
                                        byte[] buf = new byte[16384];
                                        int bytesRead;
                                        while ((bytesRead = in.read(buf)) > 0) {
                                            if (cancellationSignal != null && cancellationSignal.isCanceled()) {
                                                callback.onWriteCancelled();
                                                return;
                                            }
                                            out.write(buf, 0, bytesRead);
                                        }
                                        callback.onWriteFinished(new android.print.PageRange[]{android.print.PageRange.ALL_PAGES});
                                    } catch (Exception e) {
                                        callback.onWriteFailed(e.getMessage());
                                    }
                                }
                            }, null);
                        }
                    } catch (Throwable e) {
                        android.util.Log.e("PrintPdf", "Error printing pdf: " + e.getMessage(), e);
                    }
                }
            });
        }

        @JavascriptInterface
        public void stopScreenShare() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent stopIntent = new Intent(MainActivity.this, ScreenCaptureService.class);
                        stopIntent.setAction("STOP");
                        startService(stopIntent);
                    } catch (Exception ignored) {}
                }
            });
        }

        @JavascriptInterface
        public boolean isStreaming() {
            return ScreenCaptureService.isStreaming();
        }

        @JavascriptInterface
        public void enterPip() {
            enterPipMode();
        }

        @JavascriptInterface
        public void openExternal(final String url) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception ignored) {}
        }
    }
`;

    const overrideMethod = bridgesClass + `
    private View customVideoView = null;
    private WebChromeClient.CustomViewCallback customVideoViewCallback = null;
    private FrameLayout customVideoContainer = null;

    public void hideCustomVideoView() {
        if (customVideoView == null) return;
        ViewGroup decorView = (ViewGroup) getWindow().getDecorView();
        if (customVideoContainer != null) {
            decorView.removeView(customVideoContainer);
            customVideoContainer = null;
        }
        customVideoView = null;
        if (customVideoViewCallback != null) {
            try { customVideoViewCallback.onCustomViewHidden(); } catch (Exception ignored) {}
            customVideoViewCallback = null;
        }
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER);
    }

    @Override
    public void onBackPressed() {
        if (customVideoView != null) {
            hideCustomVideoView();
            return;
        }
        super.onBackPressed();
    }

    public void enterPipMode() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        PictureInPictureParams.Builder pipBuilder = new PictureInPictureParams.Builder();
                        Rational rational = (isBackgroundMediaActive || isPipActive) ? new Rational(16, 9) : new Rational(9, 16);
                        pipBuilder.setAspectRatio(rational);
                        enterPictureInPictureMode(pipBuilder.build());
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        enterPictureInPictureMode();
                    } else {
                        moveTaskToBack(true);
                    }
                } catch (Exception e) {
                    try { moveTaskToBack(true); } catch (Exception ignored) {}
                }
            }
        });
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (ScreenCaptureService.isStreaming() || isPipActive || isBackgroundMediaActive) {
            enterPipMode();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        try {
            final WebView webView = MainActivity.this.bridge.getWebView();
            if (webView != null) {
                webView.evaluateJavascript("if (typeof window.__onPipModeChanged === 'function') window.__onPipModeChanged(" + isInPictureInPictureMode + ");", null);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onPause() {
        super.onPause();
        if (ScreenCaptureService.isStreaming() || isBackgroundMediaActive || isPipActive) {
            try {
                final WebView webView = MainActivity.this.bridge.getWebView();
                if (webView != null) {
                    webView.onResume();
                    webView.resumeTimers();
                }
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onDestroy() {
        try { exitClassAudioMode("activity_destroy"); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (!isPipActive && !isBackgroundMediaActive) {
            exitClassAudioMode("activity_stop");
        }
        if (ScreenCaptureService.isStreaming() || isBackgroundMediaActive || isPipActive) {
            try {
                final WebView webView = MainActivity.this.bridge.getWebView();
                if (webView != null) {
                    webView.onResume();
                    webView.resumeTimers();
                }
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        try {
            final WebView webView = MainActivity.this.bridge.getWebView();
            if (webView != null) {
                webView.onResume();
                webView.resumeTimers();
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Register Media Playback BroadcastReceiver for lockscreen and notification actions
        try {
            IntentFilter mediaFilter = new IntentFilter();
            mediaFilter.addAction("com.elgonady.platform.MEDIA_TOGGLE");
            mediaFilter.addAction("com.elgonady.platform.MEDIA_STOP");
            registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String action = intent != null ? intent.getAction() : null;
                    if ("com.elgonady.platform.MEDIA_TOGGLE".equals(action)) {
                        final WebView wv = MainActivity.this.bridge.getWebView();
                        if (wv != null) {
                            wv.evaluateJavascript("if (typeof window.__toggleMediaPlayback === 'function') window.__toggleMediaPlayback();", null);
                        }
                    } else if ("com.elgonady.platform.MEDIA_STOP".equals(action)) {
                        MainActivity.isBackgroundMediaActive = false;
                        hideMediaNotification();
                        final WebView wv = MainActivity.this.bridge.getWebView();
                        if (wv != null) {
                            wv.evaluateJavascript("if (typeof window.__stopMediaPlayback === 'function') window.__stopMediaPlayback();", null);
                        }
                    }
                }
            }, mediaFilter);
        } catch (Exception ignored) {}

        // Notification channels + self-update plumbing (added with the update check)
        try {
            ensureNotificationChannels();
            IntentFilter downloadFilter = new IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            androidx.core.content.ContextCompat.registerReceiver(this, new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    try {
                        long finishedId = intent.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                        if (finishedId != -1L && finishedId == lastUpdateDownloadId) {
                            openDownloadedApk(finishedId);
                        }
                    } catch (Throwable ignored) {}
                }
            }, downloadFilter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
            new Handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    checkForAppUpdate(false);
                }
            }, 3500);
        } catch (Throwable ignored) {}

        // Request Post Notifications on Android 13+ (Standard, Non-blocking)
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
                }
            } catch (Exception ignored) {}
        }

        // Audio peripheral listener without forced communication mode at startup
        try {
            final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                if (Build.VERSION.SDK_INT >= 23) {
                    am.registerAudioDeviceCallback(new AudioDeviceCallback() {
                        @Override
                        public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                            if (am.getMode() == AudioManager.MODE_IN_COMMUNICATION) {
                                autoRouteAudio("device_callback_added");
                            }
                        }
                        @Override
                        public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                            if (am.getMode() == AudioManager.MODE_IN_COMMUNICATION) {
                                autoRouteAudio("device_callback_removed");
                            }
                        }
                    }, null);
                }

                // Register broadcast receiver for Bluetooth connection and plug changes
                try {
                    IntentFilter audioFilter = new IntentFilter();
                    audioFilter.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
                    audioFilter.addAction(BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED);
                    audioFilter.addAction(AudioManager.ACTION_HEADSET_PLUG);
                    audioFilter.addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED);
                    registerReceiver(new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context context, Intent intent) {
                            if (am.getMode() == AudioManager.MODE_IN_COMMUNICATION) {
                                autoRouteAudio("broadcast_receiver:" + (intent != null ? intent.getAction() : "unknown"));
                            }
                        }
                    }, audioFilter);
                } catch (Exception ignored) {}
            }
            
            final WebView webView = this.bridge.getWebView();
            if (webView != null) {
                WebSettings webSettings = webView.getSettings();
                webSettings.setJavaScriptEnabled(true);
                webSettings.setDomStorageEnabled(true);
                webSettings.setDatabaseEnabled(true);
                // الجلسة لازم تتحفظ بين التشغيلات: كوكيز المتصفح + كوكيز الطرف التالت (جوجل/سوبابيز)
                try {
                    android.webkit.CookieManager cookieManager = android.webkit.CookieManager.getInstance();
                    cookieManager.setAcceptCookie(true);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        cookieManager.setAcceptThirdPartyCookies(webView, true);
                    }
                } catch (Throwable ignored) {}
                // من غير ما نشيل علامة wv، جوجل بترفض شاشة اختيار الحساب جوه الـWebView
                try {
                    String ua = webSettings.getUserAgentString();
                    if (ua != null && ua.contains("; wv")) {
                        webSettings.setUserAgentString(ua.replace("; wv", ""));
                    }
                } catch (Throwable ignored) {}
                webSettings.setMediaPlaybackRequiresUserGesture(false);
                webSettings.setAllowFileAccess(true);
                webSettings.setAllowContentAccess(true);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
                }
                
                // CRITICAL: Subclass Capacitor's BridgeWebChromeClient to retain ALL bridge messaging!
                webView.setWebChromeClient(new com.getcapacitor.BridgeWebChromeClient(MainActivity.this.bridge) {
                    @Override
                    public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                // Ask Android for RECORD_AUDIO / CAMERA first, then answer the page.
                                // Granting here without the Android grant makes getUserMedia fail silently.
                                handleWebViewPermissionRequest(request);
                            }
                        });
                    }

                    @Override
                    public void onProgressChanged(WebView view, int newProgress) {
                        super.onProgressChanged(view, newProgress);
                        if (newProgress >= 100) {
                            installNotificationPolyfill(view);
                        }
                    }

                    @Override
                    public void onShowCustomView(View view, WebChromeClient.CustomViewCallback callback) {
                        if (customVideoView != null) {
                            hideCustomVideoView();
                            return;
                        }
                        customVideoView = view;
                        customVideoViewCallback = callback;
                        
                        ViewGroup decorView = (ViewGroup) getWindow().getDecorView();
                        customVideoContainer = new FrameLayout(MainActivity.this);
                        customVideoContainer.setBackgroundColor(Color.BLACK);
                        customVideoContainer.addView(view, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        ));
                        decorView.addView(customVideoContainer, new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        ));
                        
                        getWindow().getDecorView().setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        );
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                    }

                    @Override
                    public void onHideCustomView() {
                        hideCustomVideoView();
                    }
                });

                // مراقبة الرابط: الخروج من الغرفة (زر الخروج) بيعمل location.replace،
                // فبنعرف منه إن الحصة خلصت ونسيب فوكس الصوت ونرجّع التوجيه زي الأول.
                try {
                    webView.setWebViewClient(new com.getcapacitor.BridgeWebViewClient(MainActivity.this.bridge) {
                        @Override
                        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                            super.doUpdateVisitedHistory(view, url, isReload);
                            handleClassUrlChange(url);
                        }

                        @Override
                        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                            super.onPageStarted(view, url, favicon);
                            handleClassUrlChange(url);
                        }
                    });
                } catch (Throwable ignored) {}

                webView.addJavascriptInterface(new AndroidAudioBridge(), "AndroidAudio");
                webView.addJavascriptInterface(new AndroidScreenShareBridge(), "AndroidScreenShare");
                webView.addJavascriptInterface(new PlatformNativeBridge(), "PlatformNative");
                
                webView.setDownloadListener(new DownloadListener() {
                    @Override
                    public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                        try {
                            if (url != null && url.startsWith("data:")) {
                                int commaIndex = url.indexOf(",");
                                if (commaIndex != -1) {
                                    String header = url.substring(0, commaIndex);
                                    String data = url.substring(commaIndex + 1);
                                    byte[] fileBytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT);
                                    File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                                    if (!downloadsDir.exists()) downloadsDir.mkdirs();
                                    String ext = ".bin";
                                    if (header.contains("pdf")) ext = ".pdf";
                                    else if (header.contains("csv")) ext = ".csv";
                                    else if (header.contains("png")) ext = ".png";
                                    else if (header.contains("jpeg") || header.contains("jpg")) ext = ".jpg";
                                    else if (header.contains("audio") || header.contains("webm")) ext = ".webm";
                                    String fileName = "download_" + System.currentTimeMillis() + ext;
                                    File targetFile = new File(downloadsDir, fileName);
                                    FileOutputStream fos = new FileOutputStream(targetFile);
                                    fos.write(fileBytes);
                                    fos.flush();
                                    fos.close();
                                    Intent scanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                                    scanIntent.setData(Uri.fromFile(targetFile));
                                    sendBroadcast(scanIntent);
                                    Toast.makeText(MainActivity.this, "📥 تم تنزيل وحفظ الملف في التنزيلات: " + fileName, Toast.LENGTH_LONG).show();
                                    return;
                                }
                            }
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setData(Uri.parse(url));
                            startActivity(i);
                        } catch (Exception ignored) {}
                    }
                });
            }
            
            // Check cold-launch deep link (elgonady://)
            try {
                Intent initialIntent = getIntent();
                if (initialIntent != null && initialIntent.getData() != null) {
                    final String initialUri = initialIntent.getData().toString();
                    if (initialUri.startsWith("elgonady://")) {
                        new Handler().postDelayed(new Runnable() {
                            @Override public void run() { dispatchDeepLink(initialUri); }
                        }, 1200);
                        new Handler().postDelayed(new Runnable() {
                            @Override public void run() { dispatchDeepLink(initialUri); }
                        }, 5000);
                    }
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Bridges init error", e);
        }
    }

    /** بيمرّر رابط elgonady:// للصفحة. بيتنادى من onNewIntent ومن أول تشغيل كمان. */
    private void dispatchDeepLink(final String uriString) {
        if (uriString == null || !uriString.startsWith("elgonady://")) return;
        final WebView webView = this.bridge != null ? this.bridge.getWebView() : null;
        if (webView == null) return;
        webView.post(new Runnable() {
            @Override
            public void run() {
                try {
                    String quoted = org.json.JSONObject.quote(uriString);
                    webView.evaluateJavascript("if (typeof window.__handleDeepLink === 'function') { window.__handleDeepLink(" + quoted + "); }", null);
                } catch (Throwable ignored) {}
            }
        });
    }

    @Override
    public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getData() != null) {
            dispatchDeepLink(intent.getData().toString());
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        try { android.webkit.CookieManager.getInstance().flush(); } catch (Throwable ignored) {}
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1002) {
            final WebView webView = this.bridge.getWebView();
            if (resultCode == RESULT_OK && data != null) {
                try {
                    ScreenCaptureService.sMediaProjectionData = data;
                    ScreenCaptureService.sMediaProjectionResultCode = resultCode;
                    Intent serviceIntent = new Intent(this, ScreenCaptureService.class);
                    serviceIntent.putExtra("resultCode", resultCode);
                    serviceIntent.putExtra("data", data);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(serviceIntent);
                    } else {
                        startService(serviceIntent);
                    }
                    if (webView != null) {
                        webView.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                webView.evaluateJavascript("if (typeof window.__onAndroidScreenShareStarted === 'function') window.__onAndroidScreenShareStarted();", null);
                            }
                        }, 1000);
                    }
                } catch (Throwable e) {
                    android.util.Log.e("MainActivity", "Failed to start ScreenCaptureService: " + e.getMessage(), e);
                    if (webView != null) {
                        webView.evaluateJavascript("if (typeof window.__onAndroidScreenShareFailed === 'function') window.__onAndroidScreenShareFailed('SERVICE_ERROR');", null);
                    }
                }
            } else {
                if (webView != null) {
                    webView.evaluateJavascript("if (typeof window.__onAndroidScreenShareFailed === 'function') window.__onAndroidScreenShareFailed('CANCELED');", null);
                }
            }
        }
    }
    // ═══════════════════════════════════════════════════════════════════
    // Elgonady platform native layer: WebView permissions, notifications,
    // calm in-app update check. Added on top of the existing bridges.
    // ═══════════════════════════════════════════════════════════════════

    private static final int REQ_WEBVIEW_PERMISSIONS = 2101;
    private static final int REQ_NOTIFICATION_PERMISSION = 2102;
    private android.webkit.PermissionRequest pendingWebViewPermission = null;

    public static final String REMINDER_CHANNEL_ID = "elgonady_reminders";
    public static final String UPDATE_CHANNEL_ID = "elgonady_updates";
    public static final String ALERTS_CHANNEL_ID = "elgonady_alerts";
    public static final String UPDATE_MANIFEST_URL = "https://elgonady.com/downloads/platform-version.json";
    public static final String UPDATE_FALLBACK_APK = "https://elgonady.com/downloads/elgonady-platform.apk";
    private static final String UPDATE_PREFS = "elgonady_update_state";

    private boolean updateCheckRunning = false;
    private long lastUpdateDownloadId = -1L;

    // ── Mic / camera: ask Android first, then answer the page ──────────
    private void handleWebViewPermissionRequest(final android.webkit.PermissionRequest request) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                request.grant(request.getResources());
                return;
            }
            java.util.List<String> needed = new java.util.ArrayList<>();
            for (String resource : request.getResources()) {
                if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                        && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(Manifest.permission.RECORD_AUDIO);
                }
                if (android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                        && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(Manifest.permission.CAMERA);
                }
            }
            if (needed.isEmpty()) {
                request.grant(request.getResources());
                return;
            }
            if (pendingWebViewPermission != null) {
                try { pendingWebViewPermission.deny(); } catch (Throwable ignored) {}
                pendingWebViewPermission = null;
            }
            pendingWebViewPermission = request;
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), REQ_WEBVIEW_PERMISSIONS);
        } catch (Throwable t) {
            try { request.deny(); } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQ_WEBVIEW_PERMISSIONS) {
            final android.webkit.PermissionRequest request = pendingWebViewPermission;
            pendingWebViewPermission = null;
            if (request != null) {
                try {
                    boolean allGranted = true;
                    for (String resource : request.getResources()) {
                        if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                                && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            allGranted = false;
                        }
                        if (android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                                && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                            allGranted = false;
                        }
                    }
                    if (allGranted) {
                        request.grant(request.getResources());
                    } else {
                        request.deny();
                    }
                } catch (Throwable ignored) {}
            }
        }

        try {
            org.json.JSONObject result = new org.json.JSONObject();
            for (int i = 0; i < permissions.length; i++) {
                boolean granted = i < grantResults.length && grantResults[i] == PackageManager.PERMISSION_GRANTED;
                result.put(permissions[i], granted);
            }
            final String payload = result.toString();
            final WebView webView = this.bridge != null ? this.bridge.getWebView() : null;
            if (webView != null) {
                webView.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            webView.evaluateJavascript("if (typeof window.__onNativePermissionResult === 'function') window.__onNativePermissionResult(" + payload + ");", null);
                            webView.evaluateJavascript("if (typeof window.__elgonadyPermissionUpdate === 'function') window.__elgonadyPermissionUpdate(" + payload + ");", null);
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    // ── Notification channels (so the app shows up in system settings) ─
    public void ensureNotificationChannels() {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel reminders = new NotificationChannel(
                REMINDER_CHANNEL_ID, "تنبيهات الحصص والواجبات", NotificationManager.IMPORTANCE_DEFAULT);
            reminders.setDescription("تنبيهات الحصص المباشرة والواجبات");
            nm.createNotificationChannel(reminders);
            NotificationChannel updates = new NotificationChannel(
                UPDATE_CHANNEL_ID, "تحديثات التطبيق", NotificationManager.IMPORTANCE_LOW);
            updates.setDescription("رسالة واحدة عند توفر نسخة أحدث");
            updates.setShowBadge(false);
            updates.setSound(null, null);
            nm.createNotificationChannel(updates);
            NotificationChannel alerts = new NotificationChannel(
                ALERTS_CHANNEL_ID, "إشعارات المنصة", NotificationManager.IMPORTANCE_DEFAULT);
            alerts.setDescription("إشعارات الدروس والرسائل داخل المنصة");
            nm.createNotificationChannel(alerts);
        } catch (Throwable ignored) {}
    }

    public void postPlatformNotification(final String title, final String body, final String tag) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent openIntent = new Intent(this, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent contentIntent = PendingIntent.getActivity(this, 0, openIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                    : PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, ALERTS_CHANNEL_ID)
                : new Notification.Builder(this);
            String safeTitle = (title != null && !title.isEmpty()) ? title : "منصة الجنيدي";
            String safeBody = body != null ? body : "";
            builder.setContentTitle(safeTitle)
                   .setContentText(safeBody)
                   .setSmallIcon(R.mipmap.ic_launcher)
                   .setAutoCancel(true)
                   .setContentIntent(contentIntent);
            builder.setStyle(new Notification.BigTextStyle().bigText(safeBody));
            int notificationId = (tag != null && !tag.isEmpty()) ? tag.hashCode() : (int) (System.currentTimeMillis() % 100000);
            nm.notify(notificationId, builder.build());
        } catch (Throwable ignored) {}
    }

    // The platform site calls the standard Notification API. A WebView has
    // none, so map it onto real system notifications.
    private void installNotificationPolyfill(final WebView webView) {
        if (webView == null) return;
        final String js =
            "(function(){try{" +
            "if (window.__elgonadyNotifyReady) return;" +
            "if (typeof window.PlatformNative === 'undefined') return;" +
            "window.__elgonadyNotifyReady = true;" +
            "if (window.Notification) return;" +
            "var P = window.PlatformNative;" +
            "function N(title, options){" +
            "  options = options || {};" +
            "  try { P.notify(String(title == null ? '' : title), String(options.body == null ? '' : options.body), String(options.tag == null ? '' : options.tag)); } catch (e) {}" +
            "  this.title = title; this.body = options.body || ''; this.tag = options.tag || '';" +
            "}" +
            "N.permission = P.notificationPermission();" +
            "N.requestPermission = function(){ try { P.requestNotificationPermission(); } catch (e) {} return Promise.resolve(N.permission); };" +
            "window.Notification = N;" +
            "window.__elgonadyPermissionUpdate = function(map){" +
            "  try { if (map && map['android.permission.POST_NOTIFICATIONS'] !== undefined) { N.permission = map['android.permission.POST_NOTIFICATIONS'] ? 'granted' : 'denied'; } } catch (e) {}" +
            "};" +
            "}catch(e){}})();";
        try { webView.evaluateJavascript(js, null); } catch (Throwable ignored) {}
    }

    // ── Version info ──────────────────────────────────────────────────
    public int getInstalledVersionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    public String getInstalledVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    // ── Calm update check ─────────────────────────────────────────────
    public void checkForAppUpdate(final boolean manual) {
        if (updateCheckRunning) return;
        updateCheckRunning = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final android.content.SharedPreferences prefs = getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE);
                    long lastCheck = prefs.getLong("last_check", 0L);
                    if (!manual && System.currentTimeMillis() - lastCheck < 86400000L) {
                        updateCheckRunning = false;
                        return;
                    }
                    prefs.edit().putLong("last_check", System.currentTimeMillis()).apply();

                    java.net.HttpURLConnection connection =
                        (java.net.HttpURLConnection) new java.net.URL(UPDATE_MANIFEST_URL + "?t=" + System.currentTimeMillis()).openConnection();
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(8000);
                    connection.setRequestProperty("Cache-Control", "no-cache");
                    connection.setRequestProperty("User-Agent", "ElgonadyPlatform/" + getInstalledVersionName());
                    if (connection.getResponseCode() != 200) {
                        connection.disconnect();
                        updateCheckRunning = false;
                        return;
                    }
                    java.io.InputStream stream = connection.getInputStream();
                    java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[4096];
                    int read;
                    while ((read = stream.read(chunk)) > 0 && buffer.size() < 262144) {
                        buffer.write(chunk, 0, read);
                    }
                    stream.close();
                    connection.disconnect();

                    JSONObject root = new JSONObject(buffer.toString("UTF-8"));
                    JSONObject android = root.optJSONObject("android");
                    if (android == null) {
                        updateCheckRunning = false;
                        return;
                    }
                    final int latestCode = android.optInt("versionCode", 0);
                    final String latestName = android.optString("versionName", "");
                    final String downloadUrl = android.optString("url", UPDATE_FALLBACK_APK);
                    final String downloadSha = normalizeSha256(android.optString("sha256", ""));
                    if (latestCode <= getInstalledVersionCode()) {
                        updateCheckRunning = false;
                        return;
                    }
                    if (!manual && prefs.getInt("dismissed_code", 0) >= latestCode) {
                        updateCheckRunning = false;
                        return;
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showUpdateCard(latestCode, latestName, downloadUrl, downloadSha);
                        }
                    });
                } catch (Throwable t) {
                    android.util.Log.w("UpdateCheck", "silent failure: " + t.getMessage());
                }
                updateCheckRunning = false;
            }
        }).start();
    }

    public void showUpdateCard(final int latestCode, final String latestName, final String downloadUrl, final String downloadSha) {
        try {
            if (isFinishing()) return;
            if (Build.VERSION.SDK_INT >= 17 && isDestroyed()) return;
            androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
            builder.setTitle("فيه نسخة أحدث");
            builder.setMessage("نسخة جديدة من منصة الجنيدي جاهزة. التحديث مش هيمسح أي حاجة عندك.");
            // مفيش بصمة في ملف الإصدارات = مفيش تثبيت تلقائي، بنفتح صفحة التحميل بس
            builder.setPositiveButton(downloadSha == null ? "فتح صفحة التحميل" : "تحديث", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface dialog, int which) {
                    if (downloadSha == null) {
                        openDownloadPage();
                    } else {
                        downloadAndInstallUpdate(downloadUrl, latestName, latestCode, downloadSha);
                    }
                }
            });
            builder.setNegativeButton("لاحقاً", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface dialog, int which) {
                    try {
                        getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).edit().putInt("dismissed_code", latestCode).apply();
                    } catch (Throwable ignored) {}
                }
            });
            androidx.appcompat.app.AlertDialog dialog = builder.create();
            dialog.setCanceledOnTouchOutside(true);
            dialog.show();
            try {
                dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setTextColor(Color.parseColor("#4C6B2F"));
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            android.util.Log.w("UpdateCheck", "could not show card: " + t.getMessage());
        }
    }

    public void downloadAndInstallUpdate(final String url, final String versionName, final int latestCode, final String expectedSha) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                try {
                    Intent settings = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                    settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(settings);
                    Toast.makeText(this, "اسمح بتثبيت التطبيقات من المنصة، وبعدها اضغط تحديث تاني.", Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(this, "افتح إعدادات الجهاز واسمح بتثبيت التطبيقات من المنصة.", Toast.LENGTH_LONG).show();
                }
                return;
            }
            android.app.DownloadManager manager = (android.app.DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager == null) return;
            android.app.DownloadManager.Request request = new android.app.DownloadManager.Request(Uri.parse(url));
            String safeName = (versionName != null && !versionName.isEmpty()) ? versionName : "جديدة";
            request.setTitle("منصة الجنيدي " + safeName);
            request.setDescription("تحميل النسخة الجديدة");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "elgonady-platform.apk");
            lastUpdateDownloadId = manager.enqueue(request);
            if (expectedSha != null) {
                getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).edit().putString("sha_" + lastUpdateDownloadId, expectedSha).apply();
            }
            Toast.makeText(this, "بنحمّل النسخة الجديدة. لما تخلص هيطلب منك تثبيتها.", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            try {
                Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_FALLBACK_APK));
                browser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(browser);
            } catch (Throwable ignored) {}
        }
    }

    public void openDownloadedApk(long downloadId) {
        try {
            android.app.DownloadManager manager = (android.app.DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Uri uri = manager != null ? manager.getUriForDownloadedFile(downloadId) : null;
            if (uri == null) return;
            final android.content.SharedPreferences prefs = getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE);
            final String expected = prefs.getString("sha_" + downloadId, null);
            prefs.edit().remove("sha_" + downloadId).apply();
            if (expected != null) {
                final String got = sha256OfDownloaded(manager, downloadId);
                if (got == null || !got.equalsIgnoreCase(expected)) {
                    try { manager.remove(downloadId); } catch (Throwable ignored) {}
                    Toast.makeText(this, "الملف اللي اتحمّل مش سليم — التحديث اتلغى. نزّل النسخة من صفحة التحميل.", Toast.LENGTH_LONG).show();
                    return;
                }
            }
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(install);
        } catch (Throwable t) {
            Toast.makeText(this, "الملف اتحمّل. افتحه من مجلد التنزيلات عشان تكمّل التحديث.", Toast.LENGTH_LONG).show();
        }
    }

    /** بياخد "sha256:abc…" أو "abc…" وبيرجع ٦٤ حرف hex صغيرة، أو null لو مش صالحة. */
    private static String normalizeSha256(String value) {
        if (value == null) return null;
        String t = value.trim().toLowerCase(java.util.Locale.US);
        if (t.startsWith("sha256:")) t = t.substring(7);
        return t.matches("[0-9a-f]{64}") ? t : null;
    }

    /** بصمة الملف اللي اتحمّل فعلاً — بنقارنها بالبصمة اللي في ملف الإصدارات قبل ما نفتح المثبت. */
    private String sha256OfDownloaded(android.app.DownloadManager manager, long downloadId) {
        java.io.InputStream in = null;
        try {
            Uri uri = manager.getUriForDownloadedFile(downloadId);
            if (uri == null) return null;
            in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) md.update(buffer, 0, read);
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format(java.util.Locale.US, "%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }

    /** صفحة التحميل الرسمية — البديل الآمن لو مفيش بصمة نقدر نتأكد منها. */
    private void openDownloadPage() {
        try {
            Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_FALLBACK_APK));
            browser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(browser);
        } catch (Throwable ignored) {}
    }

    // ===== وضع صوت الحصة: فوكس الصوت + أزرار الصوت + الشاشة تفضل صاحية =====
    private boolean classAudioMode = false;
    private Object classAudioFocusRequest = null;
    private android.media.AudioManager.OnAudioFocusChangeListener classAudioFocusListener = null;

    private android.media.AudioManager classAudioManagerRef() {
        try { return (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE); } catch (Throwable t) { return null; }
    }

    private void pauseClassMediaForFocus() {
        try {
            final WebView wv = MainActivity.this.bridge != null ? MainActivity.this.bridge.getWebView() : null;
            if (wv == null) return;
            wv.evaluateJavascript("(function(){try{window.__elgFocusPaused=[];var list=document.querySelectorAll('audio,video');for(var i=0;i<list.length;i++){var m=list[i];if(!m.paused){m.pause();window.__elgFocusPaused.push(m);}}}catch(e){}})();", null);
        } catch (Throwable ignored) {}
    }

    private void resumeClassMediaAfterFocus() {
        try {
            final WebView wv = MainActivity.this.bridge != null ? MainActivity.this.bridge.getWebView() : null;
            if (wv == null) return;
            wv.evaluateJavascript("(function(){try{var list=window.__elgFocusPaused||[];for(var i=0;i<list.length;i++){try{list[i].play().catch(function(){})}catch(e){}}window.__elgFocusPaused=[];}catch(e){}})();", null);
        } catch (Throwable ignored) {}
    }

    private void requestClassAudioFocus() {
        try {
            final android.media.AudioManager am = classAudioManagerRef();
            if (am == null || classAudioFocusListener != null) return;
            classAudioFocusListener = new android.media.AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(final int change) {
                    android.util.Log.i("ClassAudio", "focus change: " + change);
                    if (change == android.media.AudioManager.AUDIOFOCUS_LOSS
                            || change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                            || change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        pauseClassMediaForFocus();
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_GAIN) {
                        resumeClassMediaAfterFocus();
                    }
                }
            };
            int result;
            if (Build.VERSION.SDK_INT >= 26) {
                android.media.AudioAttributes attrs = new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();
                android.media.AudioFocusRequest request = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(false)
                        .setOnAudioFocusChangeListener(classAudioFocusListener)
                        .build();
                classAudioFocusRequest = request;
                result = am.requestAudioFocus(request);
            } else {
                result = am.requestAudioFocus(classAudioFocusListener, android.media.AudioManager.STREAM_VOICE_CALL, android.media.AudioManager.AUDIOFOCUS_GAIN);
            }
            android.util.Log.i("ClassAudio", "requestAudioFocus result=" + result);
        } catch (Throwable t) {
            android.util.Log.e("ClassAudio", "requestClassAudioFocus error: " + t.getMessage());
        }
    }

    private void abandonClassAudioFocus() {
        try {
            final android.media.AudioManager am = classAudioManagerRef();
            if (am != null) {
                if (Build.VERSION.SDK_INT >= 26 && classAudioFocusRequest instanceof android.media.AudioFocusRequest) {
                    am.abandonAudioFocusRequest((android.media.AudioFocusRequest) classAudioFocusRequest);
                } else if (classAudioFocusListener != null) {
                    am.abandonAudioFocus(classAudioFocusListener);
                }
            }
        } catch (Throwable ignored) {}
        classAudioFocusRequest = null;
        classAudioFocusListener = null;
    }

    /** هل الرابط ده لسه جوه غرفة حصة؟ */
    private boolean isLiveRoomUrl(String url) {
        try {
            String u = url != null ? url : "";
            int q = u.indexOf('?');
            if (q >= 0) u = u.substring(0, q);
            int h = u.indexOf('#');
            if (h >= 0) u = u.substring(0, h);
            return u.contains("/virtual-classroom") || u.contains("/live") || u.contains("/admin-live-ar");
        } catch (Throwable t) {
            return false;
        }
    }

    /** الخروج من الغرفة بزر الخروج بيفضل في نفس الـActivity، فالرابط هو الإشارة. */
    private void handleClassUrlChange(final String url) {
        try {
            if (!classAudioMode) return;
            if (isLiveRoomUrl(url)) return;
            exitClassAudioMode("left_room");
        } catch (Throwable ignored) {}
    }

    /** بيدخل وضع الحصة: فوكس الصوت + أزرار الصوت للحصة + الشاشة تفضل صاحية + السماعة قبل ما الصوت يبدأ. */
    public void enterClassAudioMode(final String reason) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (classAudioManagerRef() == null) return;
                    if (!classAudioMode) {
                        classAudioMode = true;
                        requestClassAudioFocus();
                    }
                    setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
                    try { getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); } catch (Throwable ignored) {}
                    autoRouteAudio("class_enter:" + reason);
                    final Handler h = new Handler();
                    h.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (!classAudioMode) return;
                            final android.media.AudioManager am = classAudioManagerRef();
                            if (am == null) return;
                            try {
                                if (am.getMode() != android.media.AudioManager.MODE_IN_COMMUNICATION) {
                                    am.setMode(android.media.AudioManager.MODE_IN_COMMUNICATION);
                                }
                                boolean external = isBluetoothAudioAvailable() || isUsbAudioConnected();
                                if (!external && !am.isSpeakerphoneOn()) am.setSpeakerphoneOn(true);
                            } catch (Throwable ignored) {}
                        }
                    }, 700);
                } catch (Throwable t) {
                    android.util.Log.e("ClassAudio", "enterClassAudioMode error: " + t.getMessage());
                }
            }
        });
    }

    /** بيخرج من وضع الحصة: يسيّب فوكس الصوت ويرجّع أزرار الصوت والشاشة زي الأول. */
    public void exitClassAudioMode(final String reason) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    classAudioMode = false;
                    abandonClassAudioFocus();
                    try { setVolumeControlStream(android.media.AudioManager.USE_DEFAULT_STREAM_TYPE); } catch (Throwable ignored) {}
                    try { getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); } catch (Throwable ignored) {}
                    final android.media.AudioManager am = classAudioManagerRef();
                    if (am != null) {
                        try { am.setMode(android.media.AudioManager.MODE_NORMAL); } catch (Throwable ignored) {}
                        try { am.setSpeakerphoneOn(false); } catch (Throwable ignored) {}
                    }
                    android.util.Log.i("ClassAudio", "exitClassAudioMode: " + reason);
                } catch (Throwable ignored) {}
            }
        });
    }

    // ── JS bridge for the web side (optional, safe to ignore) ──────────
    public class PlatformNativeBridge {
        @JavascriptInterface
        public String getVersion() {
            return getInstalledVersionName();
        }

        @JavascriptInterface
        public int getVersionCode() {
            return getInstalledVersionCode();
        }

        @JavascriptInterface
        public String notificationPermission() {
            try {
                if (Build.VERSION.SDK_INT < 33) return "granted";
                return ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    ? "granted" : "default";
            } catch (Throwable t) {
                return "granted";
            }
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= 33
                                && ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            ActivityCompat.requestPermissions(MainActivity.this,
                                new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATION_PERMISSION);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        }

        @JavascriptInterface
        public void notify(final String title, final String body, final String tag) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    postPlatformNotification(title, body, tag);
                }
            });
        }

        @JavascriptInterface
        public void checkForUpdate() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    checkForAppUpdate(true);
                }
            });
        }
    }
`;

    javaContent = javaContent.replace('import com.getcapacitor.BridgeActivity;', 'import com.getcapacitor.BridgeActivity;\n' + imports);
    javaContent = javaContent.replace(/public class MainActivity extends BridgeActivity\s*\{[\s\S]*$/, 'public class MainActivity extends BridgeActivity {\n' + overrideMethod + '\n}');
    fs.writeFileSync(mainActivityPath, javaContent);
    console.log('Successfully patched MainActivity.java with AndroidScreenShare bridge.');
} else {
    console.warn('MainActivity.java not found yet.');
}

// 4. Patch android/app/build.gradle for persistent signing keystore & incremental version
const buildGradlePath = path.join(__dirname, '..', 'android', 'app', 'build.gradle');
if (fs.existsSync(buildGradlePath)) {
    let gradle = fs.readFileSync(buildGradlePath, 'utf8');

    const runNumber = process.env.GITHUB_RUN_NUMBER || '40';
    const versionCode = 2000 + parseInt(runNumber);
    const versionName = '1.2.' + runNumber;

    // Increment version code & version name
    gradle = gradle.replace(/versionCode\s+\d+/, `versionCode ${versionCode}`);
    gradle = gradle.replace(/versionName\s+["'][^"']+["']/, `versionName "${versionName}"`);

    // Add persistent release signing config from secure environment secrets (Zero Plaintext Passwords)
    const isCI = process.env.GITHUB_ACTIONS === 'true' || process.env.CI === 'true';
    const storeFileStr = process.env.KEYSTORE_FILE || '../../signing/elgonady-app.keystore';
    const storePassStr = process.env.KEYSTORE_PASSWORD;
    const keyAliasStr = process.env.KEY_ALIAS || 'elgonadykey';
    const keyPassStr = process.env.KEY_PASSWORD;

    if (isCI && (!storePassStr || !keyPassStr)) {
        console.error('❌ خطأ أمني: متغيرات التوقيع KEYSTORE_PASSWORD أو KEY_PASSWORD غير متوفرة في بيئة البناء الآلي. تم إيقاف البناء بأمان لمنع توليد حزم غير موثقة.');
        process.exit(1);
    }

    if (storePassStr && keyPassStr) {
        const signingConfigsBlock = `    signingConfigs {
        release {
            storeFile file('${storeFileStr}')
            storePassword '${storePassStr}'
            keyAlias '${keyAliasStr}'
            keyPassword '${keyPassStr}'
            v1SigningEnabled true
            v2SigningEnabled true
        }
    }
`;

        // Insert the signingConfigs block once, right before buildTypes.
        if (!/signingConfigs\s*\{/.test(gradle)) {
            gradle = gradle.replace(/(\n\s*buildTypes\s*\{)/, '\n' + signingConfigsBlock + '$1');
        }

        // Rewrite the whole buildTypes block so it stays balanced whatever the
        // Capacitor template looks like (brace-matched, not a partial replace).
        const btIndex = gradle.search(/\n\s*buildTypes\s*\{/);
        if (btIndex !== -1) {
            const openBrace = gradle.indexOf('{', btIndex);
            let depth = 0;
            let closeBrace = -1;
            for (let i = openBrace; i < gradle.length; i++) {
                if (gradle[i] === '{') depth++;
                else if (gradle[i] === '}') { depth--; if (depth === 0) { closeBrace = i; break; } }
            }
            if (closeBrace !== -1) {
                const newBuildTypes = `    buildTypes {
        debug {
            signingConfig signingConfigs.release
        }
        release {
            signingConfig signingConfigs.release
            minifyEnabled false
            shrinkResources false
            proguardFiles getDefaultProguardFile('proguard-android.txt'), 'proguard-rules.pro'
        }
    }`;
                gradle = gradle.slice(0, btIndex + 1) + newBuildTypes + gradle.slice(closeBrace + 1);
            } else {
                console.warn('buildTypes block could not be closed; leaving build.gradle untouched.');
            }
        }
    }

    fs.writeFileSync(buildGradlePath, gradle, 'utf8');
    console.log(`Successfully patched build.gradle: versionCode=${versionCode}, versionName=${versionName}, persistent signing enabled.`);
} else {
    console.warn('build.gradle not found yet.');
}

// 5. Generate high-DPI crisp icons using scripts/generate-android-icons.py
const generateIconsScript = path.join(__dirname, 'generate-android-icons.py');
try {
    const { execSync } = require('child_process');
    execSync(`python3 "${generateIconsScript}" || python "${generateIconsScript}"`, { stdio: 'inherit' });
    console.log('Successfully generated crisp high-DPI Android icons.');
} catch (e) {
    console.warn('Icon generator notice:', e.message);
}
