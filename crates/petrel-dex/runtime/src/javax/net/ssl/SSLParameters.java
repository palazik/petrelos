// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.util.List;

public class SSLParameters {
    private String[] ciphers, protocols, inside = {};
    private boolean wants, needs, order;
    private String way;
    private List<SNIServerName> names;
    public SSLParameters() {}
    public SSLParameters(String[] ciphers) { setCipherSuites(ciphers); }
    public SSLParameters(String[] ciphers, String[] protocols) { setCipherSuites(ciphers); setProtocols(protocols); }
    public String[] getCipherSuites() { return ciphers == null ? null : ciphers.clone(); }
    public void setCipherSuites(String[] names) { ciphers = names == null ? null : names.clone(); }
    public String[] getProtocols() { return protocols == null ? null : protocols.clone(); }
    public void setProtocols(String[] names) { protocols = names == null ? null : names.clone(); }
    public String[] getApplicationProtocols() { return inside.clone(); }
    public void setApplicationProtocols(String[] names) { inside = names.clone(); }
    public boolean getWantClientAuth() { return wants; }
    public void setWantClientAuth(boolean on) { wants = on; }
    public boolean getNeedClientAuth() { return needs; }
    public void setNeedClientAuth(boolean on) { needs = on; }
    public String getEndpointIdentificationAlgorithm() { return way; }
    public void setEndpointIdentificationAlgorithm(String way) { this.way = way; }
    public final List<SNIServerName> getServerNames() { return names; }
    public final void setServerNames(List<SNIServerName> names) { this.names = names; }
    public final boolean getUseCipherSuitesOrder() { return order; }
    public final void setUseCipherSuitesOrder(boolean on) { order = on; }
}
