// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

public class Location implements Parcelable {
    public static final int FORMAT_DEGREES = 0, FORMAT_MINUTES = 1, FORMAT_SECONDS = 2;
    public static final Parcelable.Creator<Location> CREATOR = new Parcelable.Creator<Location>() {
        public Location createFromParcel(Parcel in) { return new Location((Location) in.readValue(null)); }
        public Location[] newArray(int size) { return new Location[size]; }
    };
    private String provider;
    private long time, nanos;
    private double latitude, longitude, altitude, level, drift;
    private float speed, bearing, accuracy, high, speedOff, bearingOff, levelOff;
    /** Which of them somebody has set, as bits. */
    private int has;
    private static final int MOCK = 1024;
    private Bundle extras;

    public Location(String provider) { this.provider = provider; }
    public Location(Location from) { set(from); }

    public void set(Location from) {
        provider = from.provider;
        time = from.time;
        nanos = from.nanos;
        latitude = from.latitude;
        longitude = from.longitude;
        altitude = from.altitude;
        speed = from.speed;
        bearing = from.bearing;
        accuracy = from.accuracy;
        high = from.high;
        speedOff = from.speedOff;
        bearingOff = from.bearingOff;
        level = from.level;
        levelOff = from.levelOff;
        drift = from.drift;
        has = from.has;
        extras = from.extras == null ? null : new Bundle(from.extras);
    }

    public void reset() { set(new Location((String) null)); }
    public String getProvider() { return provider; }
    public void setProvider(String name) { provider = name; }
    public long getTime() { return time; }
    public void setTime(long time) { this.time = time; }
    public long getElapsedRealtimeNanos() { return nanos; }
    public void setElapsedRealtimeNanos(long nanos) { this.nanos = nanos; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double at) { latitude = at; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double at) { longitude = at; }
    public boolean hasAltitude() { return (has & 1) != 0; }
    public double getAltitude() { return altitude; }
    public void setAltitude(double at) { altitude = at; has |= 1; }
    public void removeAltitude() { altitude = 0; has &= ~1; }
    public boolean hasSpeed() { return (has & 2) != 0; }
    public float getSpeed() { return speed; }
    public void setSpeed(float speed) { this.speed = speed; has |= 2; }
    public void removeSpeed() { speed = 0; has &= ~2; }
    public boolean hasBearing() { return (has & 4) != 0; }
    public float getBearing() { return bearing; }
    public void setBearing(float way) { bearing = ((way % 360) + 360) % 360; has |= 4; }
    public void removeBearing() { bearing = 0; has &= ~4; }
    public boolean hasAccuracy() { return (has & 8) != 0; }
    public float getAccuracy() { return accuracy; }
    public void setAccuracy(float meters) { accuracy = meters; has |= 8; }
    public void removeAccuracy() { accuracy = 0; has &= ~8; }
    public boolean hasVerticalAccuracy() { return (has & 16) != 0; }
    public float getVerticalAccuracyMeters() { return high; }
    public void setVerticalAccuracyMeters(float value) { high = value; has |= 16; }
    public void removeVerticalAccuracy() { high = 0; has &= ~16; }
    public boolean hasSpeedAccuracy() { return (has & 32) != 0; }
    public float getSpeedAccuracyMetersPerSecond() { return speedOff; }
    public void setSpeedAccuracyMetersPerSecond(float value) { speedOff = value; has |= 32; }
    public void removeSpeedAccuracy() { speedOff = 0; has &= ~32; }
    public boolean hasBearingAccuracy() { return (has & 64) != 0; }
    public float getBearingAccuracyDegrees() { return bearingOff; }
    public void setBearingAccuracyDegrees(float value) { bearingOff = value; has |= 64; }
    public void removeBearingAccuracy() { bearingOff = 0; has &= ~64; }
    // Above the sea, and not above the ellipsoid.
    public boolean hasMslAltitude() { return (has & 128) != 0; }
    public double getMslAltitudeMeters() { return level; }
    public void setMslAltitudeMeters(double value) { level = value; has |= 128; }
    public void removeMslAltitude() { level = 0; has &= ~128; }
    public boolean hasMslAltitudeAccuracy() { return (has & 256) != 0; }
    public float getMslAltitudeAccuracyMeters() { return levelOff; }
    public void setMslAltitudeAccuracyMeters(float value) { levelOff = value; has |= 256; }
    public void removeMslAltitudeAccuracy() { levelOff = 0; has &= ~256; }
    public boolean hasElapsedRealtimeUncertaintyNanos() { return (has & 512) != 0; }
    public double getElapsedRealtimeUncertaintyNanos() { return drift; }
    public void setElapsedRealtimeUncertaintyNanos(double value) { drift = value; has |= 512; }
    public void removeElapsedRealtimeUncertaintyNanos() { drift = 0; has &= ~512; }
    public Bundle getExtras() { return extras; }
    public void setExtras(Bundle extras) { this.extras = extras == null ? null : new Bundle(extras); }
    public boolean isFromMockProvider() { return isMock(); }
    public boolean isMock() { return (has & MOCK) != 0; }
    public void setMock(boolean on) { has = on ? has | MOCK : has & ~MOCK; }
    public long getElapsedRealtimeMillis() { return nanos / 1000000; }
    public long getElapsedRealtimeAgeMillis() { return getElapsedRealtimeAgeMillis(android.os.SystemClock.elapsedRealtime()); }
    public long getElapsedRealtimeAgeMillis(long now) { return now - getElapsedRealtimeMillis(); }
    public boolean isComplete() { return provider != null && hasAccuracy() && time != 0 && nanos != 0; }

    /** The shortest way on the ellipsoid of WGS84, after Vincenty: how far, and where to at both ends. */
    public static void distanceBetween(double lat1, double lon1, double lat2, double lon2, float[] out) {
        if (out == null || out.length < 1) throw new IllegalArgumentException("results is null or has length < 1");
        double a = 6378137, b = 6356752.3142, f = (a - b) / a, wide = Math.toRadians(lon2) - Math.toRadians(lon1), lambda = wide;
        double u1 = Math.atan((1 - f) * Math.tan(Math.toRadians(lat1))), u2 = Math.atan((1 - f) * Math.tan(Math.toRadians(lat2)));
        double sin1 = Math.sin(u1), cos1 = Math.cos(u1), sin2 = Math.sin(u2), cos2 = Math.cos(u2);
        double sigma = 0, sinSigma = 0, cosSigma = 0, cosAlpha = 0, middle = 0, sin = 0, cos = 0;
        for (int i = 0; i < 20; i++) {
            sin = Math.sin(lambda);
            cos = Math.cos(lambda);
            double x = cos2 * sin, y = cos1 * sin2 - sin1 * cos2 * cos;
            sinSigma = Math.sqrt(x * x + y * y);
            cosSigma = sin1 * sin2 + cos1 * cos2 * cos;
            sigma = Math.atan2(sinSigma, cosSigma);
            double sinAlpha = sinSigma == 0 ? 0 : cos1 * cos2 * sin / sinSigma;
            cosAlpha = 1 - sinAlpha * sinAlpha;
            middle = cosAlpha == 0 ? 0 : cosSigma - 2 * sin1 * sin2 / cosAlpha;
            double c = f / 16 * cosAlpha * (4 + f * (4 - 3 * cosAlpha)), before = lambda;
            lambda = wide + (1 - c) * f * sinAlpha * (sigma + c * sinSigma * (middle + c * cosSigma * (2 * middle * middle - 1)));
            if (Math.abs((lambda - before) / lambda) < 1e-12) break;
        }
        double u = cosAlpha * (a * a - b * b) / (b * b);
        double big = 1 + u / 16384 * (4096 + u * (u * (320 - 175 * u) - 768)), small = u / 1024 * (256 + u * (u * (74 - 47 * u) - 128));
        double more = small * sinSigma * (middle + small / 4 * (cosSigma * (2 * middle * middle - 1) - small / 6 * middle * (4 * sinSigma * sinSigma - 3) * (4 * middle * middle - 3)));
        out[0] = (float) (b * big * (sigma - more));
        if (out.length > 1) out[1] = (float) Math.toDegrees(Math.atan2(cos2 * sin, cos1 * sin2 - sin1 * cos2 * cos));
        if (out.length > 2) out[2] = (float) Math.toDegrees(Math.atan2(cos1 * sin, cos1 * sin2 * cos - sin1 * cos2));
    }

    public float distanceTo(Location to) { float[] out = new float[1]; distanceBetween(latitude, longitude, to.latitude, to.longitude, out); return out[0]; }
    public float bearingTo(Location to) { float[] out = new float[2]; distanceBetween(latitude, longitude, to.latitude, to.longitude, out); return out[1]; }

    private static String range(boolean low) { return "coordinate is out of range of [-180.000000, 180.000000] (too " + (low ? "low)" : "high)"); }

    public static String convert(double value, int format) {
        if (value != value) throw new IllegalArgumentException("coordinate must not be NaN");
        if (value < -180 || value > 180) throw new IllegalArgumentException(range(value < 0));
        if (format < FORMAT_DEGREES || format > FORMAT_SECONDS) throw new IllegalArgumentException(format + " is an unrecognized format");
        StringBuilder out = new StringBuilder(value < 0 ? "-" : "");
        double rest = Math.abs(value);
        for (int i = 0; i < format; i++) {
            out.append((int) rest).append(':');
            rest = (rest - (int) rest) * 60;
        }
        return out.append(new java.text.DecimalFormat("##0.#####", new java.text.DecimalFormatSymbols(java.util.Locale.ROOT)).format(rest)).toString();
    }

    /** Reads `degrees`, `degrees:minutes` and `degrees:minutes:seconds`, where only the last one may be broken. */
    public static double convert(String text) {
        if (text == null) throw new NullPointerException();
        boolean negative = text.startsWith("-");
        if (negative) text = text.substring(1);
        java.util.StringTokenizer parts = new java.util.StringTokenizer(text, ":");
        int count = parts.countTokens();
        if (count < 1) throw new IllegalArgumentException("coordinate=" + text);
        try {
            String first = parts.nextToken();
            if (count == 1) return negative ? -Double.parseDouble(first) : Double.parseDouble(first);
            int degrees = Integer.parseInt(first);
            String second = parts.nextToken();
            double minutes = count > 2 ? Integer.parseInt(second) : Double.parseDouble(second), seconds = count > 2 ? Double.parseDouble(parts.nextToken()) : 0;
            boolean end = negative && degrees == 180 && minutes == 0 && seconds == 0;
            if (degrees < 0 || degrees > 179 && !end || minutes < 0 || minutes >= 60 || seconds < 0 || seconds >= 60) throw new IllegalArgumentException("coordinate=" + text);
            double out = (degrees * 3600.0 + minutes * 60.0 + seconds) / 3600.0;
            return negative ? -out : out;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("coordinate=" + text);
        }
    }

    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) { out.writeValue(new Location(this)); }

    private Object[] all() { return new Object[] {provider, time, nanos, latitude, longitude, altitude, speed, bearing, accuracy, high, speedOff, bearingOff, level, levelOff, drift, has}; }
    public boolean equals(Object other) { return other instanceof Location && java.util.Arrays.equals(all(), ((Location) other).all()); }
    public int hashCode() { return java.util.Arrays.hashCode(all()); }
    public String toString() { return String.format(java.util.Locale.ROOT, "Location[%s %.6f,%.6f]", provider, latitude, longitude); }
}
