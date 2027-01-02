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
}
