// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.display;

import android.content.Context;
import android.os.Handler;
import android.view.Display;

public final class DisplayManager {
    public static final String DISPLAY_CATEGORY_PRESENTATION = "android.hardware.display.category.PRESENTATION";
    public interface DisplayListener {
        void onDisplayAdded(int id);
        void onDisplayRemoved(int id);
        void onDisplayChanged(int id);
    }

    private final Context context;
    DisplayManager(Context context) { this.context = context; }
    private Display only() { return petrel.Screen.manager(context).getDefaultDisplay(); }
    public Display getDisplay(int id) { return id == Display.DEFAULT_DISPLAY ? only() : null; }
    public Display[] getDisplays() { return new Display[] {only()}; }
    public Display[] getDisplays(String category) { return category == null ? getDisplays() : new Display[0]; }
    public void registerDisplayListener(DisplayListener one, Handler handler) {}
    public void unregisterDisplayListener(DisplayListener one) {}
}
