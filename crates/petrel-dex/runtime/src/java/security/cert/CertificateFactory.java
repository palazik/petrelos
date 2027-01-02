// SPDX-License-Identifier: GPL-3.0-or-later
package java.security.cert;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;

public class CertificateFactory {
    private CertificateFactory() {}

    public static final CertificateFactory getInstance(String type) throws CertificateException {
        if (!type.equalsIgnoreCase("X.509") && !type.equalsIgnoreCase("X509")) throw new CertificateException(type + " not found");
        return new CertificateFactory();
    }

    public static final CertificateFactory getInstance(String type, String provider) throws CertificateException { return getInstance(type); }
    public final String getType() { return "X.509"; }

    public final Certificate generateCertificate(InputStream in) throws CertificateException {
        ArrayList<Certificate> all = read(in, true);
        if (all.isEmpty()) throw new CertificateException("there is no certificate");
        return all.get(0);
    }

    public final Collection<? extends Certificate> generateCertificates(InputStream in) throws CertificateException { return read(in, false); }

    private static ArrayList<Certificate> read(InputStream in, boolean one) throws CertificateException {
        ArrayList<Certificate> out = new ArrayList<>();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        try {
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) >= 0; ) all.write(part, 0, n);
        } catch (java.io.IOException e) {
            throw new CertificateException(e);
        }
        byte[] bytes = all.toByteArray();
        if (bytes.length > 0 && bytes[0] == 0x30) {
            out.add(new petrel.X509(bytes));
            return out;
        }
        String text = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1), begin = "-----BEGIN CERTIFICATE-----", end = "-----END CERTIFICATE-----";
        for (int at = 0; (at = text.indexOf(begin, at)) >= 0; ) {
            int to = text.indexOf(end, at);
            if (to < 0) break;
            out.add(new petrel.X509(android.util.Base64.decode(text.substring(at + begin.length(), to), 0)));
            at = to;
            if (one) break;
        }
        return out;
    }
}
