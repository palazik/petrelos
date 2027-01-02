// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/** HTTP/1.1, with a connection of its own for each question. */
public class HttpURLConnection extends URLConnection {
    public static final int HTTP_OK = 200, HTTP_CREATED = 201, HTTP_ACCEPTED = 202, HTTP_NOT_AUTHORITATIVE = 203, HTTP_NO_CONTENT = 204,
        HTTP_RESET = 205, HTTP_PARTIAL = 206, HTTP_MULT_CHOICE = 300, HTTP_MOVED_PERM = 301, HTTP_MOVED_TEMP = 302, HTTP_SEE_OTHER = 303,
        HTTP_NOT_MODIFIED = 304, HTTP_USE_PROXY = 305, HTTP_BAD_REQUEST = 400, HTTP_UNAUTHORIZED = 401, HTTP_PAYMENT_REQUIRED = 402,
        HTTP_FORBIDDEN = 403, HTTP_NOT_FOUND = 404, HTTP_BAD_METHOD = 405, HTTP_NOT_ACCEPTABLE = 406, HTTP_PROXY_AUTH = 407,
        HTTP_CLIENT_TIMEOUT = 408, HTTP_CONFLICT = 409, HTTP_GONE = 410, HTTP_LENGTH_REQUIRED = 411, HTTP_PRECON_FAILED = 412,
        HTTP_ENTITY_TOO_LARGE = 413, HTTP_REQ_TOO_LONG = 414, HTTP_UNSUPPORTED_TYPE = 415, HTTP_INTERNAL_ERROR = 500, HTTP_SERVER_ERROR = 500,
        HTTP_NOT_IMPLEMENTED = 501, HTTP_BAD_GATEWAY = 502, HTTP_UNAVAILABLE = 503, HTTP_GATEWAY_TIMEOUT = 504, HTTP_VERSION = 505;
    private static final String[] METHODS = {"GET", "POST", "HEAD", "OPTIONS", "PUT", "DELETE", "TRACE", "PATCH"};
    private static final int TURNS = 20, LINE = 64 << 10, LINES = 256;
    private static boolean follows = true;

    protected String method = "GET";
    protected int responseCode = -1, chunkLength = -1, fixedContentLength = -1;
    protected long fixedContentLengthLong = -1;
    protected String responseMessage;
    protected boolean instanceFollowRedirects = follows;

    private Socket socket;
    private InputStream from;
    private OutputStream to;
    /** What the app writes: kept until it is complete, or on its way at once. */
    private OutputStream body;
    private ByteArrayOutputStream kept;
    private boolean headSent;
    private final ArrayList<String> names = new ArrayList<>(), values = new ArrayList<>();
    private InputStream answer;
    private IOException failed;
    private Authenticator keeper;
    /** What a keeper of passwords said, for this server. */
    private String login;

    protected HttpURLConnection(URL url) {
        super(url);
    }

    public void setRequestMethod(String method) throws ProtocolException {
        if (connected) throw new ProtocolException("Connection already established");
        for (String one : METHODS) {
            if (!one.equals(method)) continue;
            this.method = method;
            return;
        }
        throw new ProtocolException("Expected one of " + java.util.Arrays.toString(METHODS) + " but was " + method);
    }

    public String getRequestMethod() { return method; }
    public void setInstanceFollowRedirects(boolean on) { instanceFollowRedirects = on; }
    public boolean getInstanceFollowRedirects() { return instanceFollowRedirects; }
    public static void setFollowRedirects(boolean on) { follows = on; }
    public static boolean getFollowRedirects() { return follows; }

    public void setChunkedStreamingMode(int size) {
        if (connected) throw new IllegalStateException("Already connected");
        if (fixedContentLengthLong >= 0) throw new IllegalStateException("Already in fixed-length mode");
        chunkLength = size <= 0 ? 16384 : size;
    }

    public void setFixedLengthStreamingMode(int size) { setFixedLengthStreamingMode((long) size); }

    public void setFixedLengthStreamingMode(long size) {
        if (connected) throw new IllegalStateException("Already connected");
        if (chunkLength > 0) throw new IllegalStateException("Already in chunked mode");
        if (size < 0) throw new IllegalArgumentException("contentLength < 0");
        fixedContentLengthLong = size;
    }

    public void setAuthenticator(Authenticator one) {
        if (connected) throw new IllegalStateException("Already connected");
        keeper = one;
    }

    /** The server wants to know who this is: asks the keeper of passwords once, and says whether to try again. */
    private boolean knows() {
        String want = field("WWW-Authenticate");
        boolean streamed = kept == null && body != null;
        if (responseCode != HTTP_UNAUTHORIZED || want == null || !want.regionMatches(true, 0, "Basic", 0, 5) || login != null || streamed || asked.containsKey("Authorization")) return false;
        int at = want.toLowerCase(java.util.Locale.ROOT).indexOf("realm=\""), end = at < 0 ? -1 : want.indexOf('"', at + 7);
        PasswordAuthentication said = Authenticator.requestPasswordAuthentication(keeper, url.getHost(), socket == null ? null : socket.getInetAddress(), port(url), url.getProtocol(), end < 0 ? "" : want.substring(at + 7, end), "Basic", url, Authenticator.RequestorType.SERVER);
        if (said == null) return false;
        login = "Basic " + java.util.Base64.getEncoder().encodeToString((said.getUserName() + ":" + new String(said.getPassword())).getBytes(StandardCharsets.UTF_8));
        return true;
    }

    public boolean usingProxy() { return false; }

    public void disconnect() {
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            // It is gone either way.
        }
    }

    /** Puts encryption on a connection, for HTTPS. */
    protected Socket petrelSafe(Socket plain, String host, int port) throws IOException { return plain; }

    private static int port(URL url) { return url.getPort() > 0 ? url.getPort() : url.getDefaultPort(); }

    public void connect() throws IOException {
        if (connected) return;
        String host = url.getHost();
        if (host.isEmpty()) throw new UnknownHostException("no host in " + url);
        if (host.startsWith("[")) host = host.substring(1, host.length() - 1);
        IOException last = null;
        for (InetAddress address : InetAddress.getAllByName(IDN.toASCII(host))) {
            socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(address, port(url)), getConnectTimeout());
                last = null;
                break;
            } catch (IOException e) {
                last = e;
            }
        }
        if (last != null) throw last;
        socket.setSoTimeout(getReadTimeout());
        socket = petrelSafe(socket, host, port(url));
        from = new BufferedInputStream(socket.getInputStream(), 16384);
        to = new BufferedOutputStream(socket.getOutputStream(), 8192);
        connected = true;
    }

    private void sendHead(long length) throws IOException {
        headSent = true;
        String path = url.getFile();
        StringBuilder head = new StringBuilder(method).append(' ').append(path.startsWith("/") ? "" : "/").append(path).append(" HTTP/1.1\r\n");
        if (!asked.containsKey("Host")) head.append("Host: ").append(IDN.toASCII(url.getHost())).append(url.getPort() > 0 && url.getPort() != url.getDefaultPort() ? ":" + url.getPort() : "").append("\r\n");
        if (!asked.containsKey("User-Agent")) head.append("User-Agent: ").append(System.getProperty("http.agent", "PetrelOS")).append("\r\n");
        head.append("Connection: close\r\n");
        if (!asked.containsKey("Accept-Encoding")) head.append("Accept-Encoding: gzip\r\n");
        if (ifModifiedSince != 0 && !asked.containsKey("If-Modified-Since")) head.append("If-Modified-Since: ").append(HttpCookie.petrelDate(ifModifiedSince)).append("\r\n");
        if (length >= 0 || chunkLength > 0) {
            if (!asked.containsKey("Content-Type")) head.append("Content-Type: application/x-www-form-urlencoded\r\n");
            head.append(chunkLength > 0 ? "Transfer-Encoding: chunked\r\n" : "Content-Length: " + length + "\r\n");
        }
        for (Map.Entry<String, List<String>> one : asked.entrySet()) {
            String name = one.getKey();
            if (name.equalsIgnoreCase("Connection") || name.equalsIgnoreCase("Transfer-Encoding") || name.equalsIgnoreCase("Content-Length")) continue;
            for (String value : one.getValue()) head.append(name).append(": ").append(value).append("\r\n");
        }
        if (login != null) head.append("Authorization: ").append(login).append("\r\n");
        CookieHandler cookies = CookieHandler.getDefault();
        if (cookies != null) {
            for (Map.Entry<String, List<String>> one : cookies.get(uri(), asked).entrySet()) {
                if (one.getKey() == null || !one.getKey().toLowerCase(java.util.Locale.ROOT).startsWith("cookie") || one.getValue().isEmpty()) continue;
                head.append(one.getKey()).append(": ").append(String.join("; ", one.getValue())).append("\r\n");
            }
        }
        to.write(head.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));
    }

    private URI uri() throws IOException {
        try {
            return url.toURI();
        } catch (URISyntaxException e) {
            throw new IOException(e.getMessage());
        }
    }

    public OutputStream getOutputStream() throws IOException {
        if (!doOutput) throw new ProtocolException("cannot write to a URLConnection if doOutput=false - call setDoOutput(true)");
        if (answer != null) throw new ProtocolException("cannot write request body after response has been read");
        if (body != null) return body;
        if (method.equals("GET")) method = "POST";
        connect();
        if (chunkLength <= 0 && fixedContentLengthLong < 0) return body = kept = new ByteArrayOutputStream();
        sendHead(fixedContentLengthLong);
        return body = new Body(chunkLength > 0 ? -1 : fixedContentLengthLong);
    }

    /** A body that goes out while it is written. */
    private final class Body extends OutputStream {
        private long left;
        private boolean closed;

        Body(long left) { this.left = left; }

        public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }

        public void write(byte[] bytes, int start, int count) throws IOException {
            petrel.Files.check(bytes.length, start, count);
            if (closed) throw new IOException("closed");
            if (count == 0) return;
            if (chunkLength > 0) {
                to.write((Integer.toHexString(count) + "\r\n").getBytes(StandardCharsets.US_ASCII));
                to.write(bytes, start, count);
                to.write('\r');
                to.write('\n');
                return;
            }
            if (count > left) throw new ProtocolException("expected " + left + " bytes but received " + count);
            to.write(bytes, start, count);
            left -= count;
        }

        public void flush() throws IOException { if (!closed) to.flush(); }

        public void close() throws IOException {
            if (closed) return;
            closed = true;
            if (chunkLength > 0) to.write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            else if (left > 0) throw new ProtocolException("unexpected end of stream");
            to.flush();
        }
    }

    private static int oneByte(InputStream in) throws IOException {
        int b = in.read();
        if (b < 0) throw new EOFException("unexpected end of stream");
        return b;
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int b; (b = oneByte(in)) != '\n'; ) {
            out.write(b);
            if (out.size() > LINE) throw new ProtocolException("a header is too long");
        }
        String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
        return text.endsWith("\r") ? text.substring(0, text.length() - 1) : text;
    }

    private void readHead() throws IOException {
        do {
            String first = line(from);
            if (!first.startsWith("HTTP/1.") || first.length() < 12) throw new ProtocolException("Unexpected status line: " + first);
            try {
                responseCode = Integer.parseInt(first.substring(9, 12));
            } catch (NumberFormatException e) {
                throw new ProtocolException("Unexpected status line: " + first);
            }
            responseMessage = first.length() > 13 ? first.substring(13) : "";
            names.clear();
            values.clear();
            names.add(null);
            values.add(first);
            for (String line; !(line = line(from)).isEmpty(); ) {
                if (names.size() > LINES) throw new ProtocolException("too many headers");
                int colon = line.indexOf(':');
                if (colon < 1) continue;
                names.add(line.substring(0, colon).trim());
                values.add(line.substring(colon + 1).trim());
            }
        } while (responseCode == 100);
        CookieHandler cookies = CookieHandler.getDefault();
        if (cookies != null) cookies.put(uri(), fields());
    }

    private String field(String name) {
        for (int i = names.size() - 1; i > 0; i--) if (names.get(i).equalsIgnoreCase(name)) return values.get(i);
        return null;
    }

    private void drop(String name) {
        for (int i = names.size() - 1; i > 0; i--) {
            if (!names.get(i).equalsIgnoreCase(name)) continue;
            names.remove(i);
            values.remove(i);
        }
    }

    private void respond() throws IOException {
        if (failed != null) throw failed;
        if (answer != null) return;
        try {
            for (int turns = 0; ; turns++) {
                connect();
                if (kept != null) {
                    sendHead(kept.size());
                    kept.writeTo(to);
                } else if (!headSent) {
                    sendHead(method.equals("POST") || method.equals("PUT") || method.equals("PATCH") ? 0 : -1);
                } else if (body != null) {
                    body.close();
                }
                to.flush();
                readHead();
                if (knows()) {
                    disconnect();
                    body = null;
                    connected = headSent = false;
                    continue;
                }
                URL next = leads();
                if (next == null) break;
                if (turns >= TURNS) throw new ProtocolException("Too many redirects: " + (turns + 1));
                disconnect();
                boolean asGet = responseCode < 307 && !method.equals("HEAD");
                if (asGet) method = "GET";
                if (asGet) kept = null;
                // A password is not for somebody else.
                if (!next.getHost().equalsIgnoreCase(url.getHost())) {
                    asked.remove("Authorization");
                    login = null;
                }
                body = null;
                url = next;
                connected = headSent = false;
                if (asGet) chunkLength = -1;
                if (asGet) fixedContentLengthLong = -1;
            }
        } catch (IOException e) {
            disconnect();
            throw failed = e;
        }
        answer = body();
    }

    /** Where the answer leads, if that is to be followed. */
    private URL leads() throws IOException {
        String place = field("Location");
        boolean streamed = kept == null && body != null;
        boolean turns = responseCode >= 300 && responseCode <= 303 || (responseCode == 307 || responseCode == 308) && !streamed;
        if (!instanceFollowRedirects || !turns || place == null) return null;
        URL next;
        try {
            next = new URL(url, place);
        } catch (MalformedURLException e) {
            return null;
        }
        // Not from a safe connection to an open one, and not back.
        return next.getProtocol().equals(url.getProtocol()) ? next : null;
    }

    private InputStream body() throws IOException {
        boolean none = method.equals("HEAD") || responseCode == 204 || responseCode == 304;
        String coding = field("Transfer-Encoding");
        long length = getHeaderFieldLong0("Content-Length");
        InputStream in = new Part(none ? 0 : coding != null && coding.toLowerCase(java.util.Locale.ROOT).contains("chunked") ? -2 : length);
        if (!none && !asked.containsKey("Accept-Encoding") && "gzip".equalsIgnoreCase(field("Content-Encoding"))) {
            drop("Content-Encoding");
            drop("Content-Length");
            return new GZIPInputStream(in);
        }
        return in;
    }

    private long getHeaderFieldLong0(String name) {
        try {
            return Long.parseLong(field(name));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** What belongs to the answer. `left` is -1 if it goes on to the end, and -2 if it comes in pieces. */
    private final class Part extends InputStream {
        private long left;
        private final boolean pieces;
        private boolean over;

        Part(long length) {
            pieces = length == -2;
            left = pieces ? 0 : length;
            if (length == 0) end();
        }

        private void end() {
            over = true;
            disconnect();
        }

        private void piece() throws IOException {
            String line = line(from);
            if (line.isEmpty()) line = line(from);
            int cut = line.indexOf(';');
            try {
                left = Long.parseLong((cut < 0 ? line : line.substring(0, cut)).trim(), 16);
            } catch (NumberFormatException e) {
                throw new ProtocolException("unexpected chunk size: " + line);
            }
            if (left < 0) throw new ProtocolException("unexpected chunk size: " + line);
            if (left > 0) return;
            while (!line(from).isEmpty());
            end();
        }

        public int read() throws IOException {
            byte[] one = new byte[1];
            return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
        }

        public int read(byte[] out, int start, int count) throws IOException {
            petrel.Files.check(out.length, start, count);
            if (count == 0) return 0;
            if (pieces && !over && left == 0) piece();
            if (over) return -1;
            int n = from.read(out, start, left < 0 ? count : (int) Math.min(count, left));
            if (n < 0) {
                end();
                if (left >= 0) throw new ProtocolException("unexpected end of stream");
                return -1;
            }
            if (left > 0) {
                left -= n;
                if (left == 0 && !pieces) end();
            }
            return n;
        }

        public int available() throws IOException { return over ? 0 : left < 0 ? from.available() : (int) Math.min(left, from.available()); }
        public void close() { if (!over) end(); }
    }

    public InputStream getInputStream() throws IOException {
        if (!doInput) throw new ProtocolException("This protocol does not support input");
        respond();
        if (responseCode >= 400) throw new FileNotFoundException(url.toString());
        return answer;
    }

    public InputStream getErrorStream() { return answer != null && responseCode >= 400 ? answer : null; }
    public java.security.Permission getPermission() throws IOException { return null; }

    public int getResponseCode() throws IOException {
        respond();
        return responseCode;
    }

    public String getResponseMessage() throws IOException {
        respond();
        return responseMessage;
    }

    private boolean answered() {
        try {
            respond();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private Map<String, List<String>> fields() {
        TreeMap<String, List<String>> all = new TreeMap<>((a, b) -> a == b ? 0 : a == null ? -1 : b == null ? 1 : String.CASE_INSENSITIVE_ORDER.compare(a, b));
        for (int i = 0; i < names.size(); i++) all.computeIfAbsent(names.get(i), k -> new ArrayList<>()).add(values.get(i));
        return Collections.unmodifiableMap(all);
    }

    public String getHeaderField(String name) { return !answered() ? null : name == null ? values.get(0) : field(name); }
    public String getHeaderField(int which) { return answered() && which >= 0 && which < values.size() ? values.get(which) : null; }
    public String getHeaderFieldKey(int which) { return answered() && which >= 0 && which < names.size() ? names.get(which) : null; }
    public Map<String, List<String>> getHeaderFields() { return answered() ? fields() : Collections.emptyMap(); }
}
