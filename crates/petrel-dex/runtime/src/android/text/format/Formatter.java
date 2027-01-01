// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.format;

import android.content.Context;
import android.content.res.Resources;
import java.util.Locale;

public final class Formatter {
    public static final int FLAG_SHORTER = 1, FLAG_CALCULATE_ROUNDED = 2, FLAG_SI_UNITS = 4, FLAG_IEC_UNITS = 8;

    public static class BytesResult {
        public final String value, units, unitsContentDescription;
        public final long roundedBytes;

        public BytesResult(String value, String units, String unitsContentDescription, long roundedBytes) {
            this.value = value;
            this.units = units;
            this.unitsContentDescription = unitsContentDescription;
            this.roundedBytes = roundedBytes;
        }
    }

    private static final String[] UNITS = {"B", "kB", "MB", "GB", "TB", "PB"};

    public static String formatFileSize(Context context, long bytes) { return formatFileSize(context, bytes, FLAG_SI_UNITS); }

    public static String formatFileSize(Context context, long bytes, int flags) {
        if (context == null) return "";
        BytesResult out = formatBytes(context.getResources(), bytes, flags);
        return out.value + " " + out.units;
    }

    public static String formatShortFileSize(Context context, long bytes) { return formatFileSize(context, bytes, FLAG_SI_UNITS | FLAG_SHORTER); }

    public static BytesResult formatBytes(Resources res, long bytes, int flags) {
        int unit = (flags & FLAG_IEC_UNITS) != 0 ? 1024 : 1000, at = 0;
        float value = Math.abs(bytes);
        long times = 1;
        while (value > 900 && at < 5) {
            value /= unit;
            times *= unit;
            at++;
        }
        int digits = times == 1 || value >= 100 ? 0 : value < 1 ? 2 : value < 10 ? (flags & FLAG_SHORTER) != 0 ? 1 : 2 : (flags & FLAG_SHORTER) != 0 ? 0 : 2;
        String text = String.format(Locale.getDefault(), "%." + digits + "f", bytes < 0 ? -value : value);
        double round = Math.pow(10, digits);
        long rounded = (flags & FLAG_CALCULATE_ROUNDED) == 0 ? 0 : (long) (Math.round(value * round) / round * times) * (bytes < 0 ? -1 : 1);
        return new BytesResult(text, UNITS[at], UNITS[at], rounded);
    }

    @Deprecated
    public static String formatIpAddress(int address) { return (address & 255) + "." + (address >> 8 & 255) + "." + (address >> 16 & 255) + "." + (address >>> 24); }

    /** The two largest units. */
    public static String formatShortElapsedTime(Context context, long millis) {
        long all = millis / 1000, days = all / 86400, hours = all / 3600 % 24, minutes = all / 60 % 60, seconds = all % 60;
        if (days >= 2) return (days + (hours + 12) / 24) + " days";
        if (days > 0) return "1 day, " + hours + " hr";
        if (hours >= 2) return (hours + (minutes + 30) / 60) + " hr";
        if (hours > 0) return "1 hr, " + minutes + " min";
        if (minutes >= 2) return (minutes + (seconds + 30) / 60) + " min";
        return minutes > 0 ? "1 min, " + seconds + " sec" : seconds + " sec";
    }

    public static String formatShortElapsedTimeRoundingUpToMinutes(Context context, long millis) {
        long minutes = (millis + 59999) / 60000;
        return minutes <= 1 ? minutes + " min" : formatShortElapsedTime(context, minutes * 60000);
    }
}
