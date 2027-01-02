// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;

/** Keeps certificates as long as the app runs. Files of it cannot be read, and there is no store in a chip. */
public class KeyStore {
    public interface LoadStoreParameter { ProtectionParameter getProtectionParameter(); }
    public interface ProtectionParameter {}
    public interface Entry {}

    private final String type;
    private final LinkedHashMap<String, Certificate> all = new LinkedHashMap<>();
    private boolean loaded;

    private KeyStore(String type) { this.type = type; }

    public static KeyStore getInstance(String type) throws KeyStoreException {
        if (type.startsWith("Android")) throw new KeyStoreException(type + " not found");
        return new KeyStore(type);
    }
    public static KeyStore getInstance(String type, String provider) throws KeyStoreException { return getInstance(type); }
    public static final String getDefaultType() { return "BKS"; }
    public final String getType() { return type; }

    public final void load(InputStream in, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
        if (in != null) throw new IOException("Key store files of type " + type + " cannot be read");
        all.clear();
        loaded = true;
    }
    public final void load(LoadStoreParameter parameter) throws IOException, NoSuchAlgorithmException, CertificateException { load(null, null); }
    public final void store(OutputStream out, char[] password) throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException { throw new KeyStoreException("Key store files cannot be written"); }

    private void ready() throws KeyStoreException { if (!loaded) throw new KeyStoreException("KeyStore was not initialized"); }

    public final Enumeration<String> aliases() throws KeyStoreException { ready(); return Collections.enumeration(all.keySet()); }
    public final boolean containsAlias(String name) throws KeyStoreException { ready(); return all.containsKey(name); }
    public final boolean isCertificateEntry(String name) throws KeyStoreException { return containsAlias(name); }
    public final boolean isKeyEntry(String name) throws KeyStoreException { ready(); return false; }
    public final int size() throws KeyStoreException { ready(); return all.size(); }
    public final Certificate getCertificate(String name) throws KeyStoreException { ready(); return all.get(name); }
    public final Certificate[] getCertificateChain(String name) throws KeyStoreException { ready(); return null; }
    public final Key getKey(String name, char[] password) throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableKeyException { ready(); return null; }
    public final void setCertificateEntry(String name, Certificate one) throws KeyStoreException { ready(); all.put(name, one); }
    public final void setKeyEntry(String name, Key key, char[] password, Certificate[] chain) throws KeyStoreException { throw new KeyStoreException("Keys cannot be kept"); }
    public final void deleteEntry(String name) throws KeyStoreException { ready(); all.remove(name); }
}
