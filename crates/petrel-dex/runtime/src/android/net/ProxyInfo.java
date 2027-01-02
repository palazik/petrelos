// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

/** A server between the phone and the internet. */
public class ProxyInfo {
    private final String host, list;
    private final int port;

    private ProxyInfo(String host, int port, String list) { this.host = host; this.port = port; this.list = list; }

    public static ProxyInfo buildDirectProxy(String host, int port) { return new ProxyInfo(host, port, ""); }
    public static ProxyInfo buildDirectProxy(String host, int port, java.util.List<String> without) { return new ProxyInfo(host, port, String.join(",", without)); }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String[] getExclusionList() { return list.split(","); }
    public Uri getPacFileUrl() { return Uri.EMPTY; }
    public boolean isValid() { return host != null && !host.isEmpty() && port > 0 && port < 65536; }
}
