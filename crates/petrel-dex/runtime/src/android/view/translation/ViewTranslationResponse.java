// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.translation;

import android.os.Parcel;
import android.os.Parcelable;
import android.view.autofill.AutofillId;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The texts of one view in another language. */
public final class ViewTranslationResponse implements Parcelable {
    public static final Creator<ViewTranslationResponse> CREATOR = new Creator<ViewTranslationResponse>() {
        public ViewTranslationResponse createFromParcel(Parcel in) { return new ViewTranslationResponse((AutofillId) in.readValue(null), (Map<String, TranslationResponseValue>) in.readValue(null)); }
        public ViewTranslationResponse[] newArray(int size) { return new ViewTranslationResponse[size]; }
    };

    private final AutofillId id;
    private final Map<String, TranslationResponseValue> all;
    private ViewTranslationResponse(AutofillId id, Map<String, TranslationResponseValue> all) { this.id = id; this.all = all; }
    public AutofillId getAutofillId() { return id; }
    public Set<String> getKeys() { return all.keySet(); }

    public TranslationResponseValue getValue(String key) {
        TranslationResponseValue out = all.get(Objects.requireNonNull(key, "key should not be null"));
        if (out == null) throw new IllegalArgumentException("Request does not contain value for key=" + key);
        return out;
    }

    public boolean equals(Object other) { return other instanceof ViewTranslationResponse && ((ViewTranslationResponse) other).id.equals(id) && ((ViewTranslationResponse) other).all.equals(all); }
    public int hashCode() { return 31 * id.hashCode() + all.hashCode(); }
    public String toString() { return "ViewTranslationResponse{" + id + ", " + all + "}"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(id); out.writeValue(all); }

    public static final class Builder {
        private final AutofillId id;
        private final Map<String, TranslationResponseValue> all = new HashMap<>();
        public Builder(AutofillId id) { this.id = Objects.requireNonNull(id); }
        public Builder setValue(String key, TranslationResponseValue value) { all.put(Objects.requireNonNull(key), value); return this; }
        public ViewTranslationResponse build() { return new ViewTranslationResponse(id, new HashMap<>(all)); }
    }
}
