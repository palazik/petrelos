// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.http;

public class SslCertificate {
    private final String to, by;
    public SslCertificate(String to, String by, String from, String until) { this.to = to; this.by = by; }
    public String toString() { return "Issued to: " + to + ";\nIssued by: " + by; }
}
