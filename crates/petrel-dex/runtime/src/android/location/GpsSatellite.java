// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

/** What `GpsStatus` says of one satellite. */
@Deprecated
public final class GpsSatellite {
    private final GnssStatus from;
    private final int index;

    GpsSatellite(GnssStatus from, int index) { this.from = from; this.index = index; }
    public int getPrn() { return GpsStatus.number(from, index); }
    public float getSnr() { return from.getCn0DbHz(index); }
    public float getElevation() { return from.getElevationDegrees(index); }
    public float getAzimuth() { return from.getAzimuthDegrees(index); }
    public boolean hasEphemeris() { return from.hasEphemerisData(index); }
    public boolean hasAlmanac() { return from.hasAlmanacData(index); }
    public boolean usedInFix() { return from.usedInFix(index); }
}
