// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.graphics.Matrix;
import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;

/** What a camera wrote into a photo. */
public class ExifInterface {
    public static final int ORIENTATION_UNDEFINED = 0, ORIENTATION_NORMAL = 1, ORIENTATION_FLIP_HORIZONTAL = 2, ORIENTATION_ROTATE_180 = 3, ORIENTATION_FLIP_VERTICAL = 4, ORIENTATION_TRANSPOSE = 5,
        ORIENTATION_ROTATE_90 = 6, ORIENTATION_TRANSVERSE = 7, ORIENTATION_ROTATE_270 = 8, WHITEBALANCE_AUTO = 0, WHITEBALANCE_MANUAL = 1, STREAM_TYPE_FULL_IMAGE_DATA = 0, STREAM_TYPE_EXIF_DATA_ONLY = 1;
    public static final String TAG_ORIENTATION = "Orientation", TAG_DATETIME = "DateTime", TAG_DATETIME_ORIGINAL = "DateTimeOriginal", TAG_DATETIME_DIGITIZED = "DateTimeDigitized", TAG_MAKE = "Make",
        TAG_MODEL = "Model", TAG_FLASH = "Flash", TAG_IMAGE_WIDTH = "ImageWidth", TAG_IMAGE_LENGTH = "ImageLength", TAG_GPS_LATITUDE = "GPSLatitude", TAG_GPS_LONGITUDE = "GPSLongitude",
        TAG_GPS_LATITUDE_REF = "GPSLatitudeRef", TAG_GPS_LONGITUDE_REF = "GPSLongitudeRef", TAG_EXPOSURE_TIME = "ExposureTime", TAG_APERTURE = "FNumber", TAG_F_NUMBER = "FNumber", TAG_ISO = "ISOSpeedRatings",
        TAG_ISO_SPEED_RATINGS = "ISOSpeedRatings", TAG_GPS_ALTITUDE = "GPSAltitude", TAG_GPS_ALTITUDE_REF = "GPSAltitudeRef", TAG_GPS_TIMESTAMP = "GPSTimeStamp", TAG_GPS_DATESTAMP = "GPSDateStamp",
        TAG_WHITE_BALANCE = "WhiteBalance", TAG_FOCAL_LENGTH = "FocalLength", TAG_GPS_PROCESSING_METHOD = "GPSProcessingMethod", TAG_SOFTWARE = "Software", TAG_ARTIST = "Artist", TAG_COPYRIGHT = "Copyright",
        TAG_IMAGE_DESCRIPTION = "ImageDescription", TAG_USER_COMMENT = "UserComment", TAG_PIXEL_X_DIMENSION = "PixelXDimension", TAG_PIXEL_Y_DIMENSION = "PixelYDimension", TAG_SUBSEC_TIME = "SubSecTime",
        TAG_COLOR_SPACE = "ColorSpace", TAG_X_RESOLUTION = "XResolution", TAG_Y_RESOLUTION = "YResolution", TAG_RESOLUTION_UNIT = "ResolutionUnit", TAG_OFFSET_TIME = "OffsetTime",
        TAG_OFFSET_TIME_ORIGINAL = "OffsetTimeOriginal", TAG_LIGHT_SOURCE = "LightSource", TAG_METERING_MODE = "MeteringMode";

    private static final Object[] TAGS = {0x100, TAG_IMAGE_WIDTH, 0x101, TAG_IMAGE_LENGTH, 0x10e, TAG_IMAGE_DESCRIPTION, 0x10f, TAG_MAKE, 0x110, TAG_MODEL, 0x112, TAG_ORIENTATION, 0x11a, TAG_X_RESOLUTION, 0x11b,
        TAG_Y_RESOLUTION, 0x128, TAG_RESOLUTION_UNIT, 0x131, TAG_SOFTWARE, 0x132, TAG_DATETIME, 0x13b, TAG_ARTIST, 0x8298, TAG_COPYRIGHT, 0x829a, TAG_EXPOSURE_TIME, 0x829d, TAG_F_NUMBER, 0x8827,
        TAG_ISO_SPEED_RATINGS, 0x9003, TAG_DATETIME_ORIGINAL, 0x9004, TAG_DATETIME_DIGITIZED, 0x9010, TAG_OFFSET_TIME, 0x9011, TAG_OFFSET_TIME_ORIGINAL, 0x9207, TAG_METERING_MODE, 0x9208, TAG_LIGHT_SOURCE, 0x9209,
        TAG_FLASH, 0x920a, TAG_FOCAL_LENGTH, 0x9286, TAG_USER_COMMENT, 0x9290, TAG_SUBSEC_TIME, 0xa001, TAG_COLOR_SPACE, 0xa002, TAG_PIXEL_X_DIMENSION, 0xa003, TAG_PIXEL_Y_DIMENSION, 0xa403, TAG_WHITE_BALANCE},
        PLACES = {1, TAG_GPS_LATITUDE_REF, 2, TAG_GPS_LATITUDE, 3, TAG_GPS_LONGITUDE_REF, 4, TAG_GPS_LONGITUDE, 5, TAG_GPS_ALTITUDE_REF, 6, TAG_GPS_ALTITUDE, 7, TAG_GPS_TIMESTAMP, 27, TAG_GPS_PROCESSING_METHOD, 29,
            TAG_GPS_DATESTAMP};
    private static final int[] WIDE = {0, 1, 1, 2, 4, 8, 1, 1, 2, 4, 8, 4, 8};

    private final HashMap<String, String> found = new HashMap<>();
    private byte[] data;
    private int start;
    private boolean little;
    private byte[] small;

    public ExifInterface(String path) throws IOException {
        try (InputStream in = new FileInputStream(path)) { read(in, false); }
    }

    public ExifInterface(java.io.File file) throws IOException { this(file.getPath()); }
    public ExifInterface(FileDescriptor file) throws IOException { read(new FileInputStream(file), false); }
    public ExifInterface(InputStream in) throws IOException { read(in, false); }
    public ExifInterface(InputStream in, int kind) throws IOException { read(in, kind == STREAM_TYPE_EXIF_DATA_ONLY); }

    public static boolean isSupportedMimeType(String type) { return type.equalsIgnoreCase("image/jpeg") || type.equalsIgnoreCase("image/png") || type.equalsIgnoreCase("image/webp"); }

    private void read(InputStream in, boolean bare) throws IOException {
        if (in == null) throw new NullPointerException("inputStream cannot be null");
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[16384];
        for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
        data = all.toByteArray();
        try {
            if (bare) tables(data.length > 6 && data[0] == 'E' ? 6 : 0);
            else if (at(0) == 0xff && at(1) == 0xd8) jpeg();
            else if (at(0) == 'R' && at(8) == 'W') webp();
            else if (at(0) == 0x89 && at(1) == 'P') png();
        } catch (IndexOutOfBoundsException e) {
            // It ends early, and what was read so far stays.
        }
        data = null;
        if (!found.containsKey(TAG_ORIENTATION)) found.put(TAG_ORIENTATION, "0");
    }

    private int at(int i) { return data[i] & 255; }
    private int big(int i, int n) { int out = 0; for (int k = 0; k < n; k++) out = out << 8 | at(i + k); return out; }
    private int low(int i) { return at(i) | at(i + 1) << 8 | at(i + 2) << 16 | at(i + 3) << 24; }
    private boolean says(int i, String text) { for (int k = 0; k < text.length(); k++) if (at(i + k) != text.charAt(k)) return false; return true; }

    private void jpeg() {
        for (int i = 2; at(i) == 0xff; i += 2 + big(i + 2, 2)) {
            int kind = at(i + 1);
            if (kind == 0xda || kind == 0xd9) return;
            if (kind == 0xe1 && says(i + 4, "Exif\0")) tables(i + 10);
            if (kind >= 0xc0 && kind <= 0xcf && kind != 0xc4 && kind != 0xc8 && kind != 0xcc) {
                found.put(TAG_IMAGE_LENGTH, "" + big(i + 5, 2));
                found.put(TAG_IMAGE_WIDTH, "" + big(i + 7, 2));
            }
        }
    }

    private void webp() { for (int i = 12; i + 8 < data.length; i += 8 + low(i + 4) + (low(i + 4) & 1)) if (says(i, "EXIF")) tables(says(i + 8, "Exif") ? i + 14 : i + 8); }
    private void png() { for (int i = 8; i + 8 < data.length; i += 12 + big(i, 4)) if (says(i + 4, "eXIf")) tables(i + 8); }

    private int number(int i, int n) { return !little ? big(i, n) : n == 1 ? at(i) : n == 2 ? at(i) | at(i + 1) << 8 : low(i); }

    private void tables(int from) {
        start = from;
        little = at(from) == 'I';
        table(from + number(from + 4, 4), TAGS, 0);
    }

    private void table(int from, Object[] names, int depth) {
        int count = number(from, 2), offset = 0, size = 0;
        for (int i = from + 2; i < from + 2 + 12 * count; i += 12) {
            int tag = number(i, 2), type = number(i + 2, 2), many = number(i + 4, 4);
            if (tag == 0x8769 && depth < 2) { table(start + number(i + 8, 4), TAGS, depth + 1); continue; }
            if (tag == 0x8825 && depth < 2) { table(start + number(i + 8, 4), PLACES, depth + 1); continue; }
            if (tag == 0x201) offset = number(i + 8, 4);
            if (tag == 0x202) size = number(i + 8, 4);
            if (type <= 0 || type >= WIDE.length || many <= 0 || many > data.length) continue;
            for (int k = 0; k < names.length; k += 2) {
                if ((Integer) names[k] == tag) found.put((String) names[k + 1], value(WIDE[type] * many <= 4 ? i + 8 : start + number(i + 8, 4), type, many));
            }
        }
        if (offset > 0 && size > 0 && start + offset + size <= data.length) small = java.util.Arrays.copyOfRange(data, start + offset, start + offset + size);
        int next = number(from + 2 + 12 * count, 4);
        if (next != 0 && depth == 0) table(start + next, new Object[0], 1);
    }

    private String value(int from, int type, int many) {
        if (type == 2 || type == 7) {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < many && at(from + i) != 0; i++) out.append((char) at(from + i));
            return out.toString();
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < many; i++) {
            int at = from + i * WIDE[type];
            if (i > 0) out.append(',');
            if (type == 5) out.append(number(at, 4) & 0xffffffffL).append('/').append(number(at + 4, 4) & 0xffffffffL);
            else if (type == 10) out.append(number(at, 4)).append('/').append(number(at + 4, 4));
            else out.append(type == 4 ? number(at, 4) & 0xffffffffL : number(at, WIDE[type]));
        }
        return out.toString();
    }

    private static double part(String text) {
        int line = text.indexOf('/');
        return line < 0 ? Double.parseDouble(text) : Double.parseDouble(text.substring(0, line)) / Double.parseDouble(text.substring(line + 1));
    }

    public String getAttribute(String tag) {
        String out = found.get(tag);
        // A few are numbers with a comma for everybody who asks.
        return out != null && out.indexOf('/') > 0 && out.indexOf(',') < 0 && (tag.equals(TAG_EXPOSURE_TIME) || tag.equals(TAG_F_NUMBER)) ? Double.toString(part(out)) : out;
    }

    public int getAttributeInt(String tag, int or) {
        try {
            return found.containsKey(tag) ? Integer.parseInt(found.get(tag)) : or;
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public double getAttributeDouble(String tag, double or) {
        try {
            return found.containsKey(tag) ? part(found.get(tag)) : or;
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public void setAttribute(String tag, String value) { if (value == null) found.remove(tag); else found.put(tag, value); }
    public void saveAttributes() throws IOException { throw new IOException("PetrelOS cannot write into photos yet"); }
    public boolean hasAttribute(String tag) { return found.containsKey(tag); }
    public boolean hasThumbnail() { return small != null; }
    public byte[] getThumbnail() { return small; }
    public byte[] getThumbnailBytes() { return small; }
    public boolean isThumbnailCompressed() { return small != null && small.length > 1 && small[0] == -1; }
    public android.graphics.Bitmap getThumbnailBitmap() { return small == null ? null : android.graphics.BitmapFactory.decodeByteArray(small, 0, small.length); }

    private static double degrees(String text, String side) {
        String[] all = text.split(",");
        double out = part(all[0]) + part(all[1]) / 60 + part(all[2]) / 3600;
        return "S".equals(side) || "W".equals(side) ? -out : out;
    }

    public boolean getLatLong(float[] out) {
        try {
            out[0] = (float) degrees(found.get(TAG_GPS_LATITUDE), found.get(TAG_GPS_LATITUDE_REF));
            out[1] = (float) degrees(found.get(TAG_GPS_LONGITUDE), found.get(TAG_GPS_LONGITUDE_REF));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public double getAltitude(double or) {
        double height = getAttributeDouble(TAG_GPS_ALTITUDE, -1);
        return height < 0 ? or : getAttributeInt(TAG_GPS_ALTITUDE_REF, 0) == 1 ? -height : height;
    }

    private long moment(String tag, String zone) {
        String text = found.get(tag);
        if (text == null) return -1;
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("GMT" + found.getOrDefault(zone, "")));
        java.util.Date out = format.parse(text, new java.text.ParsePosition(0));
        return out == null ? -1 : out.getTime();
    }

    public long getDateTime() { return moment(TAG_DATETIME, TAG_OFFSET_TIME); }
    public long getDateTimeOriginal() { return moment(TAG_DATETIME_ORIGINAL, TAG_OFFSET_TIME_ORIGINAL); }

    public long getGpsDateTime() {
        String day = found.get(TAG_GPS_DATESTAMP), time = found.get(TAG_GPS_TIMESTAMP);
        if (day == null || time == null) return -1;
        String[] all = time.split(",");
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy:MM:dd", java.util.Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        java.util.Date out = format.parse(day, new java.text.ParsePosition(0));
        return out == null || all.length != 3 ? -1 : out.getTime() + (long) (1000 * (3600 * part(all[0]) + 60 * part(all[1]) + part(all[2])));
    }

    /** Not for apps: how the photo was held, from 1 to 8. */
    public int petrelTurn() {
        int turn = getAttributeInt(TAG_ORIENTATION, 1);
        return turn < 1 || turn > 8 ? 1 : turn;
    }

    /** Not for apps: what puts such a photo upright. */
    public static Matrix petrelMatrix(int turn) {
        Matrix out = new Matrix();
        if (turn == 2 || turn == 4 || turn == 5 || turn == 7) out.postScale(-1, 1);
        if (turn == 3 || turn == 4) out.postRotate(180);
        if (turn == 6 || turn == 7) out.postRotate(90);
        if (turn == 5 || turn == 8) out.postRotate(270);
        return out;
    }
}
