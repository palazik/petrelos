// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public final class URLUtil {
    private static boolean starts(String url, String with) { return url != null && url.regionMatches(true, 0, with, 0, with.length()); }
    public static boolean isAssetUrl(String url) { return starts(url, "file:///android_asset/"); }
    public static boolean isResourceUrl(String url) { return starts(url, "file:///android_res/"); }
    public static boolean isFileUrl(String url) { return starts(url, "file:") && !isAssetUrl(url); }
    public static boolean isAboutUrl(String url) { return starts(url, "about:"); }
    public static boolean isDataUrl(String url) { return starts(url, "data:"); }
    public static boolean isJavaScriptUrl(String url) { return starts(url, "javascript:"); }
    public static boolean isHttpUrl(String url) { return starts(url, "http://"); }
    public static boolean isHttpsUrl(String url) { return starts(url, "https://"); }
    public static boolean isNetworkUrl(String url) { return isHttpUrl(url) || isHttpsUrl(url); }
    public static boolean isContentUrl(String url) { return starts(url, "content:"); }
    public static boolean isValidUrl(String url) { return isAssetUrl(url) || isFileUrl(url) || isAboutUrl(url) || isNetworkUrl(url) || isJavaScriptUrl(url) || isContentUrl(url); }

    /** Makes an address of what somebody has typed. */
    public static String guessUrl(String text) {
        text = text.trim();
        if (text.isEmpty() || isValidUrl(text) || isDataUrl(text)) return text;
        return "http://" + (text.indexOf('.') < 0 ? "www." + text + ".com" : text) + (text.indexOf('/') < 0 ? "/" : "");
    }

    public static String guessFileName(String url, String how, String type) {
        String name = null;
        if (how != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("filename\\s*=\\s*\"?([^\";]+)\"?", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(how);
            if (m.find()) name = m.group(1);
        }
        if (name == null && url != null) name = android.net.Uri.parse(url).getLastPathSegment();
        if (name == null || name.isEmpty()) name = "downloadfile";
        name = name.substring(name.lastIndexOf('/') + 1);
        if (name.indexOf('.') < 0) {
            String end = MimeTypeMap.getSingleton().getExtensionFromMimeType(type);
            name += "." + (end == null ? "bin" : end);
        }
        return name;
    }
}
