// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.util.Collections;
import java.util.List;

public abstract class ProxySelector {
    private static ProxySelector one = new ProxySelector() {
        public List<Proxy> select(URI uri) {
            if (uri == null) throw new IllegalArgumentException("URI can't be null.");
            return Collections.singletonList(Proxy.NO_PROXY);
        }
        public void connectFailed(URI uri, SocketAddress address, java.io.IOException why) {}
    };
    public static ProxySelector getDefault() { return one; }
    public static void setDefault(ProxySelector other) { one = other; }
    public abstract List<Proxy> select(URI uri);
    public abstract void connectFailed(URI uri, SocketAddress address, java.io.IOException why);
    private static final class One extends ProxySelector {
        private final List<Proxy> all;
        One(InetSocketAddress address) { all = Collections.singletonList(address == null ? Proxy.NO_PROXY : new Proxy(Proxy.Type.HTTP, address)); }
        public void connectFailed(URI uri, SocketAddress address, java.io.IOException why) {}

        public List<Proxy> select(URI uri) {
            String scheme = uri.getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ? all : Collections.singletonList(Proxy.NO_PROXY);
        }
    }

    /** The same one for all, or none for null. */
    public static ProxySelector of(InetSocketAddress address) { return new One(address); }
}
