// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;

/** Addresses of pages, what opens them, and the settings of connections. */
public class Doors implements Runnable {
    private static final StringBuilder out = new StringBuilder();

    private static void say(Object what) { out.append(what).append('\n'); }

    private static void step(String what, Callable<?> act) {
        try {
            say(what + ": " + act.call());
        } catch (Throwable e) {
            say(what + ": " + (e instanceof NullPointerException ? e.getClass() : e));
        }
    }

    private static String parts(URL u) { return u + " = " + u.getProtocol() + "|" + u.getAuthority() + "|" + u.getUserInfo() + "|" + u.getHost() + "|" + u.getPort() + "|" + u.getDefaultPort() + "|" + u.getPath() + "|" + u.getQuery() + "|" + u.getFile() + "|" + u.getRef(); }

    public void run() {
        step("no url", () -> URI.create("/a").toURL());

        for (String s : new String[] {"http://h/p?q#r", "http://h", "http://h:8080", "HTTP://H/P", "http://u:p@h:1/", "http://a@b@c/", "file:/a/b", "file:///a/b", "file://h/a", "http:/a", "http:a", "  http://h/a b  ", "url:http://h/", "nope://h/", "a", "", ":", "//h", "http://h:-5/", "http://h:/",
            "http://[::1]:8/a", "http://[::1/a", "http://[x]/a", "http://h?q", "http://h#r", "http://h/a/../b/./c/..", "http://h/../../a", "ftp://h/a", "http://h/a#b?c", "http://h/?", "http://h/#", "https://h:443/"}) step("url " + s, () -> parts(new URL(s)));
        for (String base : new String[] {"http://u@h:8/a/b?q#r", "file:/x/y", "http://h"}) {
            for (String s : new String[] {"", "#n", "?z", "c", "/c", "../c", "./c", "//i/c", "https://k/", "http:d", "c?x#y", "..", "a:b"}) step("url " + base + " + " + s, () -> new URL(new URL(base), s));
        }
        step("url parts", () -> parts(new URL("HTTP", "h", 80, "/a?b#c")) + " " + parts(new URL("http", "::1", "/a")) + " " + parts(new URL("file", "", "/a")) + " " + parts(new URL("file", null, "a")));
        step("url bad port", () -> new URL("http", "h", -2, "/"));
        step("url bad kind", () -> new URL("what", "h", 1, "/"));
        step("url same", () -> new URL("http://1.2.3.4/a").equals(new URL("http://1.2.3.4:80/a")) + " " + new URL("http://1.2.3.4/a#b").equals(new URL("http://1.2.3.4/a")) + " " + new URL("http://1.2.3.4/a#b").sameFile(new URL("http://1.2.3.4/a")) + " " + (new URL("http://1.2.3.4/a").hashCode() == new URL("http://1.2.3.4:80/a").hashCode()) + " " + new URL("http://1.2.3.4/a").equals(null));
        step("url to uri", () -> new URL("http://h/a b").toURI());
        URLStreamHandler own = new URLStreamHandler() {
            protected int getDefaultPort() { return 7; }
            protected URLConnection openConnection(URL url) {
                return new URLConnection(url) {
                    public void connect() { connected = true; }
                    public InputStream getInputStream() { return new ByteArrayInputStream(("text of " + this.url.getPath()).getBytes(StandardCharsets.UTF_8)); }
                    public String getHeaderField(String name) { return name.equalsIgnoreCase("content-type") ? "text/own; charset=x" : name.equalsIgnoreCase("content-length") ? "9" : name.equalsIgnoreCase("date") ? "Thu, 01 Jan 1970 00:00:01 GMT" : null; }
                };
            }
        };
        step("own handler", () -> { URL u = new URL(null, "own://h/p", own); return parts(u) + " " + new String(u.openStream().readAllBytes()) + " " + new URL(u, "x") + u.openConnection().getContentLength() + u.openConnection().getContentType() + u.openConnection().getDate() + u.openConnection().getHeaderFieldInt("none", 3); });
        step("own proxy", () -> new URL(null, "own://h/p", own).openConnection(Proxy.NO_PROXY));
        step("no proxy", () -> new URL(null, "own://h/p", own).openConnection(null));
        step("content", () -> {
            URLConnection.setContentHandlerFactory(type -> type.equals("text/own") ? new ContentHandler() { public Object getContent(URLConnection from) throws IOException { return type + new String(from.getInputStream().readAllBytes()); } } : null);
            URL u = new URL(null, "own://h/p", own);
            return u.getContent() + " " + u.getContent(new Class<?>[] {Integer.class, String.class}) + " " + u.getContent(new Class<?>[] {Integer.class});
        });
        step("two factories", () -> { URLConnection.setContentHandlerFactory(type -> null); return null; });
        step("factory", () -> { URL.setURLStreamHandlerFactory(name -> name.equals("mine") ? own : null); return parts(new URL("mine://h/x")) + new URL("http://h/").getDefaultPort(); });
        step("second factory", () -> { URL.setURLStreamHandlerFactory(name -> null); return 0; });
        step("file", () -> {
            File file = File.createTempFile("petrel", ".txt");
            try (FileOutputStream out = new FileOutputStream(file)) { out.write("hello".getBytes()); }
            URLConnection c = file.toURI().toURL().openConnection();
            String text = new String(c.getInputStream().readAllBytes()) + c.getContentLength() + c.getContentType() + (c.getLastModified() == file.lastModified());
            file.delete();
            return text;
        });
        step("no file", () -> { try { return new URL("file:/no/such/thing").openStream(); } catch (java.io.FileNotFoundException e) { return e.getClass(); } });
        step("names", () -> URLConnection.getFileNameMap().getContentTypeFor("a.png") + URLConnection.guessContentTypeFromName("x/y.html") + URLConnection.guessContentTypeFromName("none") + URLConnection.guessContentTypeFromName("a.jpg#x"));
        step("defaults", () -> { URLConnection.setDefaultUseCaches("own", false); boolean one = new URL(null, "own://h/p", own).openConnection().getUseCaches(); return one + " " + URLConnection.getDefaultUseCaches("http") + URLConnection.getDefaultRequestProperty("a") + URLConnection.getDefaultAllowUserInteraction(); });

        for (String s : new String[] {"a+b%20c", "%41%zz", "%4", "%", "%C3%A9", "%C3", "a%2", "", "é+", "%E4"}) step("decode " + s, () -> URLDecoder.decode(s, StandardCharsets.UTF_8) + " " + URLDecoder.decode(s, "ISO-8859-1"));
        step("encode", () -> URLEncoder.encode("a b+c*-._~é\ud83d\ude00\ud83d/", StandardCharsets.UTF_8) + " " + URLEncoder.encode("é", StandardCharsets.ISO_8859_1) + " " + URLEncoder.encode("é a", StandardCharsets.UTF_16));
        step("bad charset", () -> URLEncoder.encode("a", "no-such"));
        step("bad decode charset", () -> URLDecoder.decode("a%20", "no-such"));
        step("null charset", () -> URLDecoder.decode("a", (java.nio.charset.Charset) null));

        step("options", () -> { Socket s = new Socket(); s.setOption(StandardSocketOptions.TCP_NODELAY, true); return s.getOption(StandardSocketOptions.TCP_NODELAY) + " " + s.getTcpNoDelay() + " " + StandardSocketOptions.SO_LINGER.type() + StandardSocketOptions.SO_LINGER + s.supportedOptions().contains(StandardSocketOptions.SO_KEEPALIVE) + s; });
        step("no option", () -> new Socket().setOption(StandardSocketOptions.IP_MULTICAST_TTL, 1));
        step("closed", () -> { Socket s = new Socket(); s.close(); return s.getOption(StandardSocketOptions.SO_KEEPALIVE); });
        step("sizes", () -> { new Socket().setReceiveBufferSize(0); return 0; });
        step("linger", () -> { new Socket().setSoLinger(true, -1); return 0; });
        step("traffic", () -> { new Socket().setTrafficClass(256); return 0; });
        step("server", () -> { ServerSocket s = new ServerSocket(); s.setSoTimeout(5); return s + " " + s.getSoTimeout() + s.isBound() + s.getLocalPort() + s.getInetAddress() + s.getLocalSocketAddress(); });
        step("server port", () -> new ServerSocket(70000));
        step("accept", () -> new ServerSocket().accept());
        step("packet", () -> { DatagramPacket p = new DatagramPacket(new byte[4], 1, 2, new InetSocketAddress("1.2.3.4", 5)); return p.getSocketAddress() + " " + p.getOffset() + p.getLength() + p.getPort(); });
        step("keeper", () -> {
            Authenticator a = new Authenticator() { protected PasswordAuthentication getPasswordAuthentication() { return new PasswordAuthentication(getRequestingHost() + getRequestingPort() + getRequestingScheme() + getRequestorType() + getRequestingURL() + getRequestingPrompt() + getRequestingProtocol() + getRequestingSite(), new char[] {'x'}); } };
            return Authenticator.requestPasswordAuthentication(a, "h", null, 5, "http", "realm", "Basic", null, Authenticator.RequestorType.PROXY).getUserName() + Authenticator.requestPasswordAuthentication("h", null, 5, "http", "realm", "Basic");
        });
        step("groups", () -> { StringBuilder out = new StringBuilder(); for (String s : new String[] {"224.0.0.1", "239.255.0.1", "239.192.1.1", "230.1.1.1", "ff02::1", "ff05::1", "ff0e::1", "1.1.1.1", "ff01::1", "ff08::1"}) { InetAddress a = InetAddress.getByName(s); out.append(a.isMCGlobal()).append(a.isMCLinkLocal()).append(a.isMCNodeLocal()).append(a.isMCOrgLocal()).append(a.isMCSiteLocal()).append(' '); } return out; });
        step("proxies", () -> ProxySelector.of(InetSocketAddress.createUnresolved("p", 1)).select(URI.create("http://a/")).size() + " " + ProxySelector.of(null).select(URI.create("http://a/")) + ProxySelector.of(InetSocketAddress.createUnresolved("p", 1)).select(URI.create("ftp://a/")));
        step("retry", () -> { HttpRetryException e = new HttpRetryException("why", 5, "there"); return e.responseCode() + e.getReason() + e.getLocation() + e; });
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Doors all = new Doors();
        all.run();
        System.out.print(all);
    }
}
