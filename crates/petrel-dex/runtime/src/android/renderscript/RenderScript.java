// SPDX-License-Identifier: GPL-3.0-or-later
package android.renderscript;

import android.content.Context;

/** Only what apps use it for most: to blur pictures. */
public class RenderScript {
    public enum ContextType {NORMAL, DEBUG, PROFILE}
    public enum Priority {LOW, NORMAL}

    public static final int CREATE_FLAG_NONE = 0;
    private final Context context;

    private RenderScript(Context context) {
        this.context = context;
    }

    public static RenderScript create(Context context) { return new RenderScript(context); }
    public static RenderScript create(Context context, ContextType type) { return new RenderScript(context); }
    public static RenderScript create(Context context, ContextType type, int flags) { return new RenderScript(context); }
    public static void releaseAllContexts() {}
    public final Context getApplicationContext() { return context; }
    public void setPriority(Priority priority) {}
    public void finish() {}
    public void destroy() {}
}
