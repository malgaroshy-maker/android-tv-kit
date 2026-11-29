package io.github.virresh.matvt;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Long-running touch injector, started once via ADB shell:
 *   CLASSPATH=<apk> app_process / io.github.virresh.matvt.InjectServer
 * Runs as the shell user (allowed to inject input). Reads commands from stdin:
 *   tap X Y
 *   swipe X1 Y1 X2 Y2 DURATION_MS
 * Avoids the ~1s JVM start-up of "input tap" for every click.
 */
public class InjectServer {
    private static Object inputManager;
    private static Method injectMethod;

    public static void main(String[] args) throws Exception {
        Class<?> im = Class.forName("android.hardware.input.InputManager");
        inputManager = im.getDeclaredMethod("getInstance").invoke(null);
        injectMethod = im.getMethod("injectInputEvent", android.view.InputEvent.class, int.class);
        System.out.println("READY");
        System.out.flush();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while ((line = in.readLine()) != null) {
            try {
                String[] p = line.trim().split("\\s+");
                if (p[0].equals("tap")) {
                    tap(Float.parseFloat(p[1]), Float.parseFloat(p[2]));
                } else if (p[0].equals("swipe")) {
                    swipe(Float.parseFloat(p[1]), Float.parseFloat(p[2]),
                          Float.parseFloat(p[3]), Float.parseFloat(p[4]), Integer.parseInt(p[5]));
                } else if (p[0].equals("quit")) {
                    break;
                }
            } catch (Throwable t) {
                System.out.println("ERR " + t);
                System.out.flush();
            }
        }
    }

    private static void inject(long down, int action, float x, float y) throws Exception {
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        injectMethod.invoke(inputManager, e, 0); // 0 = INJECT_INPUT_EVENT_MODE_ASYNC
        e.recycle();
    }

    private static void tap(float x, float y) throws Exception {
        long down = SystemClock.uptimeMillis();
        inject(down, MotionEvent.ACTION_DOWN, x, y);
        Thread.sleep(30);
        inject(down, MotionEvent.ACTION_UP, x, y);
    }

    private static void swipe(float x1, float y1, float x2, float y2, int duration) throws Exception {
        long down = SystemClock.uptimeMillis();
        inject(down, MotionEvent.ACTION_DOWN, x1, y1);
        int steps = Math.max(5, duration / 15);
        for (int i = 1; i <= steps; i++) {
            float f = (float) i / steps;
            inject(down, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f);
            Thread.sleep(Math.max(1, duration / steps));
        }
        inject(down, MotionEvent.ACTION_UP, x2, y2);
    }
}
