// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.translation;

import android.os.Parcel;
import android.os.Parcelable;
import android.view.autofill.AutofillId;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The texts of one view that shall be in another language. */
public final class ViewTranslationRequest implements Parcelable {
    public static final String ID_TEXT = "android:text", ID_CONTENT_DESCRIPTION = "android:content_description";
    public static final Creator<ViewTranslationRequest> CREATOR = new Creator<ViewTranslationRequest>() {
        public ViewTranslationRequest createFromParcel(Parcel in) { return new ViewTranslationRequest((AutofillId) in.readValue(null), (Map<String, TranslationRequestValue>) in.readValue(null)); }
        public ViewTranslationRequest[] newArray(int size) { return new ViewTranslationRequest[size]; }
    };

    private final AutofillId id;
    private final Map<String, TranslationRequestValue> all;
    private ViewTranslationRequest(AutofillId id, Map<String, TranslationRequestValue> all) { this.id = id; this.all = all; }
    public AutofillId getAutofillId() { return id; }
    public Set<String> getKeys() { return all.keySet(); }

    public TranslationRequestValue getValue(String key) {
        TranslationRequestValue out = all.get(Objects.requireNonNull(key, "key should not be null"));
        if (out == null) throw new IllegalArgumentException("Request does not contain value for key=" + key);
        return out;
    }

    public boolean equals(Object other) { return other instanceof ViewTranslationRequest && ((ViewTranslationRequest) other).id.equals(id) && ((ViewTranslationRequest) other).all.equals(all); }
    public int hashCode() { return 31 * id.hashCode() + all.hashCode(); }
    public String toString() { return "ViewTranslationRequest{" + id + ", " + all + "}"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(id); out.writeValue(all); }

    public static final class Builder {
        private final AutofillId id;
        private final Map<String, TranslationRequestValue> all = new HashMap<>();
        public Builder(AutofillId id) { this.id = Objects.requireNonNull(id); }
        public Builder(AutofillId id, long child) { this(AutofillId.petrelChild(id, child)); }
        public Builder setValue(String key, TranslationRequestValue value) { all.put(Objects.requireNonNull(key), value); return this; }
        public ViewTranslationRequest build() { return new ViewTranslationRequest(id, new HashMap<>(all)); }
    }
}
