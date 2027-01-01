// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.content.ClipData;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;

public class JobParameters implements Parcelable {
    public static final int STOP_REASON_UNDEFINED = 0, STOP_REASON_CANCELLED_BY_APP = 1, STOP_REASON_PREEMPT = 2,
        STOP_REASON_TIMEOUT = 3, STOP_REASON_DEVICE_STATE = 4, STOP_REASON_CONSTRAINT_BATTERY_NOT_LOW = 5,
        STOP_REASON_CONSTRAINT_CHARGING = 6, STOP_REASON_CONSTRAINT_CONNECTIVITY = 7,
        STOP_REASON_CONSTRAINT_DEVICE_IDLE = 8, STOP_REASON_CONSTRAINT_STORAGE_NOT_LOW = 9, STOP_REASON_QUOTA = 10,
        STOP_REASON_BACKGROUND_RESTRICTION = 11, STOP_REASON_APP_STANDBY = 12, STOP_REASON_USER = 13,
        STOP_REASON_SYSTEM_PROCESSING = 14, STOP_REASON_ESTIMATED_APP_LAUNCH_TIME_CHANGED = 15,
        STOP_REASON_TIMEOUT_ABANDONED = 16;

    public static final Parcelable.Creator<JobParameters> CREATOR = new Parcelable.Creator<JobParameters>() {
        public JobParameters createFromParcel(Parcel in) { return (JobParameters) in.readValue(null); }
        public JobParameters[] newArray(int size) { return new JobParameters[size]; }
    };

    final JobInfo info;
    final Runs run;
    private final boolean expired;
    private final Uri[] uris;
    int stop = STOP_REASON_UNDEFINED;

    JobParameters(JobInfo info, Runs run, boolean expired, Uri[] uris) {
        this.info = info;
        this.run = run;
        this.expired = expired;
        this.uris = uris;
    }

    public int getJobId() { return info.getId(); }
    public String getJobNamespace() { return null; }
    public int getStopReason() { return stop; }
    public PersistableBundle getExtras() { return info.getExtras(); }
    public Bundle getTransientExtras() { return info.getTransientExtras(); }
    public ClipData getClipData() { return info.getClipData(); }
    public int getClipGrantFlags() { return info.getClipGrantFlags(); }
    public boolean isExpeditedJob() { return info.isExpedited(); }
    public boolean isUserInitiatedJob() { return info.isUserInitiated(); }
    public boolean isOverrideDeadlineExpired() { return expired; }
    public Uri[] getTriggeredContentUris() { return uris; }

    public String[] getTriggeredContentAuthorities() {
        if (uris == null) return null;
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (Uri one : uris) out.add(one.getAuthority());
        return out.toArray(new String[0]);
    }

    public Network getNetwork() { return null; }
    public JobWorkItem dequeueWork() { return run.take(); }
    public void completeWork(JobWorkItem work) { run.done(work); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
