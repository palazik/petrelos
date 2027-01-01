// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

public class Location implements Parcelable {
    public static final int FORMAT_DEGREES = 0, FORMAT_MINUTES = 1, FORMAT_SECONDS = 2;
    public static final Parcelable.Creator<Location> CREATOR = new Parcelable.Creator<Location>() {
        public Location createFromParcel(Parcel in) {
            Location out = new Location(in.readString());
            out.time = in.readLong();
            out.nanos = in.readLong();
            out.latitude = in.readDouble();
            out.longitude = in.readDouble();
            out.altitude = in.readDouble();
            out.speed = in.readFloat();
            out.bearing = in.readFloat();
            out.accuracy = in.readFloat();
            out.has = in.readInt();
            return out;
        }

        public Location[] newArray(int size) { return new Location[size]; }
    };
    private String provider;
    private long time, nanos;
    private double latitude, longitude, altitude;
    private float speed, bearing, accuracy;
    private int has;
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
        has = from.has;
        extras = from.extras;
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
    public Bundle getExtras() { return extras; }
    public void setExtras(Bundle extras) { this.extras = extras; }
    public boolean isFromMockProvider() { return false; }
    public boolean isMock() { return false; }

    /** The way on a round earth: how far, and where to at both ends. */
    public static void distanceBetween(double lat1, double lon1, double lat2, double lon2, float[] out) {
        double a = Math.toRadians(lat1), b = Math.toRadians(lat2), d = Math.toRadians(lon2 - lon1);
        double half = Math.pow(Math.sin((b - a) / 2), 2) + Math.cos(a) * Math.cos(b) * Math.pow(Math.sin(d / 2), 2);
        out[0] = (float) (2 * 6371008.8 * Math.asin(Math.min(1, Math.sqrt(half))));
        if (out.length > 1) out[1] = (float) Math.toDegrees(Math.atan2(Math.sin(d) * Math.cos(b), Math.cos(a) * Math.sin(b) - Math.sin(a) * Math.cos(b) * Math.cos(d)));
        if (out.length > 2) out[2] = (float) Math.toDegrees(Math.atan2(Math.sin(d) * Math.cos(a), -Math.sin(a) * Math.cos(b) + Math.cos(a) * Math.sin(b) * Math.cos(d)));
    }

    public float distanceTo(Location to) { float[] out = new float[1]; distanceBetween(latitude, longitude, to.latitude, to.longitude, out); return out[0]; }
    public float bearingTo(Location to) { float[] out = new float[2]; distanceBetween(latitude, longitude, to.latitude, to.longitude, out); return out[1]; }

    public static String convert(double value, int format) {
        if (format == FORMAT_DEGREES) return Double.toString(value);
        double rest = Math.abs(value);
        int degrees = (int) rest;
        rest = (rest - degrees) * 60;
        String out = (value < 0 ? "-" : "") + degrees + ":";
        if (format == FORMAT_MINUTES) return out + rest;
        int minutes = (int) rest;
        return out + minutes + ":" + (rest - minutes) * 60;
    }

    public static double convert(String text) {
        String[] parts = text.replace("-", "").split(":");
        double out = 0, unit = 1;
        for (String part : parts) {
            out += Double.parseDouble(part) / unit;
            unit *= 60;
        }
        return text.startsWith("-") ? -out : out;
    }

    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(provider);
        out.writeLong(time);
        out.writeLong(nanos);
        out.writeDouble(latitude);
        out.writeDouble(longitude);
        out.writeDouble(altitude);
        out.writeFloat(speed);
        out.writeFloat(bearing);
        out.writeFloat(accuracy);
        out.writeInt(has);
    }

    public String toString() { return "Location[" + provider + " " + latitude + "," + longitude + "]"; }
}
