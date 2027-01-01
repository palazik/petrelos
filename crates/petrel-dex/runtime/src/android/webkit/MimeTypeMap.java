// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.util.HashMap;

public class MimeTypeMap {
    private static final String[] KNOWN = {"txt", "text/plain", "html", "text/html", "htm", "text/html", "css", "text/css",
        "xml", "text/xml", "csv", "text/csv", "md", "text/markdown", "png", "image/png", "jpg", "image/jpeg", "jpeg",
        "image/jpeg", "gif", "image/gif", "webp", "image/webp", "svg", "image/svg+xml", "bmp", "image/x-ms-bmp", "mp3",
        "audio/mpeg", "ogg", "audio/ogg", "wav", "audio/x-wav", "flac", "audio/flac", "m4a", "audio/mp4", "mp4",
        "video/mp4", "webm", "video/webm", "pdf", "application/pdf", "zip", "application/zip", "json",
        "application/json", "js", "application/javascript", "gpx", "application/gpx+xml", "apk",
        "application/vnd.android.package-archive",
        "log", "text/plain", "ini", "text/plain", "java", "text/x-java", "c", "text/x-csrc", "h", "text/x-chdr", "py", "text/x-python", "sh", "text/x-sh", "ics", "text/calendar", "vcf", "text/x-vcard", "rtf",
        "text/rtf", "tsv", "text/tab-separated-values", "ico", "image/x-icon", "tif", "image/tiff", "tiff", "image/tiff", "heic", "image/heic", "avif", "image/avif", "aac", "audio/aac", "opus", "audio/opus",
        "mid", "audio/midi", "midi", "audio/midi", "oga", "audio/ogg", "3gp", "video/3gpp", "mkv", "video/x-matroska", "avi", "video/x-msvideo", "mov", "video/quicktime", "mpg", "video/mpeg", "mpeg",
        "video/mpeg", "epub", "application/epub+zip", "gz", "application/gzip", "tar", "application/x-tar", "7z", "application/x-7z-compressed", "rar", "application/x-rar-compressed", "doc",
        "application/msword", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "xls", "application/vnd.ms-excel", "xlsx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "ppt", "application/vnd.ms-powerpoint", "pptx",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation", "odt", "application/vnd.oasis.opendocument.text", "ods", "application/vnd.oasis.opendocument.spreadsheet",
        "ttf", "font/ttf", "otf", "font/otf", "kml", "application/vnd.google-earth.kml+xml", "kmz", "application/vnd.google-earth.kmz", "torrent", "application/x-bittorrent"};
    private static final MimeTypeMap ONE = new MimeTypeMap();

    private final HashMap<String, String> types = new HashMap<>(), endings = new HashMap<>();

    private MimeTypeMap() {
        for (int i = 0; i < KNOWN.length; i += 2) {
            types.put(KNOWN[i], KNOWN[i + 1]);
            endings.putIfAbsent(KNOWN[i + 1], KNOWN[i]);
        }
    }

    public static MimeTypeMap getSingleton() { return ONE; }
    public String getMimeTypeFromExtension(String ending) { return ending == null ? null : types.get(ending.toLowerCase()); }
    public String getExtensionFromMimeType(String type) { return endings.get(type); }
    public boolean hasExtension(String ending) { return types.containsKey(ending); }
    public boolean hasMimeType(String type) { return endings.containsKey(type); }

    public static String getFileExtensionFromUrl(String url) {
        int end = url.length();
        for (char c : new char[] {'#', '?'}) if (url.indexOf(c) >= 0) end = Math.min(end, url.indexOf(c));
        String name = url.substring(url.lastIndexOf('/', end - 1) + 1, end);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }
}
