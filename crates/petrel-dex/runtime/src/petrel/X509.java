// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.math.BigInteger;
import java.security.Principal;
import java.security.PublicKey;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import javax.security.auth.x500.X500Principal;

/** What a certificate says (RFC 5280). Whether that is true is checked by the host, before an app sees it. */
public final class X509 extends X509Certificate {
    /** Those of other sides that the host has checked. */
    private static final HashSet<X509> CHECKED = new HashSet<>();

    private final byte[] whole, signed, signature;
    private int version = 1;
    private final BigInteger serial;
    private final String signedBy;
    private final byte[] parameters;
    private final X500Principal issuer, subject;
    private final Date from, until;
    private final PublicKey key;
    private final LinkedHashMap<String, byte[]> extensions = new LinkedHashMap<>();
    private final HashSet<String> critical = new HashSet<>();

    private static final class Key implements PublicKey {
        private final byte[] bytes;
        private final String kind;
        Key(byte[] bytes) throws CertificateParsingException {
            this.bytes = bytes;
            String oid = new Der(bytes).next(0x30).inside().next(0x30).inside().next(6).oid();
            kind = oid.equals("1.2.840.113549.1.1.1") ? "RSA" : oid.equals("1.2.840.10045.2.1") ? "EC" : oid;
        }
        public String getAlgorithm() { return kind; }
        public String getFormat() { return "X.509"; }
        public byte[] getEncoded() { return bytes.clone(); }
        public int hashCode() { return Arrays.hashCode(bytes); }
        public boolean equals(Object other) { return other instanceof PublicKey && Arrays.equals(((PublicKey) other).getEncoded(), bytes); }
        public String toString() { return kind + " public key"; }
    }

    public X509(byte[] bytes) throws CertificateParsingException {
        Der outer = new Der(bytes).next(0x30);
        whole = outer.whole();
        Der parts = outer.inside(), in = parts.next(0x30).inside();
        signed = parts.whole();
        if (in.is(0xa0)) version = in.next().inside().next(2).bytes()[0] + 1;
        serial = new BigInteger(in.next(2).bytes());
        in.next(0x30);
        issuer = new X500Principal(in.next(0x30).whole());
        Der times = in.next(0x30).inside();
        from = times.next().time();
        until = times.next().time();
        subject = new X500Principal(in.next(0x30).whole());
        key = new Key(in.next(0x30).whole());
        while (in.more()) {
            if (in.next().kind != 0xa3) continue;
            for (Der all = in.inside().next(0x30).inside(); all.more(); ) {
                Der one = all.next(0x30).inside();
                String oid = one.next(6).oid();
                if (one.is(1) && one.next().bytes()[0] != 0) critical.add(oid);
                extensions.put(oid, one.next(4).whole());
            }
        }
        Der how = parts.next(0x30).inside();
        signedBy = how.next(6).oid();
        parameters = how.more() ? how.next().whole() : null;
        byte[] bits = parts.next(3).bytes();
        signature = Arrays.copyOfRange(bits, 1, bits.length);
    }

    /** The certificates of the other side of a line, which the host has checked. */
    static X509[] of(int line) throws java.io.IOException {
        ArrayList<X509> all = new ArrayList<>();
        try {
            for (byte[] one; (one = Net.certificate(line, all.size())) != null; ) all.add(new X509(one));
        } catch (CertificateParsingException e) {
            throw new javax.net.ssl.SSLPeerUnverifiedException(e.getMessage());
        }
        if (!all.isEmpty()) synchronized (CHECKED) { CHECKED.add(all.get(0)); }
        return all.toArray(new X509[0]);
    }

    /** Only the host can say that a certificate is good, and it has done that for those it got. */
    public static void check(X509Certificate[] chain) throws CertificateException {
        if (chain == null || chain.length == 0) throw new IllegalArgumentException("null or zero-length certificate chain");
        synchronized (CHECKED) {
            if (!CHECKED.contains(chain[0])) throw new CertificateException("Trust anchor for certification path not found.");
        }
    }

    private Der extension(String oid) throws CertificateParsingException {
        byte[] bytes = extensions.get(oid);
        return bytes == null ? null : new Der(bytes).next(4).inside().next();
    }

    private Collection<List<?>> names(String oid) throws CertificateParsingException {
        Der all = extension(oid);
        if (all == null) return null;
        ArrayList<List<?>> out = new ArrayList<>();
        for (Der in = all.inside(); in.more(); ) {
            int kind = in.next().kind & 31;
            Object value;
            if (kind == 1 || kind == 2 || kind == 6) {
                value = in.text();
            } else if (kind == 7) {
                try {
                    value = java.net.InetAddress.getByAddress(in.bytes()).getHostAddress();
                } catch (java.net.UnknownHostException e) {
                    continue;
                }
            } else if (kind == 4) {
                value = new X500Principal(in.bytes()).getName();
            } else {
                value = in.whole();
            }
            out.add(Arrays.asList(kind, value));
        }
        return out;
    }

    public Collection<List<?>> getSubjectAlternativeNames() throws CertificateParsingException { return names("2.5.29.17"); }
    public Collection<List<?>> getIssuerAlternativeNames() throws CertificateParsingException { return names("2.5.29.18"); }

    public int getBasicConstraints() {
        try {
            Der all = extension("2.5.29.19");
            if (all == null) return -1;
            Der in = all.inside();
            if (!in.is(1) || in.next().bytes()[0] == 0) return -1;
            return in.more() ? new BigInteger(in.next(2).bytes()).intValue() : Integer.MAX_VALUE;
        } catch (CertificateParsingException e) {
            return -1;
        }
    }

    public boolean[] getKeyUsage() {
        try {
            Der all = extension("2.5.29.15");
            if (all == null) return null;
            byte[] bits = all.bytes();
            int count = 8 * (bits.length - 1) - bits[0];
            boolean[] out = new boolean[Math.max(9, count)];
            for (int i = 0; i < count; i++) out[i] = (bits[1 + i / 8] >> 7 - i % 8 & 1) != 0;
            return out;
        } catch (CertificateParsingException e) {
            return null;
        }
    }

    public List<String> getExtendedKeyUsage() throws CertificateParsingException {
        Der all = extension("2.5.29.37");
        if (all == null) return null;
        ArrayList<String> out = new ArrayList<>();
        for (Der in = all.inside(); in.more(); ) out.add(in.next(6).oid());
        return out;
    }

    public void checkValidity() throws CertificateExpiredException, CertificateNotYetValidException { checkValidity(new Date()); }
    public void checkValidity(Date now) throws CertificateExpiredException, CertificateNotYetValidException {
        if (now.after(until)) throw new CertificateExpiredException("Certificate expired at " + until);
        if (now.before(from)) throw new CertificateNotYetValidException("Certificate not valid until " + from);
    }

    public int getVersion() { return version; }
    public BigInteger getSerialNumber() { return serial; }
    public Principal getIssuerDN() { return issuer; }
    public Principal getSubjectDN() { return subject; }
    public X500Principal getIssuerX500Principal() { return issuer; }
    public X500Principal getSubjectX500Principal() { return subject; }
    public Date getNotBefore() { return new Date(from.getTime()); }
    public Date getNotAfter() { return new Date(until.getTime()); }
    public byte[] getTBSCertificate() throws CertificateEncodingException { return signed.clone(); }
    public byte[] getSignature() { return signature.clone(); }
    public String getSigAlgOID() { return signedBy; }
    public byte[] getSigAlgParams() { return parameters; }
    public String getSigAlgName() {
        switch (signedBy) {
            case "1.2.840.113549.1.1.5": return "SHA1WITHRSA";
            case "1.2.840.113549.1.1.11": return "SHA256WITHRSA";
            case "1.2.840.113549.1.1.12": return "SHA384WITHRSA";
            case "1.2.840.113549.1.1.13": return "SHA512WITHRSA";
            case "1.2.840.10045.4.3.2": return "SHA256WITHECDSA";
            case "1.2.840.10045.4.3.3": return "SHA384WITHECDSA";
            case "1.2.840.10045.4.3.4": return "SHA512WITHECDSA";
            default: return signedBy;
        }
    }
    public boolean[] getIssuerUniqueID() { return null; }
    public boolean[] getSubjectUniqueID() { return null; }
    public byte[] getEncoded() throws CertificateEncodingException { return whole.clone(); }
    public PublicKey getPublicKey() { return key; }
    /** There are no signatures yet, and nobody is told that one is right. */
    public void verify(PublicKey key) throws CertificateException, java.security.NoSuchAlgorithmException { throw new java.security.NoSuchAlgorithmException(getSigAlgName() + " Signature not available"); }
    public void verify(PublicKey key, String provider) throws CertificateException, java.security.NoSuchAlgorithmException { verify(key); }
    public boolean hasUnsupportedCriticalExtension() { return false; }
    public Set<String> getCriticalExtensionOIDs() { return extensions.isEmpty() ? null : new HashSet<>(critical); }
    public Set<String> getNonCriticalExtensionOIDs() {
        HashSet<String> out = new HashSet<>(extensions.keySet());
        out.removeAll(critical);
        return extensions.isEmpty() ? null : out;
    }
    public byte[] getExtensionValue(String oid) { return extensions.get(oid); }
    public String toString() { return "X509 certificate of " + subject + ", signed by " + issuer + ", until " + until; }
}
