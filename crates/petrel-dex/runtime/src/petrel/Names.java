// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.security.cert.CertificateParsingException;
import java.util.ArrayList;

/** Names in certificates as text (RFC 2253), the last part first. */
public final class Names {
    private static final String[] KNOWN = {"2.5.4.3", "CN", "2.5.4.6", "C", "2.5.4.7", "L", "2.5.4.8", "ST", "2.5.4.9", "STREET", "2.5.4.10", "O",
        "2.5.4.11", "OU", "0.9.2342.19200300.100.1.25", "DC", "0.9.2342.19200300.100.1.1", "UID"};

    private Names() {}

    public static String read(byte[] bytes) {
        ArrayList<String> out = new ArrayList<>();
        try {
            for (Der all = new Der(bytes).next(0x30).inside(); all.more(); ) {
                StringBuilder part = new StringBuilder();
                for (Der set = all.next(0x31).inside(); set.more(); ) {
                    Der one = set.next(0x30).inside();
                    String oid = one.next(6).oid(), key = oid;
                    for (int i = 0; i < KNOWN.length; i += 2) if (KNOWN[i].equals(oid)) key = KNOWN[i + 1];
                    part.append(part.length() == 0 ? "" : "+").append(key).append('=').append(safe(one.next().text()));
                }
                out.add(0, part.toString());
            }
        } catch (CertificateParsingException e) {
            throw new IllegalArgumentException("improperly specified input name", e);
        }
        return String.join(",", out);
    }

    private static String safe(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean edge = c == ' ' && (i == 0 || i == text.length() - 1) || c == '#' && i == 0;
            if (edge || ",+\"\\<>;".indexOf(c) >= 0) out.append('\\');
            out.append(c);
        }
        return out.toString();
    }
}
