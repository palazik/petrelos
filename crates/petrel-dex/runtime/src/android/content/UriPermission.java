// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

public final class UriPermission implements Parcelable {
    public static final long INVALID_TIME = Long.MIN_VALUE;
    public static final Parcelable.Creator<UriPermission> CREATOR = new Parcelable.Creator<UriPermission>() {
        public UriPermission createFromParcel(Parcel in) { return (UriPermission) in.readValue(null); }
        public UriPermission[] newArray(int size) { return new UriPermission[size]; }
    };

    private final Uri uri;
    private final int flags;
    private final long time;

    public UriPermission(Uri uri, int petrelFlags, long time) {
        this.uri = uri;
        flags = petrelFlags;
        this.time = time;
    }

    public Uri getUri() { return uri; }
    public boolean isReadPermission() { return (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0; }
    public boolean isWritePermission() { return (flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0; }
    public long getPersistedTime() { return time; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
