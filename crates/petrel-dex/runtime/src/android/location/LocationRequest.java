// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.os.Parcel;
import android.os.Parcelable;

/** How often and how exactly an app wants to know where the phone is. */
public final class LocationRequest implements Parcelable {
    public static final long PASSIVE_INTERVAL = Long.MAX_VALUE;
    public static final int QUALITY_HIGH_ACCURACY = 100, QUALITY_BALANCED_POWER_ACCURACY = 102, QUALITY_LOW_POWER = 104;
    public static final Parcelable.Creator<LocationRequest> CREATOR = new Parcelable.Creator<LocationRequest>() {
        public LocationRequest createFromParcel(Parcel in) { return (LocationRequest) in.readValue(null); }
        public LocationRequest[] newArray(int size) { return new LocationRequest[size]; }
    };

    public static final class Builder {
        /** The least time is half of the other one until somebody says more. */
        private static final long SAME = -1;
        private long interval, duration = Long.MAX_VALUE, least = SAME, delay;
        private int quality = QUALITY_BALANCED_POWER_ACCURACY, count = Integer.MAX_VALUE;
        private float distance;

        public Builder(long interval) { setIntervalMillis(interval); }

        public Builder(LocationRequest from) {
            interval = from.interval;
            quality = from.quality;
            duration = from.duration;
            count = from.count;
            least = from.least;
            distance = from.distance;
            delay = from.delay;
        }

        private static void within(boolean fits, String name, Object least, Object most) {
            if (!fits) throw new IllegalArgumentException(name + " is out of range of [" + least + ", " + most + "] (too low)");
        }

        public Builder setIntervalMillis(long millis) {
            within(millis >= 0, "intervalMillis", 0, Long.MAX_VALUE);
            interval = millis;
            return this;
        }

        public Builder setQuality(int quality) {
            if (quality != QUALITY_HIGH_ACCURACY && quality != QUALITY_BALANCED_POWER_ACCURACY && quality != QUALITY_LOW_POWER) throw new IllegalArgumentException("quality must be a defined QUALITY constant, not " + quality);
            this.quality = quality;
            return this;
        }

        public Builder setDurationMillis(long millis) {
            within(millis >= 1, "durationMillis", 1, Long.MAX_VALUE);
            duration = millis;
            return this;
        }

        public Builder setMaxUpdates(int count) {
            within(count >= 1, "maxUpdates", 1, Integer.MAX_VALUE);
            this.count = count;
            return this;
        }

        public Builder setMinUpdateIntervalMillis(long millis) {
            within(millis >= 0, "minUpdateIntervalMillis", 0, Long.MAX_VALUE);
            least = millis;
            return this;
        }

        public Builder clearMinUpdateIntervalMillis() { least = SAME; return this; }

        public Builder setMinUpdateDistanceMeters(float meters) {
            within(meters >= 0 && meters <= Float.MAX_VALUE, "minUpdateDistanceMeters", "0.000000", "340282346638528860000000000000000000000.000000");
            distance = meters;
            return this;
        }

        public Builder setMaxUpdateDelayMillis(long millis) {
            within(millis >= 0, "maxUpdateDelayMillis", 0, Long.MAX_VALUE);
            delay = millis;
            return this;
        }

        public LocationRequest build() {
            if (interval == PASSIVE_INTERVAL && least == SAME) throw new IllegalStateException("passive location requests must have an explicit minimum update interval");
            return new LocationRequest(this);
        }
    }

    private final long interval, duration, least, delay;
    private final int quality, count;
    private final float distance;

    private LocationRequest(Builder from) {
        interval = from.interval;
        quality = from.quality;
        duration = from.duration;
        count = from.count;
        least = from.least;
        distance = from.distance;
        delay = from.delay;
    }

    public int getQuality() { return quality; }
    public long getIntervalMillis() { return interval; }
    public long getDurationMillis() { return duration; }
    public int getMaxUpdates() { return count; }
    /** Never longer than the time between two of them. */
    public long getMinUpdateIntervalMillis() { return least < 0 ? (long) (interval * 0.5) : Math.min(least, interval); }
    public float getMinUpdateDistanceMeters() { return distance; }
    public long getMaxUpdateDelayMillis() { return delay; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public boolean equals(Object other) {
        if (!(other instanceof LocationRequest)) return false;
        LocationRequest o = (LocationRequest) other;
        return o.interval == interval && o.quality == quality && o.duration == duration && o.count == count && o.least == least && o.distance == distance && o.delay == delay;
    }

    public int hashCode() { return java.util.Objects.hash(interval, quality, duration, count, least, distance, delay); }
    public String toString() { return "Request[" + (interval == PASSIVE_INTERVAL ? "PASSIVE" : "@" + interval + "ms") + ", quality=" + quality + "]"; }
}
