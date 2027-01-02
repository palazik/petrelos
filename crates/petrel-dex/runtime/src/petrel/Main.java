// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.os.Looper;
import android.os.MessageQueue;
import android.view.KeyEvent;

/** What the main thread does, from the start of the app to its end. */
public final class Main {
    private Main() {}

    static Thread thread;
    private static final float[] PLACE = new float[2];

    static void loop() {
        thread = Thread.currentThread();
        try {
            Looper.prepareMainLooper();
            if (Host.info(Host.INFO_ICON).equals("1")) {
                icon();
                for (;;) Host.park(-1);
            }
            Object program = program();
            if (program != null) {
                ((Runnable) program).run();
                Host.problem(program.toString());
                // What it drew stays on the screen.
                for (;;) Host.park(-1);
            }
            Activities.start();
        } catch (Throwable error) {
            failed(error, true);
        }
        MessageQueue queue = Looper.myQueue();
        boolean fresh = true;
        long then = -1;
        int done = 0;
        for (;;) {
            try {
                while (event()) fresh = true;
                long now = Host.now();
                // Many small things are done at once, but the screen does not wait for all of them.
                if (now != then) done = 0;
                then = now;
                for (int i = 0; i < 200 && queue.petrelRun(now); i++) {
                    done++;
                    now = Host.now();
                }
                boolean ticks = Host.ticking();
                if (fresh || ticks) {
                    Screen.frame(now);
                    fresh = false;
                }
                if (queue.petrelNext() <= now && !queue.petrelIdle() && done < 5000) continue;
                long next = Math.min(queue.petrelNext(), Screen.next());
                // What always posts itself again waits for the next moment.
                if (next <= now && done >= 5000) next = now + 1;
                Host.park(next == Long.MAX_VALUE ? -1 : Math.max(next, 0));
                if (Host.ticking()) fresh = true;
            } catch (Throwable error) {
                failed(error, Activities.top() == null);
            }
        }
    }

    private static final int ICON = 240;

    /** Draws the icon of the app for the home screen. One that is only a picture stays as it is. */
    private static void icon() {
        AppContext base = new AppContext();
        android.content.pm.ApplicationInfo app = Manifest.get().application;
        base.setTheme(app.theme);
        android.graphics.drawable.Drawable icon = base.getDrawable(app.icon);
        if (icon == null || icon instanceof android.graphics.drawable.BitmapDrawable) return;
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(ICON, ICON, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(out);
        icon.setBounds(0, 0, ICON, ICON);
        boolean whole = icon instanceof android.graphics.drawable.AdaptiveIconDrawable;
        if (whole) ((android.graphics.drawable.AdaptiveIconDrawable) icon).petrelDraw(canvas);
        else icon.draw(canvas);
        Host.icon(out.petrel, whole);
    }

    /** Tests are classes that run, and not activities. */
    private static Object program() throws Exception {
        Class<?> one = Class.forName(Host.info(Host.ACTIVITY));
        return Runnable.class.isAssignableFrom(one) && !android.app.Activity.class.isAssignableFrom(one) ? one.newInstance() : null;
    }

    private static boolean event() {
        int kind = Host.event(PLACE);
        switch (kind) {
            case Host.NONE: return false;
            case Host.DOWN: case Host.UP: case Host.MOVE: case Host.CANCEL: Screen.touch(kind, PLACE[0], PLACE[1]); break;
            case Host.TEXT: Screen.type(Host.typed()); break;
            case Host.BACKSPACE: Screen.key(KeyEvent.KEYCODE_DEL); break;
            case Host.BACK: if (Keyboard.isShown()) Keyboard.hide(); else Screen.key(KeyEvent.KEYCODE_BACK); break;
            case Host.PAUSE: Activities.pause(); break;
            case Host.RESUME: Activities.resume(); break;
            case Host.NOTICE: android.app.NotificationManager.petrelGet().petrelTapped(Host.typed()); break;
            case Host.OPENS: Activities.opens(Host.typed()); break;
            case Host.GIVEN: Activities.given(Host.typed()); break;
            case Host.ONLINE: android.net.ConnectivityManager.petrelChanged(); break;
        }
        return true;
    }

    /** What nobody caught, in any thread. */
    public static void failed(Throwable error, boolean main) {
        Thread.UncaughtExceptionHandler own = Thread.getDefaultUncaughtExceptionHandler();
        StringBuilder out = new StringBuilder(Host.describe(error));
        // The first places are what helps, and a trace that is too deep says the same again and again.
        Throwable first = error;
        for (int i = 0; i < 8 && first.getCause() != null; i++) first = first.getCause();
        StackTraceElement[] trace = first.getStackTrace();
        for (int i = 0; i < trace.length && i < 16; i++) out.append("\n\tat ").append(trace[i]);
        Host.problem(out.toString());
        if (main) Host.finish();
    }
}
