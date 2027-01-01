// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.view.View;

public class URLSpan extends ClickableSpan implements ParcelableSpan {
    private final String url;

    public URLSpan(String url) {
        this.url = url;
    }

    public URLSpan(Parcel in) {
        this(in.readString());
    }

    public int getSpanTypeId() { return 11; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(url); }
    public String getURL() { return url; }
    public String toString() { return "URLSpan{URL='" + url + "'}"; }

    public void onClick(View widget) {
        Context context = widget.getContext();
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(getURL()));
        intent.putExtra("com.android.browser.application_id", context.getPackageName());
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException error) {
            android.util.Log.w("URLSpan", "Activity was not found for intent, " + intent);
        }
    }
}
