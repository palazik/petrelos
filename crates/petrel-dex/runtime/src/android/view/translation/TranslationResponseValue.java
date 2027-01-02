// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.translation;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** A text in another language, or that there is none. */
public final class TranslationResponseValue implements Parcelable {
    public static final int STATUS_SUCCESS = 0, STATUS_ERROR = 1;
    public static final String EXTRA_DEFINITIONS = "android.view.translation.extra.DEFINITIONS";
    public static final Creator<TranslationResponseValue> CREATOR = new Creator<TranslationResponseValue>() {
        public TranslationResponseValue createFromParcel(Parcel in) { return new TranslationResponseValue(in.readInt(), in.readCharSequence(), in.readBundle(), in.readCharSequence()); }
        public TranslationResponseValue[] newArray(int size) { return new TranslationResponseValue[size]; }
    };

    private final int status;
    private final CharSequence text, sound;
    private final Bundle extras;
    private TranslationResponseValue(int status, CharSequence text, Bundle extras, CharSequence sound) { this.status = status; this.text = text; this.extras = extras; this.sound = sound; }
    public static TranslationResponseValue forError() { return new Builder(STATUS_ERROR).build(); }
    public int getStatusCode() { return status; }
    public CharSequence getText() { return text; }
    public Bundle getExtras() { return extras; }
    public CharSequence getTransliteration() { return sound; }

    public boolean equals(Object other) {
        if (!(other instanceof TranslationResponseValue)) return false;
        TranslationResponseValue it = (TranslationResponseValue) other;
        return it.status == status && Objects.equals(it.text, text) && Objects.equals(it.sound, sound) && it.extras.keySet().equals(extras.keySet());
    }

    public int hashCode() { return Objects.hash(status, text, sound); }
    public String toString() { return "TranslationResponseValue { statusCode = " + (status == STATUS_SUCCESS ? "STATUS_SUCCESS" : "STATUS_ERROR") + ", text = " + text + ", extras = " + extras + ", transliteration = " + sound + " }"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(status); out.writeCharSequence(text); out.writeBundle(extras); out.writeCharSequence(sound); }

    public static final class Builder {
        private final int status;
        private CharSequence text, sound;
        private Bundle extras = Bundle.EMPTY;
        public Builder(int status) { if (status != STATUS_SUCCESS && status != STATUS_ERROR) throw new IllegalArgumentException("statusCode was " + status + " but must be one of: STATUS_SUCCESS(0), STATUS_ERROR(1)"); this.status = status; }
        public Builder setText(CharSequence value) { text = value; return this; }
        public Builder setExtras(Bundle value) { extras = Objects.requireNonNull(value); return this; }
        public Builder setTransliteration(CharSequence value) { sound = value; return this; }
        public TranslationResponseValue build() { return new TranslationResponseValue(status, text, extras, sound); }
    }
}
