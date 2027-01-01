// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Parcel;
import android.os.Parcelable;

public final class LocusId implements Parcelable {
    public static final Parcelable.Creator<LocusId> CREATOR = new Parcelable.Creator<LocusId>() {
        public LocusId createFromParcel(Parcel in) { return new LocusId(in.readString()); }
        public LocusId[] newArray(int size) { return new LocusId[size]; }
    };

    private final String id;

    public LocusId(String id) {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id cannot be empty");
        this.id = id;
    }

    public String getId() { return id; }
    public boolean equals(Object other) { return other instanceof LocusId && ((LocusId) other).id.equals(id); }
    public int hashCode() { return id.hashCode(); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(id); }
}
