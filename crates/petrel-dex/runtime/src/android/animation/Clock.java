// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.view.Choreographer;
import java.util.ArrayList;

/** Tells all that move in one thread about each new picture. */
final class Clock implements Choreographer.FrameCallback {
    interface Moving {
        void frame(long now);
    }

    private static final ThreadLocal<Clock> ALL = new ThreadLocal<>();

    final ArrayList<Moving> moving = new ArrayList<>();
    private boolean asked, telling;

    static Clock get() {
        Clock out = ALL.get();
        if (out == null) ALL.set(out = new Clock());
        return out;
    }

    void add(Moving one) {
        if (!moving.contains(one)) moving.add(one);
        ask();
    }

    private void ask() {
        if (asked) return;
        asked = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** While they are told, the place only becomes empty. */
    void remove(Moving one) {
        int at = moving.indexOf(one);
        if (at < 0) return;
        if (telling) moving.set(at, null);
        else moving.remove(at);
    }

    public void doFrame(long nanos) {
        asked = false;
        long now = nanos / 1000000;
        telling = true;
        try {
            for (int i = 0, n = moving.size(); i < n; i++) {
                Moving one = moving.get(i);
                if (one != null) one.frame(now);
            }
        } finally {
            telling = false;
            for (int i = moving.size() - 1; i >= 0; i--) if (moving.get(i) == null) moving.remove(i);
            if (!moving.isEmpty()) ask();
        }
    }
}
