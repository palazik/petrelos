// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** What the machine knows and can do. The Rust side of it is `src/vm/native/host.rs`. */
public final class Host {
    /** What `event` gives. */
    public static final int NONE = 0, DOWN = 1, UP = 2, MOVE = 3, CANCEL = 4, TEXT = 5, BACKSPACE = 6, BACK = 7,
        PAUSE = 8, RESUME = 9, ONLINE = 10, NOTICE = 11, GIVEN = 12, OPENS = 13;
    /** What `info` is asked for. */
    public static final int PACKAGE = 0, LABEL = 1, ACTIVITY = 2;

    private Host() {}

    /** The next thing that happened. A place is in pixels. */
    public static native int event(float[] place);
    public static native String typed();
    /** Waits for something to happen, or for a time. */
    public static native void park(long until);
    public static native void wake();
    /** Whether the time goes on now, and not only something happened. */
    public static native boolean ticking();
    /** Milliseconds since the start, and since 1970. */
    public static native long now();
    public static native long epoch();
    /** How many minutes the clock here is ahead of Greenwich. */
    /** Names of time zones in lines, and the changes of one of them as `java.time.zone.ZoneRules` reads them. */
    public static native String zones();
    public static native String zone(String name);
    public static native int ahead();
    public static native long nanos();

    public static native int width();
    public static native int height();
    /** Gives the app a screen that is wider than high, or back. True if it was not like that before. */
    public static native boolean turn(boolean wide);
    public static native float density();
    public static native boolean dark();

    /** Where a line ends in some letters, or `end`. */
    public static native int line(char[] letters, int from, int end);

    public static native void title(String text);
    public static native void toast(String text);
    /** What the app wants from the phone around it. Whoever runs it decides. */
    public static native void notice(String key, String title, String text, boolean quiet);
    public static native void withdraw(String key);
    public static native void copy(String text);
    /** What is in the clipboard, or null if there is nothing or the app may not know. */
    public static native String paste();
    public static native void browse(String url);
    /** Lets the user choose a file: one of these types, or a place for a new one with this name. */
    public static native void pick(String types, String name);
    /** What a file that was chosen is called, if that is known already. */
    public static native String documentName(long number);
    public static native byte[] documentRead(long number) throws java.io.IOException;
    public static native void documentWrite(long number, byte[] bytes) throws java.io.IOException;
    /** Whether the app wants to go on while nobody sees it. */
    public static native void busy(boolean on);
    public static native void vibrate(long millis);
    public static native void keyboard(boolean on);
    public static native void finish();
    public static native void problem(String text);
    /** Shows the icon of the app to somebody else. */
    public static native void icon(Peer picture, boolean whole);
    public static native void log(int level, String tag, String text);
    public static native String describe(Throwable error);
    /** For `info`: "1" if there is a way to the internet. */
    public static final int INFO_ONLINE = 3, INFO_HAS_CLIP = 4, INFO_OPENS = 5, INFO_SDK = 6, INFO_ICON = 7;
    public static native String info(int what);

    /** Settings: `kind` is -1 for none, 0 for an old number, 1 text, 2 many texts, 3 to 6 typed numbers. */
    public static native String[] prefKeys(String group);
    public static native int prefKind(String group, String key);
    public static native long prefNumber(String group, String key);
    public static native String[] prefTexts(String group, String key);
    public static native boolean setPref(String group, String key, int kind, long number, String[] texts);

    /** Files of the app, by any name. */
    public static native int fileLength(String name);
    public static native int fileRead(String name, long at, byte[] out, int start, int count);
    public static native void fileWrite(String name, long at, byte[] bytes, int start, int count);
    public static native boolean fileCut(String name, long length);
    public static native boolean fileDelete(String name);
    public static native boolean fileRename(String from, String to);
    public static native long fileTime(String name);
    public static native void setFileTime(String name, long time);
    public static native String[] fileNames(String start);

    /** Files inside the APK. */
    public static native byte[] packed(String name);
    public static native String[] packedNames(String start);

    /** Resources. `out` gets kind, data, resource and density. */
    public static native int resourceId(String name);
    public static native String resourceName(int id);
    public static native String resource(int id, int[] out);
    public static native Object[] bag(int id);
    public static native Object[] xml(String path);

    public static native Peer newTheme();
    public static native void applyStyle(Peer theme, int style, boolean force);
    public static native void copyTheme(Peer to, Peer from);
    public static native String themeValue(Peer theme, int attribute, boolean resolve, int[] out);
    public static native String[] styled(Peer theme, int[] own, String[] texts, int style, int attribute, int otherwise,
        int[] wanted, int[] out);
}
