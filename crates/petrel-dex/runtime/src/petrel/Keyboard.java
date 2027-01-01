// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/** PetrelOS's keyboard, and the view that it writes into. */
public final class Keyboard {
    private Keyboard() {}

    private static View view;
    private static InputConnection line;
    static EditorInfo info = new EditorInfo();
    private static boolean shown;

    /** The way to the text of a view, or null if it has none. */
    static InputConnection line(View to) {
        if (to != view || line == null) start(to);
        return line;
    }

    private static void start(View to) {
        view = to;
        info = new EditorInfo();
        line = to == null || !to.onCheckIsTextEditor() ? null : to.onCreateInputConnection(info);
    }

    public static void restart(View to) { if (to == view) start(to); }
    public static boolean isActive(View to) { return view == to && line != null; }
    public static boolean isActive() { return line != null; }
    public static void toggle() { if (shown) hide(); else if (Screen.front() != null) show(Screen.front().view.findFocus()); }
    public static boolean isShown() { return shown; }

    public static boolean show(View to) {
        if (to == null || !to.onCheckIsTextEditor()) return false;
        start(to);
        set(line != null);
        return line != null;
    }

    public static boolean hide() {
        boolean was = shown;
        set(false);
        return was;
    }

    private static void set(boolean on) {
        if (shown == on) return;
        shown = on;
        Host.keyboard(on);
    }

    /** Another view has the focus. The keyboard only stays for one that can be written into. */
    static void moved(View to) {
        if (to == view && line != null) return;
        start(to);
        if (line == null) set(false);
    }
}
