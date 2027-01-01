// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.io.InputStream;

public class HttpURLConnection extends URLConnection {
    public static final int HTTP_OK = 200, HTTP_NOT_FOUND = 404, HTTP_MOVED_PERM = 301, HTTP_MOVED_TEMP = 302,
        HTTP_NOT_MODIFIED = 304, HTTP_UNAUTHORIZED = 401, HTTP_INTERNAL_ERROR = 500;
    protected String method = "GET";
    protected int responseCode = -1;
    protected String responseMessage;

    protected HttpURLConnection(URL url) {
        super(url);
    }

    public void setRequestMethod(String method) { this.method = method; }
    public String getRequestMethod() { return method; }
    public void setInstanceFollowRedirects(boolean on) {}
    public static void setFollowRedirects(boolean on) {}
    public void setChunkedStreamingMode(int size) {}
    public void setFixedLengthStreamingMode(int size) {}
    public void setFixedLengthStreamingMode(long size) {}
    public void disconnect() {}
    public boolean usingProxy() { return false; }
    public InputStream getErrorStream() { return null; }

    public int getResponseCode() throws IOException {
        connect();
        return responseCode;
    }

    public String getResponseMessage() throws IOException {
        connect();
        return responseMessage;
    }
}
