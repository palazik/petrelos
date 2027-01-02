// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;


import android.graphics.RectF;

/** What a keyboard for a pen saw somebody draw over a text. No keyboard here does so yet; these only carry it. */
public abstract class HandwritingGesture {
    public static final int GRANULARITY_WORD = 1, GRANULARITY_CHARACTER = 2, GESTURE_TYPE_NONE = 0, GESTURE_TYPE_SELECT = 1,
        GESTURE_TYPE_INSERT = 2, GESTURE_TYPE_DELETE = 4, GESTURE_TYPE_REMOVE_SPACE = 8, GESTURE_TYPE_JOIN_OR_SPLIT = 16,
        GESTURE_TYPE_SELECT_RANGE = 32, GESTURE_TYPE_DELETE_RANGE = 64, GESTURE_TYPE_INSERT_MODE = 128;
    private final int type;
    private final String text;
    HandwritingGesture(int type, String text) { this.type = type; this.text = text; }
    public final int getGestureType() { return type; }
    public final String getFallbackText() { return text; }
    /** What it is about, for comparing and for a parcel. */
    abstract Object[] parts();
    public final boolean equals(Object other) { return other != null && other.getClass() == getClass() && java.util.Arrays.equals(((HandwritingGesture) other).parts(), parts()); }
    public final int hashCode() { return java.util.Arrays.hashCode(parts()); }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { for (Object one : parts()) out.writeValue(one); }
    static int grain(int grain, String what) { if (grain <= 0) throw new IllegalArgumentException(what + " granularity must be set."); return grain; }
    static RectF area(RectF area, String what) { if (area == null || area.isEmpty()) throw new IllegalArgumentException(what + " area must be set."); return area; }
    static <T> T need(T value, String why) { if (value == null) throw new IllegalArgumentException(why); return value; }
}
