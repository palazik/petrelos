// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.translation;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** A text that shall be in another language. */
public final class TranslationRequestValue implements Parcelable {
    public static final Creator<TranslationRequestValue> CREATOR = new Creator<TranslationRequestValue>() {
        public TranslationRequestValue createFromParcel(Parcel in) { return new TranslationRequestValue(in.readCharSequence()); }
        public TranslationRequestValue[] newArray(int size) { return new TranslationRequestValue[size]; }
    };

    private final CharSequence text;
    private TranslationRequestValue(CharSequence text) { this.text = text; }
    public static TranslationRequestValue forText(CharSequence text) { return new TranslationRequestValue(Objects.requireNonNull(text, "text should not be null")); }
    public CharSequence getText() { return text; }
    public boolean equals(Object other) { return other instanceof TranslationRequestValue && Objects.equals(((TranslationRequestValue) other).text, text); }
    public int hashCode() { return 31 + Objects.hashCode(text); }
    public String toString() { return "TranslationRequestValue { text = " + text + " }"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeCharSequence(text); }
}
