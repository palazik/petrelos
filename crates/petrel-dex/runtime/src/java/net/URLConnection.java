// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class URLConnection {
    protected URL url;
    protected boolean connected, doInput = true, doOutput, useCaches = true;
    private int connectTimeout, readTimeout;

    protected URLConnection(URL url) {
        this.url = url;
    }

    public void connect() throws IOException {
        if (!url.getProtocol().equals("file")) throw new UnknownHostException("There is no network for apps: " + url.getHost());
    }

    public InputStream getInputStream() throws IOException {
        connect();
        return new FileInputStream(new File(URLDecoder.petrelDecode(url.getPath(), false)));
    }

    public OutputStream getOutputStream() throws IOException {
        connect();
        throw new ProtocolException("cannot write to a file URL");
    }

    public URL getURL() { return url; }
    public void setConnectTimeout(int millis) { connectTimeout = millis; }
    public int getConnectTimeout() { return connectTimeout; }
    public void setReadTimeout(int millis) { readTimeout = millis; }
    public int getReadTimeout() { return readTimeout; }
    public void setDoInput(boolean on) { doInput = on; }
    public void setDoOutput(boolean on) { doOutput = on; }
    public void setUseCaches(boolean on) { useCaches = on; }
    public void setDefaultUseCaches(boolean on) {}
    public void setAllowUserInteraction(boolean on) {}
    public void setIfModifiedSince(long time) {}
    public void setRequestProperty(String key, String value) {}
    public void addRequestProperty(String key, String value) {}
    public String getRequestProperty(String key) { return null; }
    public String getHeaderField(String name) { return null; }
    public int getHeaderFieldInt(String name, int or) { return or; }
    public Map<String, List<String>> getHeaderFields() { return Collections.emptyMap(); }
    public int getContentLength() { return -1; }
    public long getContentLengthLong() { return -1; }
    public String getContentType() { return null; }
    public String getContentEncoding() { return null; }
    public long getLastModified() { return 0; }
    public long getDate() { return 0; }

    public static String guessContentTypeFromName(String name) {
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.') + 1));
    }
}
