// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.app.PendingIntent;
import android.os.Parcel;
import android.text.ParcelableSpan;

public class EasyEditSpan implements ParcelableSpan {
    public static final String EXTRA_TEXT_CHANGED_TYPE = "android.text.style.EXTRA_TEXT_CHANGED_TYPE";
    public static final int TEXT_DELETED = 1, TEXT_MODIFIED = 2;

    private final PendingIntent intent;
    private boolean delete = true;

    public EasyEditSpan() {
        intent = null;
    }

    public EasyEditSpan(PendingIntent intent) {
        this.intent = intent;
    }

    public EasyEditSpan(Parcel in) {
        intent = in.readParcelable(null);
        delete = in.readBoolean();
    }

    public int getSpanTypeId() { return 22; }
    public int describeContents() { return 0; }
    public boolean isDeleteEnabled() { return delete; }
    public void setDeleteEnabled(boolean on) { delete = on; }
    public PendingIntent getPendingIntent() { return intent; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeParcelable(intent, 0);
        out.writeBoolean(delete);
    }
}
