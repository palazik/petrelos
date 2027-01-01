// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class DisplayMetrics {
    public static final int DENSITY_LOW = 120, DENSITY_MEDIUM = 160, DENSITY_HIGH = 240, DENSITY_XHIGH = 320,
        DENSITY_XXHIGH = 480, DENSITY_XXXHIGH = 640, DENSITY_DEFAULT = 160;

    public int widthPixels, heightPixels, densityDpi;
    public float density, scaledDensity, xdpi, ydpi;

    public void setTo(DisplayMetrics other) {
        widthPixels = other.widthPixels;
        heightPixels = other.heightPixels;
        densityDpi = other.densityDpi;
        density = other.density;
        scaledDensity = other.scaledDensity;
        xdpi = other.xdpi;
        ydpi = other.ydpi;
    }

    public void setToDefaults() {
        widthPixels = petrel.Host.width();
        heightPixels = petrel.Host.height();
        density = scaledDensity = petrel.Host.density();
        densityDpi = Math.round(density * 160);
        xdpi = ydpi = densityDpi;
    }

    public boolean equals(Object other) {
        if (!(other instanceof DisplayMetrics)) return false;
        DisplayMetrics one = (DisplayMetrics) other;
        return one.widthPixels == widthPixels && one.heightPixels == heightPixels && one.density == density && one.scaledDensity == scaledDensity;
    }

    public int hashCode() { return widthPixels * heightPixels * densityDpi; }
    public String toString() { return "DisplayMetrics{density=" + density + ", width=" + widthPixels + ", height=" + heightPixels + "}"; }
}
