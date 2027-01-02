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
    public static final String TAG_APERTURE = "FNumber", TAG_APERTURE_VALUE = "ApertureValue", TAG_ARTIST = "Artist", TAG_BITS_PER_SAMPLE = "BitsPerSample", TAG_BRIGHTNESS_VALUE = "BrightnessValue",
        TAG_CFA_PATTERN = "CFAPattern", TAG_COLOR_SPACE = "ColorSpace", TAG_COMPONENTS_CONFIGURATION = "ComponentsConfiguration", TAG_COMPRESSED_BITS_PER_PIXEL = "CompressedBitsPerPixel",
        TAG_COMPRESSION = "Compression", TAG_CONTRAST = "Contrast", TAG_COPYRIGHT = "Copyright", TAG_CUSTOM_RENDERED = "CustomRendered", TAG_DATETIME = "DateTime",
        TAG_DATETIME_DIGITIZED = "DateTimeDigitized", TAG_DATETIME_ORIGINAL = "DateTimeOriginal", TAG_DEFAULT_CROP_SIZE = "DefaultCropSize",
        TAG_DEVICE_SETTING_DESCRIPTION = "DeviceSettingDescription", TAG_DIGITAL_ZOOM_RATIO = "DigitalZoomRatio", TAG_DNG_VERSION = "DNGVersion", TAG_EXIF_VERSION = "ExifVersion",
        TAG_EXPOSURE_BIAS_VALUE = "ExposureBiasValue", TAG_EXPOSURE_INDEX = "ExposureIndex", TAG_EXPOSURE_MODE = "ExposureMode", TAG_EXPOSURE_PROGRAM = "ExposureProgram",
        TAG_EXPOSURE_TIME = "ExposureTime", TAG_FILE_SOURCE = "FileSource", TAG_FLASH = "Flash", TAG_FLASHPIX_VERSION = "FlashpixVersion", TAG_FLASH_ENERGY = "FlashEnergy",
        TAG_FOCAL_LENGTH = "FocalLength", TAG_FOCAL_LENGTH_IN_35MM_FILM = "FocalLengthIn35mmFilm", TAG_FOCAL_PLANE_RESOLUTION_UNIT = "FocalPlaneResolutionUnit",
        TAG_FOCAL_PLANE_X_RESOLUTION = "FocalPlaneXResolution", TAG_FOCAL_PLANE_Y_RESOLUTION = "FocalPlaneYResolution", TAG_F_NUMBER = "FNumber", TAG_GAIN_CONTROL = "GainControl",
        TAG_GPS_ALTITUDE = "GPSAltitude", TAG_GPS_ALTITUDE_REF = "GPSAltitudeRef", TAG_GPS_AREA_INFORMATION = "GPSAreaInformation", TAG_GPS_DATESTAMP = "GPSDateStamp",
        TAG_GPS_DEST_BEARING = "GPSDestBearing", TAG_GPS_DEST_BEARING_REF = "GPSDestBearingRef", TAG_GPS_DEST_DISTANCE = "GPSDestDistance",
        TAG_GPS_DEST_DISTANCE_REF = "GPSDestDistanceRef", TAG_GPS_DEST_LATITUDE = "GPSDestLatitude", TAG_GPS_DEST_LATITUDE_REF = "GPSDestLatitudeRef",
        TAG_GPS_DEST_LONGITUDE = "GPSDestLongitude", TAG_GPS_DEST_LONGITUDE_REF = "GPSDestLongitudeRef", TAG_GPS_DIFFERENTIAL = "GPSDifferential", TAG_GPS_DOP = "GPSDOP",
        TAG_GPS_IMG_DIRECTION = "GPSImgDirection", TAG_GPS_IMG_DIRECTION_REF = "GPSImgDirectionRef", TAG_GPS_LATITUDE = "GPSLatitude", TAG_GPS_LATITUDE_REF = "GPSLatitudeRef",
        TAG_GPS_LONGITUDE = "GPSLongitude", TAG_GPS_LONGITUDE_REF = "GPSLongitudeRef", TAG_GPS_MAP_DATUM = "GPSMapDatum", TAG_GPS_MEASURE_MODE = "GPSMeasureMode",
        TAG_GPS_PROCESSING_METHOD = "GPSProcessingMethod", TAG_GPS_SATELLITES = "GPSSatellites", TAG_GPS_SPEED = "GPSSpeed", TAG_GPS_SPEED_REF = "GPSSpeedRef",
        TAG_GPS_STATUS = "GPSStatus", TAG_GPS_TIMESTAMP = "GPSTimeStamp", TAG_GPS_TRACK = "GPSTrack", TAG_GPS_TRACK_REF = "GPSTrackRef", TAG_GPS_VERSION_ID = "GPSVersionID",
        TAG_IMAGE_DESCRIPTION = "ImageDescription", TAG_IMAGE_LENGTH = "ImageLength", TAG_IMAGE_UNIQUE_ID = "ImageUniqueID", TAG_IMAGE_WIDTH = "ImageWidth",
        TAG_INTEROPERABILITY_INDEX = "InteroperabilityIndex", TAG_ISO = "ISOSpeedRatings", TAG_ISO_SPEED_RATINGS = "ISOSpeedRatings",
        TAG_JPEG_INTERCHANGE_FORMAT = "JPEGInterchangeFormat", TAG_JPEG_INTERCHANGE_FORMAT_LENGTH = "JPEGInterchangeFormatLength", TAG_LIGHT_SOURCE = "LightSource", TAG_MAKE = "Make",
        TAG_MAKER_NOTE = "MakerNote", TAG_MAX_APERTURE_VALUE = "MaxApertureValue", TAG_METERING_MODE = "MeteringMode", TAG_MODEL = "Model", TAG_OECF = "OECF",
        TAG_OFFSET_TIME = "OffsetTime", TAG_OFFSET_TIME_DIGITIZED = "OffsetTimeDigitized", TAG_OFFSET_TIME_ORIGINAL = "OffsetTimeOriginal", TAG_ORIENTATION = "Orientation",
        TAG_PHOTOMETRIC_INTERPRETATION = "PhotometricInterpretation", TAG_PIXEL_X_DIMENSION = "PixelXDimension", TAG_PIXEL_Y_DIMENSION = "PixelYDimension",
        TAG_PLANAR_CONFIGURATION = "PlanarConfiguration", TAG_PRIMARY_CHROMATICITIES = "PrimaryChromaticities", TAG_REFERENCE_BLACK_WHITE = "ReferenceBlackWhite",
        TAG_RELATED_SOUND_FILE = "RelatedSoundFile", TAG_RESOLUTION_UNIT = "ResolutionUnit", TAG_ROWS_PER_STRIP = "RowsPerStrip", TAG_SAMPLES_PER_PIXEL = "SamplesPerPixel",
        TAG_SATURATION = "Saturation", TAG_SCENE_CAPTURE_TYPE = "SceneCaptureType", TAG_SCENE_TYPE = "SceneType", TAG_SENSING_METHOD = "SensingMethod", TAG_SHARPNESS = "Sharpness",
        TAG_SHUTTER_SPEED_VALUE = "ShutterSpeedValue", TAG_SOFTWARE = "Software", TAG_SPATIAL_FREQUENCY_RESPONSE = "SpatialFrequencyResponse",
        TAG_SPECTRAL_SENSITIVITY = "SpectralSensitivity", TAG_STRIP_BYTE_COUNTS = "StripByteCounts", TAG_STRIP_OFFSETS = "StripOffsets", TAG_SUBJECT_AREA = "SubjectArea",
        TAG_SUBJECT_DISTANCE = "SubjectDistance", TAG_SUBJECT_DISTANCE_RANGE = "SubjectDistanceRange", TAG_SUBJECT_LOCATION = "SubjectLocation", TAG_SUBSEC_TIME = "SubSecTime",
        TAG_SUBSEC_TIME_DIG = "SubSecTimeDigitized", TAG_SUBSEC_TIME_DIGITIZED = "SubSecTimeDigitized", TAG_SUBSEC_TIME_ORIG = "SubSecTimeOriginal",
        TAG_SUBSEC_TIME_ORIGINAL = "SubSecTimeOriginal", TAG_THUMBNAIL_IMAGE_LENGTH = "ThumbnailImageLength", TAG_THUMBNAIL_IMAGE_WIDTH = "ThumbnailImageWidth",
        TAG_THUMBNAIL_ORIENTATION = "ThumbnailOrientation", TAG_TRANSFER_FUNCTION = "TransferFunction", TAG_USER_COMMENT = "UserComment", TAG_WHITE_BALANCE = "WhiteBalance",
        TAG_WHITE_POINT = "WhitePoint", TAG_XMP = "Xmp", TAG_X_RESOLUTION = "XResolution", TAG_Y_CB_CR_COEFFICIENTS = "YCbCrCoefficients", TAG_Y_CB_CR_POSITIONING = "YCbCrPositioning",
        TAG_Y_CB_CR_SUB_SAMPLING = "YCbCrSubSampling", TAG_Y_RESOLUTION = "YResolution";

    /** What is where, as the standard says: the number of a tag, how its value is written, and its name. */
    private static final String MAIN = "100 4 ImageWidth|101 4 ImageLength|102 3 BitsPerSample|103 3 Compression|106 3 PhotometricInterpretation|10e 2 ImageDescription|10f 2 Make|110 2 Model|112 3 Orientation|"
        + "115 3 SamplesPerPixel|11a 5 XResolution|11b 5 YResolution|11c 3 PlanarConfiguration|128 3 ResolutionUnit|12d 3 TransferFunction|131 2 Software|132 2 DateTime|"
        + "13b 2 Artist|13e 5 WhitePoint|13f 5 PrimaryChromaticities|211 5 YCbCrCoefficients|212 3 YCbCrSubSampling|213 3 YCbCrPositioning|214 5 ReferenceBlackWhite|"
        + "8298 2 Copyright";
    private static final String MORE = "829a 5 ExposureTime|829d 5 FNumber|8822 3 ExposureProgram|8824 2 SpectralSensitivity|8827 3 ISOSpeedRatings|8828 7 OECF|9000 7 ExifVersion|9003 2 DateTimeOriginal|"
        + "9004 2 DateTimeDigitized|9010 2 OffsetTime|9011 2 OffsetTimeOriginal|9012 2 OffsetTimeDigitized|9101 7 ComponentsConfiguration|9102 5 CompressedBitsPerPixel|"
        + "9201 10 ShutterSpeedValue|9202 5 ApertureValue|9203 10 BrightnessValue|9204 10 ExposureBiasValue|9205 5 MaxApertureValue|9206 5 SubjectDistance|9207 3 MeteringMode|"
        + "9208 3 LightSource|9209 3 Flash|920a 5 FocalLength|9214 3 SubjectArea|927c 7 MakerNote|9286 7 UserComment|9290 2 SubSecTime|9291 2 SubSecTimeOriginal|"
        + "9292 2 SubSecTimeDigitized|a000 7 FlashpixVersion|a001 3 ColorSpace|a002 4 PixelXDimension|a003 4 PixelYDimension|a004 2 RelatedSoundFile|a20b 5 FlashEnergy|"
        + "a20c 7 SpatialFrequencyResponse|a20e 5 FocalPlaneXResolution|a20f 5 FocalPlaneYResolution|a210 3 FocalPlaneResolutionUnit|a214 3 SubjectLocation|a215 5 ExposureIndex|"
        + "a217 3 SensingMethod|a300 7 FileSource|a301 7 SceneType|a302 7 CFAPattern|a401 3 CustomRendered|a402 3 ExposureMode|a403 3 WhiteBalance|a404 5 DigitalZoomRatio|"
        + "a405 3 FocalLengthIn35mmFilm|a406 3 SceneCaptureType|a407 3 GainControl|a408 3 Contrast|a409 3 Saturation|a40a 3 Sharpness|a40b 7 DeviceSettingDescription|"
        + "a40c 3 SubjectDistanceRange|a420 2 ImageUniqueID";
    private static final String PLACES = "0 1 GPSVersionID|1 2 GPSLatitudeRef|2 5 GPSLatitude|3 2 GPSLongitudeRef|4 5 GPSLongitude|5 1 GPSAltitudeRef|6 5 GPSAltitude|7 5 GPSTimeStamp|8 2 GPSSatellites|"
        + "9 2 GPSStatus|a 2 GPSMeasureMode|b 5 GPSDOP|c 2 GPSSpeedRef|d 5 GPSSpeed|e 2 GPSTrackRef|f 5 GPSTrack|10 2 GPSImgDirectionRef|11 5 GPSImgDirection|12 2 GPSMapDatum|"
        + "13 2 GPSDestLatitudeRef|14 5 GPSDestLatitude|15 2 GPSDestLongitudeRef|16 5 GPSDestLongitude|17 2 GPSDestBearingRef|18 5 GPSDestBearing|19 2 GPSDestDistanceRef|"
        + "1a 5 GPSDestDistance|1b 7 GPSProcessingMethod|1c 7 GPSAreaInformation|1d 2 GPSDateStamp|1e 3 GPSDifferential";

    static final class Tag {
        /** 0 is the first table, 1 the one of the camera, and 2 the one of the place. */
        final int code, type, table;
        final String name;
        Tag(String text, int table) { String[] parts = text.split(" "); code = Integer.parseInt(parts[0], 16); type = Integer.parseInt(parts[1]); name = parts[2]; this.table = table; }
    }

    static final HashMap<String, Tag> TAGS = new HashMap<>();
    private static final HashMap<Integer, Tag> CODES = new HashMap<>();
    static {
        String[] all = {MAIN, MORE, PLACES};
        for (int table = 0; table < all.length; table++) {
            for (String one : all[table].split("\\|")) {
                Tag tag = new Tag(one, table);
                TAGS.put(tag.name, tag);
                CODES.put(tag.code | (table == 2 ? 1 << 16 : 0), tag);
            }
        }
    }
    static final int[] WIDE = {0, 1, 1, 2, 4, 8, 1, 1, 2, 4, 8, 4, 8};

    private final HashMap<String, String> found = new HashMap<>();
    /** What the app has changed since, where null takes something away. */
    private final HashMap<String, String> changed = new HashMap<>();
    private final HashMap<String, long[]> ranges = new HashMap<>();
    private final HashMap<String, byte[]> raw = new HashMap<>();
    private String path;
    private FileDescriptor file;
    private long[] smallRange;
    private byte[] data;
    private int start;
    private boolean little;
    private byte[] small;

    public ExifInterface(String path) throws IOException {
        if (path == null) throw new NullPointerException("filename cannot be null");
        this.path = path;
        try (InputStream in = new FileInputStream(path)) { read(in, false); }
    }

    public ExifInterface(java.io.File file) throws IOException { this(file.getPath()); }

    public ExifInterface(FileDescriptor file) throws IOException {
        if (file == null) throw new NullPointerException("fileDescriptor cannot be null");
        this.file = file;
        FileInputStream in = new FileInputStream(file);
        in.getChannel().position(0);
        read(in, false);
    }

    public ExifInterface(InputStream in) throws IOException { read(in, false); }
    public ExifInterface(InputStream in, int kind) throws IOException { read(in, kind == STREAM_TYPE_EXIF_DATA_ONLY); }

    public static boolean isSupportedMimeType(String type) { return type.equalsIgnoreCase("image/jpeg") || type.equalsIgnoreCase("image/png") || type.equalsIgnoreCase("image/webp"); }

    private static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[16384];
        for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
        return all.toByteArray();
    }

    private void read(InputStream in, boolean bare) throws IOException {
        if (in == null) throw new NullPointerException("inputStream cannot be null");
        read(all(in), bare);
    }

    private void read(byte[] bytes, boolean bare) {
        data = bytes;
        try {
            if (bare) tables(data.length > 6 && data[0] == 'E' ? 6 : 0);
            else if (at(0) == 0xff && at(1) == 0xd8) jpeg();
            else if (at(0) == 'R' && at(8) == 'W') webp();
            else if (at(0) == 0x89 && at(1) == 'P') png();
        } catch (IndexOutOfBoundsException e) {
            // It ends early, and what was read so far stays.
        }
        data = null;
        if (found.containsKey(TAG_DATETIME_ORIGINAL)) found.putIfAbsent(TAG_DATETIME, found.get(TAG_DATETIME_ORIGINAL));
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
        table(from + number(from + 4, 4), 0, 0);
    }

    /** `kind` is 0 for everything about the photo, 1 for the place, and 2 for the small picture. */
    private void table(int from, int kind, int depth) {
        int count = number(from, 2), offset = 0, size = 0;
        for (int i = from + 2; i < from + 2 + 12 * count; i += 12) {
            int tag = number(i, 2), type = number(i + 2, 2), many = number(i + 4, 4);
            if (tag == 0x8769 && depth < 2) { table(start + number(i + 8, 4), 0, depth + 1); continue; }
            if (tag == 0x8825 && depth < 2) { table(start + number(i + 8, 4), 1, depth + 1); continue; }
            if (tag == 0x201) offset = number(i + 8, 4);
            if (tag == 0x202) size = number(i + 8, 4);
            if (type <= 0 || type >= WIDE.length || many <= 0 || many > data.length) continue;
            Tag known = CODES.get(tag | (kind & 1) << 16);
            // The small picture has its own size, and only fills in what nobody has said of the large one.
            if (known == null || kind == 2 && (found.containsKey(known.name) || tag == 0x100 || tag == 0x101 || tag == 0x112)) continue;
            int at = WIDE[type] * many <= 4 ? i + 8 : start + number(i + 8, 4);
            found.put(known.name, value(at, type, many));
            ranges.put(known.name, new long[] {at, WIDE[type] * many});
            raw.put(known.name, java.util.Arrays.copyOfRange(data, at, at + WIDE[type] * many));
        }
        if (offset > 0 && size > 0 && start + offset + size <= data.length) {
            small = java.util.Arrays.copyOfRange(data, start + offset, start + offset + size);
            smallRange = new long[] {start + offset, size};
        }
        int next = number(from + 2 + 12 * count, 4);
        if (next != 0 && depth == 0) table(start + next, 2, 1);
    }

    private String value(int from, int type, int many) {
        if (type == 2 || type == 7) {
            StringBuilder out = new StringBuilder();
            // Some begin with the name of their letters.
            int first = type == 7 && many >= 8 && says(from, ExifWriter.PLAIN) ? 8 : 0;
            for (int i = first; i < many && at(from + i) != 0; i++) out.append(at(from + i) < 32 ? '?' : (char) at(from + i));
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
        if (out == null || out.indexOf('/') < 0) return out;
        try {
            if (tag.equals(TAG_GPS_TIMESTAMP)) {
                String[] all = out.split(",");
                return all.length != 3 ? null : String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", (int) part(all[0]), (int) part(all[1]), (int) part(all[2]));
            }
            // A few are numbers with a comma for everybody who asks.
            return ExifWriter.COMMAS.contains(tag) ? Double.toString(part(out)) : out;
        } catch (NumberFormatException e) {
            return null;
        }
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

    public void setAttribute(String tag, String value) {
        if (tag == null) throw new NullPointerException("tag shouldn't be null");
        Tag known = TAGS.get(tag);
        if (known == null) return;
        if (value != null) {
            try {
                value = ExifWriter.tidy(known, value);
            } catch (NumberFormatException e) {
                android.util.Log.w("ExifInterface", "Given tag (" + tag + ") value didn't match with one of expected formats: " + value);
                return;
            }
        }
        changed.put(tag, value);
        if (value == null) found.remove(tag);
        else found.put(tag, value);
        ranges.remove(tag);
        raw.remove(tag);
    }

    /** Writes what the app has changed. Everything else in the file stays as it is. */
    public void saveAttributes() throws IOException {
        if (path == null && file == null) throw new IOException("ExifInterface does not support saving attributes for the current input.");
        byte[] old;
        if (path != null) {
            try (InputStream in = new FileInputStream(path)) { old = all(in); }
        } else {
            FileInputStream in = new FileInputStream(file);
            in.getChannel().position(0);
            old = all(in);
        }
        byte[] now = ExifWriter.write(old, changed);
        if (path != null) replace(now);
        else {
            java.nio.channels.FileChannel out = new java.io.FileOutputStream(file).getChannel();
            out.position(0);
            for (java.nio.ByteBuffer left = java.nio.ByteBuffer.wrap(now); left.hasRemaining(); ) out.write(left);
            out.truncate(now.length);
        }
        changed.clear();
        found.clear();
        ranges.clear();
        raw.clear();
        small = null;
        smallRange = null;
        read(now, false);
    }

    /** A photo is never half written: the new one takes the place of the old one when it is whole. */
    private void replace(byte[] now) throws IOException {
        java.io.File old = new java.io.File(path), next = new java.io.File(path + ".new");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(next)) { out.write(now); }
        if (next.renameTo(old)) return;
        next.delete();
        throw new IOException("The photo could not be replaced");
    }

    public long[] getAttributeRange(String tag) { if (tag == null) throw new NullPointerException("tag shouldn't be null"); return ranges.get(tag); }
    public byte[] getAttributeBytes(String tag) { if (tag == null) throw new NullPointerException("tag shouldn't be null"); return raw.get(tag); }
    public long[] getThumbnailRange() { return smallRange; }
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
    public long getDateTimeDigitized() { return moment(TAG_DATETIME_DIGITIZED, TAG_OFFSET_TIME_DIGITIZED); }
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
