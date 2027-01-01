// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.TreeSet;
import petrel.Host;

/** The files that an app brings along. */
public final class AssetManager implements AutoCloseable {
    public static final int ACCESS_UNKNOWN = 0, ACCESS_RANDOM = 1, ACCESS_STREAMING = 2, ACCESS_BUFFER = 3;

    /** What `open` gives. */
    public final class AssetInputStream extends ByteArrayInputStream {
        private AssetInputStream(byte[] bytes) {
            super(bytes);
        }

        public final int getAssetInt() { return 0; }
    }

    public InputStream open(String name) throws IOException { return open(name, ACCESS_STREAMING); }
    public InputStream open(String name, int mode) throws IOException { return openNonAsset("assets/" + plain(name)); }
    public InputStream openNonAsset(String name) throws IOException { return openNonAsset(0, name, ACCESS_STREAMING); }
    public InputStream openNonAsset(String name, int mode) throws IOException { return openNonAsset(0, name, mode); }
    public InputStream openNonAsset(int cookie, String name) throws IOException { return openNonAsset(cookie, name, ACCESS_STREAMING); }

    public InputStream openNonAsset(int cookie, String name, int mode) throws IOException {
        byte[] bytes = Host.packed(name);
        if (bytes == null) throw new FileNotFoundException(name);
        return new AssetInputStream(bytes);
    }

    private static String plain(String name) {
        if (name == null) throw new NullPointerException("fileName");
        while (name.contains("//")) name = name.replace("//", "/");
        return name.startsWith("./") ? name.substring(2) : name;
    }

    public AssetFileDescriptor openFd(String name) throws IOException { return openNonAssetFd("assets/" + plain(name)); }
    public AssetFileDescriptor openNonAssetFd(int cookie, String name) throws IOException { return openNonAssetFd(name); }

    public AssetFileDescriptor openNonAssetFd(String name) throws IOException {
        java.io.File file = new java.io.File("apk:" + name);
        android.os.ParcelFileDescriptor open = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
        return new AssetFileDescriptor(open, 0, file.length());
    }

    public XmlResourceParser openXmlResourceParser(String name) throws IOException { return openXmlResourceParser(0, name); }

    public XmlResourceParser openXmlResourceParser(int cookie, String name) throws IOException {
        if (Host.packed(name) == null) throw new FileNotFoundException(name);
        return petrel.BlockParser.open(name);
    }

    public String[] list(String path) throws IOException {
        path = plain(path);
        while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        String start = path.isEmpty() ? "assets/" : "assets/" + path + "/";
        TreeSet<String> names = new TreeSet<>();
        for (String name : Host.packedNames(start)) {
            int end = name.indexOf('/', start.length());
            String part = name.substring(start.length(), end < 0 ? name.length() : end);
            if (!part.isEmpty()) names.add(part);
        }
        return names.toArray(new String[0]);
    }

    public String[] getLocales() { return new String[] {"", "en", "en-US"}; }
    public void close() {}
}
