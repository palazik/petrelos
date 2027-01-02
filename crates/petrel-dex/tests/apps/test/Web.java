// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;

/** What belongs to the internet and does not need any. A real JDK runs the same code for the text to compare with. */
public class Web implements Runnable {
    /** Made for this test. Nobody has its key any more. */
    private static final String CERTIFICATE = "-----BEGIN CERTIFICATE-----\n"
        + "MIICETCCAbegAwIBAgIIASNFZ4mrze8wCgYIKoZIzj0EAwIwOTELMAkGA1UEBhMC\n"
        + "TFYxFDASBgNVBAoMC1BldHJlbCwgSW5jMRQwEgYDVQQDDAtwZXRyZWwudGVzdDAg\n"
        + "Fw0yNzAxMDIwODQ5MzdaGA8yMDgxMTAwNTA4NDkzN1owOTELMAkGA1UEBhMCTFYx\n"
        + "FDASBgNVBAoMC1BldHJlbCwgSW5jMRQwEgYDVQQDDAtwZXRyZWwudGVzdDBZMBMG\n"
        + "ByqGSM49AgEGCCqGSM49AwEHA0IABOImEsLpqOTHOERDptIJH1oRdKdC6MrD6MJT\n"
        + "W8w3whOWYMbZA/+S1rGOA9aEWnytNFagx+e68BP5WrajVor8L3ijgaYwgaMwHQYD\n"
        + "VR0OBBYEFGRQgwIHPsNBG8y9m/H2dh3HQM9YMB8GA1UdIwQYMBaAFGRQgwIHPsNB\n"
        + "G8y9m/H2dh3HQM9YMA8GA1UdEwEB/wQFMAMBAf8wKwYDVR0RBCQwIoILcGV0cmVs\n"
        + "LnRlc3SCDSoucGV0cmVsLnRlc3SHBMAAAgEwDgYDVR0PAQH/BAQDAgeAMBMGA1Ud\n"
        + "JQQMMAoGCCsGAQUFBwMBMAoGCCqGSM49BAMCA0gAMEUCIBZfmEOI7ptOWooSfMPC\n"
        + "ZD6j6uQsIH+XhlZSeGKTsod1AiEAg74ENo4GglRKrndfbs6D++Kd1BQwLziJEpBO\n"
        + "dxj0DpY=\n-----END CERTIFICATE-----\n";

    private final StringBuilder out = new StringBuilder();

    public static void main(String[] args) {
        Web web = new Web();
        web.run();
        System.out.print(web);
    }

    private void say(Object what) { out.append(what).append('\n'); }
    public String toString() { return out.toString(); }

    public void run() {
        try {
            addresses();
            names();
            cookies();
            certificate();
        } catch (Exception e) {
            say("failed: " + e);
        }
    }

    private void addresses() throws IOException {
        for (String text : new String[] {"192.0.2.1", "10.1.2.3", "127.0.0.1", "224.0.0.1", "169.254.3.4", "0.0.0.0", "255.255.255.255",
                "2001:db8::1", "::1", "::", "fe80::1", "ff02::1", "::ffff:1.2.3.4", "1:2:3:4:5:6:7:8", "2001:DB8:0:0:1:0:0:1"}) {
            InetAddress one = InetAddress.getByName(text);
            // Android writes the new kind of address short, and a JDK does not.
            boolean old = one instanceof Inet4Address;
            say((old ? one.getHostAddress() + " " + one : text) + " " + Arrays.toString(one.getAddress()) + " " + one.isLoopbackAddress() + one.isSiteLocalAddress()
                + one.isLinkLocalAddress() + one.isMulticastAddress() + one.isAnyLocalAddress() + " " + old);
        }
        say(InetAddress.getByAddress("name", new byte[] {1, 2, 3, 4}));
        say(InetAddress.getByAddress(new byte[] {1, 2, 3, 4}).equals(InetAddress.getByName("1.2.3.4")));
        try {
            InetAddress.getByAddress(new byte[5]);
        } catch (UnknownHostException e) {
            say("five bytes are no address");
        }
        InetSocketAddress open = InetSocketAddress.createUnresolved("petrel.test", 80);
        say(open.isUnresolved() + " " + open.getHostName() + " " + open.getPort() + " " + open.getAddress());
        say(new InetSocketAddress(InetAddress.getByName("192.0.2.1"), 443).equals(new InetSocketAddress(InetAddress.getByName("192.0.2.1"), 443)));
        say(new Proxy(Proxy.Type.HTTP, open).type() + " " + Proxy.NO_PROXY);
        try {
            new InetSocketAddress("192.0.2.1", 70000);
        } catch (IllegalArgumentException e) {
            say("no such port");
        }
    }

    private void names() {
        for (String text : new String[] {"example.com", "b\u00fccher.example", "\u043f\u0440\u0438\u043c\u0435\u0440.\u0440\u0444", "\u4f8b\u3048.\u30c6\u30b9\u30c8", "stra\u00dfe.de", "B\u00dcCHER.Example"}) {
            String ascii = IDN.toASCII(text);
            say(ascii + " " + IDN.toUnicode(ascii));
        }
    }

    private static URI uri(String text) { return URI.create(text); }

    private void cookies() throws IOException {
        for (String text : new String[] {"a=b", "Set-Cookie: id=42; Path=/shop; Domain=.petrel.test; Max-Age=60; Secure; HttpOnly", "q=\"x y\"; path=/", "empty=", "a=b=c; Max-Age=0"}) {
            for (HttpCookie one : HttpCookie.parse(text)) {
                // A JDK quotes those with an age, which servers do not expect.
                say(one.getName() + "|" + one.getValue() + "|" + one.getDomain() + "|" + one.getPath() + "|" + one.getMaxAge() + "|" + one.getSecure() + one.isHttpOnly() + one.hasExpired());
            }
        }
        say(HttpCookie.domainMatches(".petrel.test", "www.petrel.test") + " " + HttpCookie.domainMatches(".petrel.test", "petrel.test") + " " + HttpCookie.domainMatches("petrel.test", "other.test") + " " + HttpCookie.domainMatches(null, "x"));
        try {
            new HttpCookie("a b", "c");
        } catch (IllegalArgumentException e) {
            say("no name for a cookie");
        }
        CookieManager jar = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        Map<String, List<String>> none = new HashMap<>();
        jar.put(uri("https://www.petrel.test/shop/list"), Collections.singletonMap("Set-Cookie", Arrays.asList(
            "one=1; Path=/", "two=2; Path=/shop", "three=3; Path=/; Secure", "four=4; Path=/; Domain=.petrel.test", "five=5; Path=/other", "six=6; Path=/; Max-Age=0")));
        for (String place : new String[] {"https://www.petrel.test/shop/cart", "http://www.petrel.test/", "https://www.petrel.test/other", "https://elsewhere.test/"}) {
            List<String> all = new ArrayList<>();
            for (List<String> some : jar.get(uri(place), none).values()) for (String line : some) all.addAll(Arrays.asList(line.split("; ?")));
            // The order of equal ones is open.
            Collections.sort(all);
            say(place + " " + all);
        }
        say(jar.getCookieStore().getCookies().size() + " " + jar.getCookieStore().removeAll() + " " + jar.getCookieStore().getCookies().size());
    }

    private void certificate() throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        X509Certificate one = (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(CERTIFICATE.getBytes(StandardCharsets.US_ASCII)));
        say(one.getVersion() + " " + one.getSerialNumber().toString(16) + " " + one.getType() + " " + one.getSigAlgOID());
        say(one.getSubjectX500Principal().getName() + " / " + one.getIssuerX500Principal().getName());
        say(one.getNotBefore().getTime() + " " + one.getNotAfter().getTime());
        say(new TreeMap<>(Collections.singletonMap("names", one.getSubjectAlternativeNames())));
        say(Arrays.toString(one.getKeyUsage()) + " " + one.getExtendedKeyUsage() + " " + one.getBasicConstraints());
        say(one.getPublicKey().getAlgorithm() + " " + one.getPublicKey().getFormat() + " " + Arrays.hashCode(one.getPublicKey().getEncoded()));
        say(Arrays.hashCode(one.getEncoded()) + " " + Arrays.hashCode(one.getTBSCertificate()) + " " + Arrays.hashCode(one.getSignature()));
        say(new TreeSet<>(one.getCriticalExtensionOIDs()) + " " + new TreeSet<>(one.getNonCriticalExtensionOIDs()) + " " + Arrays.toString(one.getExtensionValue("2.5.29.15")));
        say(one.equals(factory.generateCertificates(new ByteArrayInputStream((CERTIFICATE + CERTIFICATE).getBytes(StandardCharsets.US_ASCII))).toArray()[1]));
        one.checkValidity(new Date(1800000000000L));
        try {
            one.checkValidity(new Date(0));
        } catch (java.security.cert.CertificateNotYetValidException e) {
            say("not valid in 1970");
        }
        try {
            factory.generateCertificate(new ByteArrayInputStream(new byte[] {0x30, 0x20, 1, 2}));
        } catch (java.security.cert.CertificateException e) {
            say("that is no certificate");
        }
    }
}
