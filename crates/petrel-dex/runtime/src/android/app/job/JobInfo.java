// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.content.ClipData;
import android.content.ComponentName;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;
import java.util.ArrayList;

public class JobInfo implements Parcelable {
    public static final int NETWORK_TYPE_NONE = 0, NETWORK_TYPE_ANY = 1, NETWORK_TYPE_UNMETERED = 2,
        NETWORK_TYPE_NOT_ROAMING = 3, NETWORK_TYPE_CELLULAR = 4, NETWORK_TYPE_METERED = 4, NETWORK_BYTES_UNKNOWN = -1,
        BACKOFF_POLICY_LINEAR = 0, BACKOFF_POLICY_EXPONENTIAL = 1, DEFAULT_BACKOFF_POLICY = 1, PRIORITY_MIN = 100,
        PRIORITY_LOW = 200, PRIORITY_DEFAULT = 300, PRIORITY_HIGH = 400, PRIORITY_MAX = 500;
    public static final long DEFAULT_INITIAL_BACKOFF_MILLIS = 30000L, MAX_BACKOFF_DELAY_MILLIS = 18000000L,
        MIN_BACKOFF_MILLIS = 10000L;

    public static final Parcelable.Creator<JobInfo> CREATOR = new Parcelable.Creator<JobInfo>() {
        public JobInfo createFromParcel(Parcel in) { return (JobInfo) in.readValue(null); }
        public JobInfo[] newArray(int size) { return new JobInfo[size]; }
    };

    public static final class TriggerContentUri implements Parcelable {
        public static final int FLAG_NOTIFY_FOR_DESCENDANTS = 1;
        public static final Parcelable.Creator<TriggerContentUri> CREATOR = new Parcelable.Creator<TriggerContentUri>() {
            public TriggerContentUri createFromParcel(Parcel in) { return (TriggerContentUri) in.readValue(null); }
            public TriggerContentUri[] newArray(int size) { return new TriggerContentUri[size]; }
        };

        private final Uri uri;
        private final int flags;

        public TriggerContentUri(Uri uri, int flags) {
            if (uri == null) throw new NullPointerException();
            this.uri = uri;
            this.flags = flags;
        }

        public Uri getUri() { return uri; }
        public int getFlags() { return flags; }
        public boolean equals(Object other) { return other instanceof TriggerContentUri && ((TriggerContentUri) other).uri.equals(uri) && ((TriggerContentUri) other).flags == flags; }
        public int hashCode() { return uri.hashCode() ^ flags; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    }

    public static final class Builder {
        private final int id;
        private final ComponentName service;
        private PersistableBundle extras = new PersistableBundle();
        private Bundle transients = Bundle.EMPTY;
        private ClipData clip;
        private int clipFlags, network, backoffPolicy = DEFAULT_BACKOFF_POLICY, priority = PRIORITY_DEFAULT;
        private NetworkRequest request;
        private long down = NETWORK_BYTES_UNKNOWN, up = NETWORK_BYTES_UNKNOWN, chunk = NETWORK_BYTES_UNKNOWN, latency, deadline, interval, flex, backoff = DEFAULT_INITIAL_BACKOFF_MILLIS, triggerDelay = -1, triggerMost = -1;
        private boolean charging, battery, idle, storage, periodic, persisted, expedited, user, foreground, prefetch, early, late, backoffSet;
        private final ArrayList<TriggerContentUri> triggers = new ArrayList<>();

        public Builder(int id, ComponentName service) {
            this.id = id;
            this.service = service;
        }

        public Builder setPriority(int priority) { this.priority = priority; return this; }
        public Builder setExtras(PersistableBundle extras) { this.extras = extras; return this; }
        public Builder setTransientExtras(Bundle extras) { transients = extras; return this; }
        public Builder setClipData(ClipData clip, int flags) { this.clip = clip; clipFlags = flags; return this; }

        public Builder setRequiredNetworkType(int type) {
            network = type;
            request = null;
            return this;
        }

        public Builder setRequiredNetwork(NetworkRequest request) {
            this.request = request;
            network = request == null ? NETWORK_TYPE_NONE : NETWORK_TYPE_ANY;
            return this;
        }

        public Builder setEstimatedNetworkBytes(long down, long up) { this.down = down; this.up = up; return this; }
        public Builder setMinimumNetworkChunkBytes(long bytes) { chunk = bytes; return this; }
        public Builder setRequiresCharging(boolean on) { charging = on; return this; }
        public Builder setRequiresBatteryNotLow(boolean on) { battery = on; return this; }
        public Builder setRequiresDeviceIdle(boolean on) { idle = on; return this; }
        public Builder setRequiresStorageNotLow(boolean on) { storage = on; return this; }
        public Builder addTriggerContentUri(TriggerContentUri uri) { triggers.add(uri); return this; }
        public Builder setTriggerContentUpdateDelay(long delay) { triggerDelay = delay; return this; }
        public Builder setTriggerContentMaxDelay(long delay) { triggerMost = delay; return this; }
        public Builder setPeriodic(long interval) { return setPeriodic(interval, interval); }

        public Builder setPeriodic(long interval, long flex) {
            periodic = true;
            this.interval = Math.max(getMinPeriodMillis(), interval);
            this.flex = Math.min(this.interval, Math.max(flex, Math.max(getMinFlexMillis(), this.interval / 20)));
            return this;
        }

        public Builder setMinimumLatency(long latency) { this.latency = latency; early = true; return this; }
        public Builder setOverrideDeadline(long deadline) { this.deadline = deadline; late = true; return this; }

        public Builder setBackoffCriteria(long first, int policy) {
            backoffSet = true;
            backoff = Math.max(MIN_BACKOFF_MILLIS, first);
            backoffPolicy = policy;
            return this;
        }

        public Builder setExpedited(boolean on) { expedited = on; if (on) priority = PRIORITY_MAX; return this; }
        public Builder setUserInitiated(boolean on) { user = on; if (on) priority = PRIORITY_MAX; return this; }
        public Builder setImportantWhileForeground(boolean on) { foreground = on; return this; }
        public Builder setPrefetch(boolean on) { prefetch = on; return this; }
        public Builder setPersisted(boolean on) { persisted = on; return this; }

        public JobInfo build() {
            if (periodic && late) throw new IllegalArgumentException("Can't call setOverrideDeadline() on a periodic job.");
            if (periodic && early) throw new IllegalArgumentException("Can't call setMinimumLatency() on a periodic job");
            if (periodic && !triggers.isEmpty()) throw new IllegalArgumentException("Can't call addTriggerContentUri() on a periodic job");
            if (persisted && !triggers.isEmpty()) throw new IllegalArgumentException("Can't call addTriggerContentUri() on a persisted job");
            if (backoffSet && idle) throw new IllegalArgumentException("An idle mode job will not respect any back-off policy, so calling setBackoffCriteria with setRequiresDeviceIdle is an error.");
            return new JobInfo(this);
        }
    }

    private final Builder from;
    private final TriggerContentUri[] triggers;

    private JobInfo(Builder from) {
        this.from = from;
        triggers = from.triggers.isEmpty() ? null : from.triggers.toArray(new TriggerContentUri[0]);
    }

    public static final long getMinPeriodMillis() { return 15 * 60000; }
    public static final long getMinFlexMillis() { return 5 * 60000; }
    public int getId() { return from.id; }
    public PersistableBundle getExtras() { return from.extras; }
    public Bundle getTransientExtras() { return from.transients; }
    public ClipData getClipData() { return from.clip; }
    public int getClipGrantFlags() { return from.clipFlags; }
    public ComponentName getService() { return from.service; }
    public int getPriority() { return from.priority; }
    public boolean isRequireCharging() { return from.charging; }
    public boolean isRequireBatteryNotLow() { return from.battery; }
    public boolean isRequireDeviceIdle() { return from.idle; }
    public boolean isRequireStorageNotLow() { return from.storage; }
    public TriggerContentUri[] getTriggerContentUris() { return triggers; }
    public long getTriggerContentUpdateDelay() { return from.triggerDelay; }
    public long getTriggerContentMaxDelay() { return from.triggerMost; }
    public int getNetworkType() { return from.network; }
    public NetworkRequest getRequiredNetwork() { return from.request; }
    public long getEstimatedNetworkDownloadBytes() { return from.down; }
    public long getEstimatedNetworkUploadBytes() { return from.up; }
    public long getMinimumNetworkChunkBytes() { return from.chunk; }
    public long getMinLatencyMillis() { return from.latency; }
    public long getMaxExecutionDelayMillis() { return from.deadline; }
    public boolean isPeriodic() { return from.periodic; }
    public boolean isPersisted() { return from.persisted; }
    public long getIntervalMillis() { return from.interval; }
    public long getFlexMillis() { return from.flex; }
    public long getInitialBackoffMillis() { return from.backoff; }
    public int getBackoffPolicy() { return from.backoffPolicy; }
    public boolean isExpedited() { return from.expedited; }
    public boolean isUserInitiated() { return from.user; }
    public boolean isImportantWhileForeground() { return from.foreground; }
    public boolean isPrefetch() { return from.prefetch; }
    boolean late() { return from.late; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "(job:" + from.id + "/" + from.service.flattenToShortString() + ")"; }
}
