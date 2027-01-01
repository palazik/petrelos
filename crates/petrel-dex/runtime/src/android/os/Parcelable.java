// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public interface Parcelable {
    int PARCELABLE_WRITE_RETURN_VALUE = 1, CONTENTS_FILE_DESCRIPTOR = 1;

    interface Creator<T> {
        T createFromParcel(Parcel in);
        T[] newArray(int size);
    }

    interface ClassLoaderCreator<T> extends Creator<T> {
        T createFromParcel(Parcel in, ClassLoader loader);
    }

    int describeContents();
    void writeToParcel(Parcel out, int flags);
}
