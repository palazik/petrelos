// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.io.IOException;

public abstract class SSLSocket extends java.net.Socket {
    private SSLParameters parameters;
    protected SSLSocket() {}
    public abstract String[] getSupportedCipherSuites();
    public abstract String[] getEnabledCipherSuites();
    public abstract void setEnabledCipherSuites(String[] names);
    public abstract String[] getSupportedProtocols();
    public abstract String[] getEnabledProtocols();
    public abstract void setEnabledProtocols(String[] names);
    public abstract SSLSession getSession();
    public SSLSession getHandshakeSession() { throw new UnsupportedOperationException(); }
    public abstract void addHandshakeCompletedListener(HandshakeCompletedListener one);
    public abstract void removeHandshakeCompletedListener(HandshakeCompletedListener one);
    public abstract void startHandshake() throws IOException;
    public abstract void setUseClientMode(boolean on);
    public abstract boolean getUseClientMode();
    public abstract void setNeedClientAuth(boolean on);
    public abstract boolean getNeedClientAuth();
    public abstract void setWantClientAuth(boolean on);
    public abstract boolean getWantClientAuth();
    public abstract void setEnableSessionCreation(boolean on);
    public abstract boolean getEnableSessionCreation();
    public SSLParameters getSSLParameters() {
        SSLParameters out = parameters == null ? new SSLParameters() : parameters;
        out.setCipherSuites(getEnabledCipherSuites());
        out.setProtocols(getEnabledProtocols());
        return out;
    }
    public void setSSLParameters(SSLParameters parameters) {
        this.parameters = parameters;
        if (parameters.getCipherSuites() != null) setEnabledCipherSuites(parameters.getCipherSuites());
        if (parameters.getProtocols() != null) setEnabledProtocols(parameters.getProtocols());
    }
    /** What is spoken inside. Nothing was agreed on. */
    public String getApplicationProtocol() { return ""; }
    public String getHandshakeApplicationProtocol() { return ""; }
}
