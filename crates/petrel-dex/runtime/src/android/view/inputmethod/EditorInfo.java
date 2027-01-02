// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.os.Bundle;
import android.os.LocaleList;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.InputType;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class EditorInfo implements InputType, Parcelable {
    public static final int IME_MASK_ACTION = 255, IME_ACTION_UNSPECIFIED = 0, IME_ACTION_NONE = 1, IME_ACTION_GO = 2,
        IME_ACTION_SEARCH = 3, IME_ACTION_SEND = 4, IME_ACTION_NEXT = 5, IME_ACTION_DONE = 6, IME_ACTION_PREVIOUS = 7,
        IME_FLAG_NO_PERSONALIZED_LEARNING = 16777216, IME_FLAG_NO_FULLSCREEN = 33554432,
        IME_FLAG_NAVIGATE_PREVIOUS = 67108864, IME_FLAG_NAVIGATE_NEXT = 134217728, IME_FLAG_NO_EXTRACT_UI = 268435456,
        IME_FLAG_NO_ACCESSORY_ACTION = 536870912, IME_FLAG_NO_ENTER_ACTION = 1073741824, IME_FLAG_FORCE_ASCII = -2147483648,
        IME_INTERNAL_FLAG_APP_WINDOW_PORTRAIT = 1, IME_NULL = 0;
    public static final Creator<EditorInfo> CREATOR = new Creator<EditorInfo>() {
        public EditorInfo createFromParcel(Parcel in) { return new EditorInfo(); }
        public EditorInfo[] newArray(int size) { return new EditorInfo[size]; }
    };

    public int inputType, imeOptions, actionId, initialSelStart = -1, initialSelEnd = -1, initialCapsMode, fieldId;
    public String privateImeOptions, packageName, fieldName;
    public CharSequence actionLabel, hintText, label;
    public Bundle extras;
    public LocaleList hintLocales;
    public String[] contentMimeTypes;
    private CharSequence around;
    private int from;
    private boolean pen;
    private Set<Class<? extends HandwritingGesture>> gestures = new LinkedHashSet<>();
    private Set<Class<? extends PreviewableHandwritingGesture>> previews = new LinkedHashSet<>();

    public void setInitialSurroundingText(CharSequence text) { setInitialSurroundingSubText(text, 0); }
    public void setInitialSurroundingSubText(CharSequence text, int start) { around = text; from = start; }

    private CharSequence part(int start, int end) {
        if (around == null || initialSelStart < 0 || initialSelEnd < 0) return null;
        start = Math.max(0, start - from);
        end = Math.min(around.length(), end - from);
        return start > end ? null : TextUtils.substring(around, start, end);
    }

    public CharSequence getInitialTextBeforeCursor(int count, int flags) { int at = Math.min(initialSelStart, initialSelEnd); return part(at - count, at); }
    public CharSequence getInitialSelectedText(int flags) { return initialSelStart == initialSelEnd ? null : part(Math.min(initialSelStart, initialSelEnd), Math.max(initialSelStart, initialSelEnd)); }
    public CharSequence getInitialTextAfterCursor(int count, int flags) { int at = Math.max(initialSelStart, initialSelEnd); return part(at, at + count); }
    public int getInitialToolType() { return 1; }
    public void setInitialToolType(int type) {}
    public boolean isStylusHandwritingEnabled() { return pen; }
    public void setStylusHandwritingEnabled(boolean on) { pen = on; }
    public List<Class<? extends HandwritingGesture>> getSupportedHandwritingGestures() { return new ArrayList<>(gestures); }
    public void setSupportedHandwritingGestures(List<Class<? extends HandwritingGesture>> list) { gestures = new LinkedHashSet<>(list); }
    public Set<Class<? extends PreviewableHandwritingGesture>> getSupportedHandwritingGesturePreviews() { return new LinkedHashSet<>(previews); }
    public void setSupportedHandwritingGesturePreviews(Set<Class<? extends PreviewableHandwritingGesture>> set) { previews = new LinkedHashSet<>(set); }
    public final void makeCompatible(int version) {}
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
}
