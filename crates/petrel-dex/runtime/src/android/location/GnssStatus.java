// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Arrays;

/** Which satellites are heard, and how well. Nobody listens to satellites here yet, so only apps make these. */
public final class GnssStatus implements Parcelable {
    public static final int CONSTELLATION_UNKNOWN = 0, CONSTELLATION_GPS = 1, CONSTELLATION_SBAS = 2,
        CONSTELLATION_GLONASS = 3, CONSTELLATION_QZSS = 4, CONSTELLATION_BEIDOU = 5, CONSTELLATION_GALILEO = 6,
        CONSTELLATION_IRNSS = 7;
    public static final Parcelable.Creator<GnssStatus> CREATOR = new Parcelable.Creator<GnssStatus>() {
        public GnssStatus createFromParcel(Parcel in) { return (GnssStatus) in.readValue(null); }
        public GnssStatus[] newArray(int size) { return new GnssStatus[size]; }
    };

    public abstract static class Callback {
        public void onStarted() {}
        public void onStopped() {}
        public void onFirstFix(int millis) {}
        public void onSatelliteStatusChanged(GnssStatus status) {}
    }

    /** One of them. */
    private static final class Satellite {
        int system, number;
        float strength, height, way, carrier, base;
        boolean ephemeris, almanac, used, hasCarrier, hasBase;

        private Object[] all() { return new Object[] {system, number, strength, height, way, carrier, base, ephemeris, almanac, used, hasCarrier, hasBase}; }
        public boolean equals(Object other) { return other instanceof Satellite && Arrays.equals(all(), ((Satellite) other).all()); }
        public int hashCode() { return Arrays.hashCode(all()); }
    }

    public static final class Builder {
        private final ArrayList<Satellite> all = new ArrayList<>();

        public Builder addSatellite(int system, int number, float strength, float height, float way, boolean ephemeris, boolean almanac, boolean used, boolean hasCarrier, float carrier, boolean hasBase, float base) {
            Satellite one = new Satellite();
            one.system = system;
            one.number = number;
            one.strength = strength;
            one.height = height;
            one.way = way;
            one.ephemeris = ephemeris;
            one.almanac = almanac;
            one.used = used;
            one.hasCarrier = hasCarrier;
            one.carrier = hasCarrier ? carrier : 0;
            one.hasBase = hasBase;
            one.base = hasBase ? base : 0;
            all.add(one);
            return this;
        }

        public Builder clearSatellites() { all.clear(); return this; }
        public GnssStatus build() { return new GnssStatus(all.toArray(new Satellite[0])); }
    }

    private final Satellite[] all;

    private GnssStatus(Satellite[] all) { this.all = all; }
    public int getSatelliteCount() { return all.length; }
    public int getConstellationType(int index) { return all[index].system; }
    public int getSvid(int index) { return all[index].number; }
    public float getCn0DbHz(int index) { return all[index].strength; }
    public float getElevationDegrees(int index) { return all[index].height; }
    public float getAzimuthDegrees(int index) { return all[index].way; }
    public boolean hasEphemerisData(int index) { return all[index].ephemeris; }
    public boolean hasAlmanacData(int index) { return all[index].almanac; }
    public boolean usedInFix(int index) { return all[index].used; }
    public boolean hasCarrierFrequencyHz(int index) { return all[index].hasCarrier; }
    public float getCarrierFrequencyHz(int index) { return all[index].carrier; }
    public boolean hasBasebandCn0DbHz(int index) { return all[index].hasBase; }
    public float getBasebandCn0DbHz(int index) { return all[index].base; }
    public boolean equals(Object other) { return other instanceof GnssStatus && Arrays.equals(all, ((GnssStatus) other).all); }
    public int hashCode() { return Arrays.hashCode(all); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
