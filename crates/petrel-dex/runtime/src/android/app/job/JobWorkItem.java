// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.content.Intent;
import android.os.Parcel;
import android.os.Parcelable;

public final class JobWorkItem implements Parcelable {
    public static final Parcelable.Creator<JobWorkItem> CREATOR = new Parcelable.Creator<JobWorkItem>() {
        public JobWorkItem createFromParcel(Parcel in) { return (JobWorkItem) in.readValue(null); }
        public JobWorkItem[] newArray(int size) { return new JobWorkItem[size]; }
    };

    private final Intent intent;
    private final long down, up;
    int deliveries;

    public JobWorkItem(Intent intent) { this(intent, JobInfo.NETWORK_BYTES_UNKNOWN, JobInfo.NETWORK_BYTES_UNKNOWN); }

    public JobWorkItem(Intent intent, long down, long up) {
        this.intent = intent;
        this.down = down;
        this.up = up;
    }

    public Intent getIntent() { return intent; }
    public long getEstimatedNetworkDownloadBytes() { return down; }
    public long getEstimatedNetworkUploadBytes() { return up; }
    public int getDeliveryCount() { return deliveries; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "JobWorkItem{intent=" + intent + "}"; }
}
