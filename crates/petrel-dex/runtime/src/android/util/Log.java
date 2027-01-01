// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Nobody reads what an app writes here. */
public final class Log {
    public static final int VERBOSE = 2, DEBUG = 3, INFO = 4, WARN = 5, ERROR = 6, ASSERT = 7;

    private Log() {}

    public static int v(String tag, String text) { return 0; }
    public static int v(String tag, String text, Throwable error) { return 0; }
    public static int d(String tag, String text) { return 0; }
    public static int d(String tag, String text, Throwable error) { return 0; }
    public static int i(String tag, String text) { return 0; }
    public static int i(String tag, String text, Throwable error) { return 0; }
    public static int w(String tag, String text) { return 0; }
    public static int w(String tag, String text, Throwable error) { return 0; }
    public static int w(String tag, Throwable error) { return 0; }
    public static int e(String tag, String text) { return 0; }
    public static int e(String tag, String text, Throwable error) { return 0; }
    public static int wtf(String tag, String text) { return 0; }
    public static int wtf(String tag, Throwable error) { return 0; }
    public static int wtf(String tag, String text, Throwable error) { return 0; }
    public static int println(int priority, String tag, String text) { return 0; }
    public static boolean isLoggable(String tag, int level) { return false; }

    public static String getStackTraceString(Throwable error) {
        if (error == null) return "";
        java.io.StringWriter out = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(out));
        return out.toString();
    }
}
