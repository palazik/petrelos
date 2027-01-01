// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.io.InputStream;
import java.util.Map;

public class WebResourceResponse {
    private String type, letters, reason = "OK";
    private int status = 200;
    private Map<String, String> headers;
    private InputStream data;
    public WebResourceResponse(String type, String letters, InputStream data) { this.type = type; this.letters = letters; this.data = data; }
    public WebResourceResponse(String type, String letters, int status, String reason, Map<String, String> headers, InputStream data) { this(type, letters, data); this.status = status; this.reason = reason; this.headers = headers; }
    public void setMimeType(String type) { this.type = type; }
    public String getMimeType() { return type; }
    public void setEncoding(String letters) { this.letters = letters; }
    public String getEncoding() { return letters; }
    public void setStatusCodeAndReasonPhrase(int status, String reason) { this.status = status; this.reason = reason; }
    public int getStatusCode() { return status; }
    public String getReasonPhrase() { return reason; }
    public void setResponseHeaders(Map<String, String> headers) { this.headers = headers; }
    public Map<String, String> getResponseHeaders() { return headers; }
    public void setData(InputStream data) { this.data = data; }
    public InputStream getData() { return data; }
}
