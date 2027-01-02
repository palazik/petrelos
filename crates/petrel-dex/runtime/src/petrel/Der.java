// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.security.cert.CertificateParsingException;

/** Reads the boxes of which certificates are made (X.690, DER). */
final class Der {
    final byte[] all;
    /** What is being read: what kind it is, where it begins with its head, and where its inside is. */
    int kind, head, at, end;
    private int next;
    private final int last;

    Der(byte[] all) { this(all, 0, all.length); }

    private Der(byte[] all, int from, int last) {
        this.all = all;
        this.next = from;
        this.last = last;
    }

    boolean more() { return next < last; }

    /** Goes to the next box. */
    Der next() throws CertificateParsingException {
        if (next + 2 > last) throw new CertificateParsingException("the certificate is cut off");
        head = next;
        kind = all[next++] & 255;
        int size = all[next++] & 255;
        if (size > 127) {
            int n = size & 127;
            if (n == 0 || n > 4 || next + n > last) throw new CertificateParsingException("the certificate has a wrong length");
            size = 0;
            while (n-- > 0) size = size << 8 | all[next++] & 255;
        }
        if (size < 0 || size > last - next) throw new CertificateParsingException("the certificate is cut off");
        at = next;
        end = next += size;
        return this;
    }

    Der next(int kind) throws CertificateParsingException {
        if (next().kind != kind) throw new CertificateParsingException("the certificate has something else at " + head);
        return this;
    }

    /** What is next, without going there. */
    boolean is(int kind) { return more() && (all[next] & 255) == kind; }

    /** What is inside of this box. */
    Der inside() { return new Der(all, at, end); }
    byte[] bytes() { return java.util.Arrays.copyOfRange(all, at, end); }
    byte[] whole() { return java.util.Arrays.copyOfRange(all, head, end); }

    String oid() {
        StringBuilder out = new StringBuilder();
        long sum = 0;
        for (int i = at; i < end; i++) {
            sum = sum << 7 | all[i] & 127;
            if (all[i] < 0) continue;
            if (out.length() == 0) {
                long first = Math.min(sum / 40, 2);
                out.append(first).append('.').append(sum - 40 * first);
            } else {
                out.append('.').append(sum);
            }
            sum = 0;
        }
        return out.toString();
    }

    String text() {
        java.nio.charset.Charset set = kind == 30 ? java.nio.charset.StandardCharsets.UTF_16BE : kind == 20 ? java.nio.charset.StandardCharsets.ISO_8859_1 : java.nio.charset.StandardCharsets.UTF_8;
        return new String(bytes(), set);
    }

    java.util.Date time() throws CertificateParsingException {
        String text = text();
        try {
            int year = Integer.parseInt(text.substring(0, kind == 23 ? 2 : 4));
            if (kind == 23) year += year < 50 ? 2000 : 1900;
            String rest = text.substring(kind == 23 ? 2 : 4);
            int[] part = new int[5];
            for (int i = 0; i < 5; i++) part[i] = Integer.parseInt(rest.substring(2 * i, 2 * i + 2));
            java.util.Calendar out = new java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("GMT"));
            out.clear();
            out.set(year, part[0] - 1, part[1], part[2], part[3], part[4]);
            return out.getTime();
        } catch (RuntimeException e) {
            throw new CertificateParsingException("the certificate has a wrong time: " + text);
        }
    }
}
