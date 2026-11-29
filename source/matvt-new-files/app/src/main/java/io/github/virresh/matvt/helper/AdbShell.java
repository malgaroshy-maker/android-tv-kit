package io.github.virresh.matvt.helper;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import com.tananaev.adblib.AdbBase64;
import com.tananaev.adblib.AdbConnection;
import com.tananaev.adblib.AdbCrypto;
import com.tananaev.adblib.AdbStream;

import java.io.File;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Sends touch input through the TV's own ADB daemon (localhost:5555), because this TV's
 * firmware ignores accessibility-dispatched gestures. A persistent injector process
 * (InjectServer, run via app_process as the shell user) makes taps near-instant.
 * The first connection triggers the system "Allow USB debugging?" prompt once.
 */
public class AdbShell {
    private static final String TAG = "MATVT_ADB";
    private static Handler handler;
    private static AdbCrypto crypto;
    private static AdbConnection connection;
    private static Socket socket;
    private static AdbStream injector;
    private static String apkPath;

    public static synchronized void init(Context ctx) {
        if (handler != null) return;
        apkPath = ctx.getApplicationInfo().sourceDir;
        HandlerThread t = new HandlerThread("LocalAdb");
        t.start();
        handler = new Handler(t.getLooper());
        final Context app = ctx.getApplicationContext();
        handler.post(() -> {
            try {
                AdbBase64 b64 = data -> android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
                File pub = new File(app.getFilesDir(), "adb_pub.bin");
                File priv = new File(app.getFilesDir(), "adb_priv.bin");
                if (pub.exists() && priv.exists()) {
                    crypto = AdbCrypto.loadAdbKeyPair(b64, priv, pub);
                } else {
                    crypto = AdbCrypto.generateAdbKeyPair(b64);
                    crypto.saveAdbKeyPair(priv, pub);
                }
                ensureInjector();
            } catch (Exception e) {
                Log.e(TAG, "ADB init failed", e);
            }
        });
    }

    private static void ensureInjector() throws Exception {
        if (injector != null && !injector.isClosed()) return;
        if (connection == null) {
            socket = new Socket("127.0.0.1", 5555);
            connection = AdbConnection.create(socket, crypto);
            connection.connect();
            Log.i(TAG, "Connected to local adbd");
        }
        injector = connection.open("shell:CLASSPATH=" + apkPath
                + " app_process / io.github.virresh.matvt.InjectServer");
        Log.i(TAG, "Injector started");
    }

    private static void reset() {
        try { if (injector != null) injector.close(); } catch (Exception ignored) {}
        try { if (connection != null) connection.close(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        injector = null;
        connection = null;
        socket = null;
    }

    private static void send(final String line) {
        if (handler == null) return;
        handler.post(() -> {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    ensureInjector();
                    injector.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                    return;
                } catch (Exception e) {
                    Log.e(TAG, "Injector write failed (attempt " + attempt + "): " + line, e);
                    reset();
                }
            }
        });
    }

    public static void tap(int x, int y) {
        send("tap " + x + " " + y);
    }

    public static void swipe(int x1, int y1, int x2, int y2, int durationMs) {
        send("swipe " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + durationMs);
    }
}
