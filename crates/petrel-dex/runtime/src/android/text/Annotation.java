// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.os.Parcel;

public class Annotation implements ParcelableSpan {
    private final String key, value;

    public Annotation(String key, String value) {
        this.key = key;
        this.value = value;
    }

    public Annotation(Parcel in) {
        this(in.readString(), in.readString());
    }

    public int getSpanTypeId() { return 18; }
    public int describeContents() { return 0; }
    public String getKey() { return key; }
    public String getValue() { return value; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(key);
        out.writeString(value);
    }
}
