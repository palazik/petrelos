// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.os.Parcel;
import android.os.Parcelable;

public abstract class AbsSavedState implements Parcelable {
    public static final AbsSavedState EMPTY_STATE = new AbsSavedState() {};
    public static final Creator<AbsSavedState> CREATOR = new ClassLoaderCreator<AbsSavedState>() {
        public AbsSavedState createFromParcel(Parcel in) { return createFromParcel(in, null); }

        public AbsSavedState createFromParcel(Parcel in, ClassLoader loader) {
            if (in.readParcelable(loader) != null) throw new IllegalStateException("superState must be null");
            return EMPTY_STATE;
        }

        public AbsSavedState[] newArray(int size) { return new AbsSavedState[size]; }
    };

    private final Parcelable above;

    private AbsSavedState() { above = null; }

    protected AbsSavedState(Parcelable above) {
        if (above == null) throw new IllegalArgumentException("superState must not be null");
        this.above = above == EMPTY_STATE ? null : above;
    }

    protected AbsSavedState(Parcel in) { this(in, null); }

    protected AbsSavedState(Parcel in, ClassLoader loader) {
        Parcelable state = in.readParcelable(loader);
        above = state == null ? EMPTY_STATE : state;
    }

    public final Parcelable getSuperState() { return above; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(above, flags); }
}
