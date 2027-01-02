// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.autofill;

import android.os.Parcel;
import android.os.Parcelable;
import android.view.View;

public final class AutofillId implements Parcelable {
    private final int id;
    private final long child;

    public AutofillId(int id) { this(id, -1); }

    private AutofillId(int id, long child) {
        this.id = id;
        this.child = child;
    }

    public static AutofillId create(View view, int child) { return new AutofillId(view.getAutofillId().id, child); }
    public static AutofillId petrelChild(AutofillId of, long child) { return new AutofillId(of.id, child); }
    public int hashCode() { return 31 * id + (int) child; }
    public boolean equals(Object other) { return other instanceof AutofillId && ((AutofillId) other).id == id && ((AutofillId) other).child == child; }
    public String toString() { return child < 0 ? "" + id : id + ":" + child; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(id);
        out.writeLong(child);
    }

    public static final Creator<AutofillId> CREATOR = new Creator<AutofillId>() {
        public AutofillId createFromParcel(Parcel in) { return new AutofillId(in.readInt(), in.readLong()); }
        public AutofillId[] newArray(int size) { return new AutofillId[size]; }
    };
}
