// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.security.KeyStore;
import java.security.NoSuchAlgorithmException;

/** Apps cannot prove who they are with a key yet. */
public class KeyManagerFactory {
    private KeyManagerFactory() {}
    public static final String getDefaultAlgorithm() { return "PKIX"; }
    public static final KeyManagerFactory getInstance(String name) throws NoSuchAlgorithmException { return new KeyManagerFactory(); }
    public final void init(KeyStore store, char[] password) {}
    public final KeyManager[] getKeyManagers() { return new KeyManager[0]; }
}
