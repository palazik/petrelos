// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.util.HashMap;

public class MimeTypeMap {
    private static final MimeTypeMap ONE = new MimeTypeMap();
    private static final String[] KNOWN = {"txt", "text/plain", "html", "text/html", "htm", "text/html", "css", "text/css",
        "xml", "text/xml", "csv", "text/csv", "md", "text/markdown", "png", "image/png", "jpg", "image/jpeg", "jpeg",
        "image/jpeg", "gif", "image/gif", "webp", "image/webp", "svg", "image/svg+xml", "bmp", "image/x-ms-bmp", "mp3",
        "audio/mpeg", "ogg", "audio/ogg", "wav", "audio/x-wav", "flac", "audio/flac", "m4a", "audio/mp4", "mp4",
        "video/mp4", "webm", "video/webm", "pdf", "application/pdf", "zip", "application/zip", "json",
        "application/json", "js", "application/javascript", "gpx", "application/gpx+xml", "apk",
        "application/vnd.android.package-archive"};

    private final HashMap<String, String> types = new HashMap<>(), endings = new HashMap<>();

    private MimeTypeMap() {
        for (int i = 0; i < KNOWN.length; i += 2) {
            types.put(KNOWN[i], KNOWN[i + 1]);
            endings.putIfAbsent(KNOWN[i + 1], KNOWN[i]);
        }
    }

    public static MimeTypeMap getSingleton() { return ONE; }
    public String getMimeTypeFromExtension(String ending) { return types.get(ending.toLowerCase()); }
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
