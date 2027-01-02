// SPDX-License-Identifier: GPL-3.0-or-later
package android.security;

public class NetworkSecurityPolicy {
    private static final NetworkSecurityPolicy ONE = new NetworkSecurityPolicy();
    private NetworkSecurityPolicy() {}
    public static NetworkSecurityPolicy getInstance() { return ONE; }
    public boolean isCleartextTrafficPermitted() { return true; }
    public boolean isCleartextTrafficPermitted(String host) { return true; }
}
