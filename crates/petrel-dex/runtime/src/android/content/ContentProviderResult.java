// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

public class ContentProviderResult implements Parcelable {
    public static final Parcelable.Creator<ContentProviderResult> CREATOR = new Parcelable.Creator<ContentProviderResult>() {
        public ContentProviderResult createFromParcel(Parcel in) { return (ContentProviderResult) in.readValue(null); }
        public ContentProviderResult[] newArray(int size) { return new ContentProviderResult[size]; }
    };

    public final Uri uri;
    public final Integer count;
    public final Bundle extras;
    public final Throwable exception;

    private ContentProviderResult(Uri uri, Integer count, Bundle extras, Throwable exception) {
        this.uri = uri;
        this.count = count;
        this.extras = extras;
        this.exception = exception;
    }

    public ContentProviderResult(Uri uri) {
        this(java.util.Objects.requireNonNull(uri), null, null, null);
    }

    public ContentProviderResult(int count) {
        this(null, count, null, null);
    }

    public ContentProviderResult(Bundle extras) {
        this(null, null, extras, null);
    }

    public ContentProviderResult(Throwable exception) {
        this(null, null, null, exception);
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "ContentProviderResult(" + (uri != null ? "uri=" + uri : count != null ? "count=" + count : "") + ")"; }
}
