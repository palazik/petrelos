// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.autofill;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

public final class AutofillValue implements Parcelable {
    private final Object value;

    private AutofillValue(Object value) { this.value = value; }

    public static AutofillValue forText(CharSequence text) { return text == null ? null : new AutofillValue(text.toString()); }
    public static AutofillValue forToggle(boolean on) { return new AutofillValue(on); }
    public static AutofillValue forList(int index) { return new AutofillValue(index); }
    public static AutofillValue forDate(long millis) { return new AutofillValue(millis); }

    private <T> T as(Class<T> type) {
        if (!type.isInstance(value)) throw new IllegalStateException("value must be a " + type.getSimpleName() + ", not " + value);
        return type.cast(value);
    }

    public CharSequence getTextValue() { return as(String.class); }
    public boolean isText() { return value instanceof String; }
    public boolean getToggleValue() { return as(Boolean.class); }
    public boolean isToggle() { return value instanceof Boolean; }
    public int getListValue() { return as(Integer.class); }
    public boolean isList() { return value instanceof Integer; }
    public long getDateValue() { return as(Long.class); }
    public boolean isDate() { return value instanceof Long; }
    public int hashCode() { return value.hashCode(); }
    public boolean equals(Object other) { return other instanceof AutofillValue && ((AutofillValue) other).value.equals(value); }
    public String toString() { return "AutofillValue[" + (isText() ? ((String) value).length() + "_chars" : value) + "]"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(value); }

    public static final Creator<AutofillValue> CREATOR = new Creator<AutofillValue>() {
        public AutofillValue createFromParcel(Parcel in) { return new AutofillValue(in.readValue(null)); }
        public AutofillValue[] newArray(int size) { return new AutofillValue[size]; }
    };
}
