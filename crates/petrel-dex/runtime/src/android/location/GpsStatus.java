// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import java.util.TreeMap;

/** The older form of `GnssStatus`. */
@Deprecated
public final class GpsStatus {
    public static final int GPS_EVENT_STARTED = 1, GPS_EVENT_STOPPED = 2, GPS_EVENT_FIRST_FIX = 3, GPS_EVENT_SATELLITE_STATUS = 4;
    private static final int MOST = 255;

    @Deprecated
    public interface Listener {
        void onGpsStatusChanged(int event);
    }

    @Deprecated
    public interface NmeaListener {
        void onNmeaReceived(long time, String text);
    }

    private GnssStatus from;
    private int first;

    private GpsStatus() {}

    /** The one of a phone that hears no satellites. */
    static GpsStatus none() { return create(new GnssStatus.Builder().build(), 0); }

    public static GpsStatus create(GnssStatus from, int first) {
        GpsStatus out = new GpsStatus();
        out.from = from;
        out.first = first;
        return out;
    }

    /** Before there were many systems, each of them had numbers of its own in one row. */
    static int number(GnssStatus from, int index) {
        int number = from.getSvid(index);
        switch (from.getConstellationType(index)) {
            case GnssStatus.CONSTELLATION_GLONASS: return number + 64;
            case GnssStatus.CONSTELLATION_BEIDOU: return number + 200;
            case GnssStatus.CONSTELLATION_SBAS: return number - 87;
            default: return number;
        }
    }

    public int getTimeToFirstFix() { return first; }
    public int getMaxSatellites() { return MOST; }

    public Iterable<GpsSatellite> getSatellites() {
        TreeMap<Integer, GpsSatellite> out = new TreeMap<>();
        for (int i = 0; i < from.getSatelliteCount(); i++) {
            int system = from.getConstellationType(i), number = number(from, i);
            boolean known = system == GnssStatus.CONSTELLATION_GPS || system == GnssStatus.CONSTELLATION_QZSS || system == GnssStatus.CONSTELLATION_GLONASS
                || system == GnssStatus.CONSTELLATION_BEIDOU || system == GnssStatus.CONSTELLATION_SBAS;
            if (known && number > 0 && number <= MOST) out.put(number, new GpsSatellite(from, i));
        }
        return out.values();
    }
}
