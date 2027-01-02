// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

public final class SNIHostName extends SNIServerName {
    private final String name;
    public SNIHostName(String name) {
        super(0, java.net.IDN.toASCII(name).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        this.name = java.net.IDN.toASCII(name);
    }
    public String getAsciiName() { return name; }
}
