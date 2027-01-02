// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Only somebody who looks for a fault reads what an app writes here. */
public final class Log {
    public static final int VERBOSE = 2, DEBUG = 3, INFO = 4, WARN = 5, ERROR = 6, ASSERT = 7;

    private Log() {}

    public static int v(String tag, String text) { return println(VERBOSE, tag, text); }
    public static int v(String tag, String text, Throwable error) { return say(VERBOSE, tag, text, error); }
    public static int d(String tag, String text) { return println(DEBUG, tag, text); }
    public static int d(String tag, String text, Throwable error) { return say(DEBUG, tag, text, error); }
    public static int i(String tag, String text) { return println(INFO, tag, text); }
    public static int i(String tag, String text, Throwable error) { return say(INFO, tag, text, error); }
    public static int w(String tag, String text) { return println(WARN, tag, text); }
    public static int w(String tag, Throwable error) { return say(WARN, tag, "", error); }
    public static int w(String tag, String text, Throwable error) { return say(WARN, tag, text, error); }
    public static int e(String tag, String text) { return println(ERROR, tag, text); }
    public static int e(String tag, String text, Throwable error) { return say(ERROR, tag, text, error); }
    public static int wtf(String tag, String text) { return println(ASSERT, tag, text); }
    public static int wtf(String tag, Throwable error) { return say(ASSERT, tag, "", error); }
    public static int wtf(String tag, String text, Throwable error) { return say(ASSERT, tag, text, error); }

    public static int println(int priority, String tag, String text) {
        petrel.Host.log(priority, tag, text);
        return 0;
    }

    private static int say(int priority, String tag, String text, Throwable error) {
        petrel.Host.log(priority, tag, error == null ? text : text + "\n" + error);
        return 0;
    }

    public static boolean isLoggable(String tag, int level) { return level >= INFO; }

    public static String getStackTraceString(Throwable error) {
        if (error == null) return "";
        java.io.StringWriter out = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(out));
        return out.toString();
    }
}
