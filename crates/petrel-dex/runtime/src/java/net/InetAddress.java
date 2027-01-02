// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.util.ArrayList;
import java.util.Arrays;

public class InetAddress implements java.io.Serializable {
    private final String name;
    private final byte[] bytes;

    InetAddress(String name, byte[] bytes) {
        this.name = name;
        this.bytes = bytes;
    }

    public static InetAddress getByName(String host) throws UnknownHostException { return getAllByName(host)[0]; }
    public static InetAddress getByAddress(byte[] bytes) throws UnknownHostException { return getByAddress(null, bytes); }
    public static InetAddress getLoopbackAddress() { return new Inet4Address("localhost", new byte[] {127, 0, 0, 1}); }
    public static InetAddress getLocalHost() { return getLoopbackAddress(); }

    public static InetAddress getByAddress(String host, byte[] bytes) throws UnknownHostException {
        if (bytes.length == 4) return new Inet4Address(host, bytes.clone());
        if (bytes.length != 16) throw new UnknownHostException("Bad address length " + bytes.length);
        // An old address in the clothes of a new one.
        boolean old = bytes[10] == -1 && bytes[11] == -1;
        for (int i = 0; i < 10; i++) old &= bytes[i] == 0;
        return old ? new Inet4Address(host, Arrays.copyOfRange(bytes, 12, 16)) : new Inet6Address(host, bytes.clone());
    }

    public static InetAddress[] getAllByName(String host) throws UnknownHostException {
        if (host == null || host.isEmpty()) return new InetAddress[] {getLoopbackAddress()};
        byte[] bytes = petrelParse(host);
        if (bytes != null) return new InetAddress[] {getByAddress(null, bytes)};
        if (host.indexOf(':') >= 0) throw new UnknownHostException(host);
        if (host.equalsIgnoreCase("localhost")) return new InetAddress[] {getLoopbackAddress()};
        petrel.Net.notOnMain();
        String[] found;
        try {
            found = petrel.Net.found(petrel.Net.find(host), petrel.Net.until(30000));
        } catch (UnknownHostException e) {
            throw e;
        } catch (java.io.IOException e) {
            throw new UnknownHostException("Unable to resolve host \"" + host + "\": " + e.getMessage());
        }
        ArrayList<InetAddress> all = new ArrayList<>();
        for (String one : found) {
            byte[] address = petrelParse(one);
            if (address != null) all.add(getByAddress(host, address));
        }
        if (all.isEmpty()) throw new UnknownHostException("Unable to resolve host \"" + host + "\": No address associated with hostname");
        return all.toArray(new InetAddress[0]);
    }

    /** The bytes of an address in numbers, or null if it is a name. */
    public static byte[] petrelParse(String text) {
        if (text.startsWith("[") && text.endsWith("]")) text = text.substring(1, text.length() - 1);
        int zone = text.indexOf('%');
        if (zone > 0) text = text.substring(0, zone);
        return text.indexOf(':') < 0 ? four(text) : sixteen(text);
    }

    private static byte[] four(String text) {
        String[] parts = text.split("\\.", -1);
        if (parts.length != 4) return null;
        byte[] out = new byte[4];
        for (int i = 0; i < 4; i++) {
            if (parts[i].isEmpty() || parts[i].length() > 3) return null;
            int sum = 0;
            for (int k = 0; k < parts[i].length(); k++) {
                char c = parts[i].charAt(k);
                if (c < '0' || c > '9') return null;
                sum = sum * 10 + c - '0';
            }
            if (sum > 255) return null;
            out[i] = (byte) sum;
        }
        return out;
    }

    private static byte[] sixteen(String text) {
        int gap = text.indexOf("::");
        if (gap >= 0 && text.indexOf("::", gap + 1) >= 0) return null;
        byte[] head = pairs(gap < 0 ? text : text.substring(0, gap)), tail = gap < 0 ? new byte[0] : pairs(text.substring(gap + 2));
        if (head == null || tail == null || (gap < 0 ? head.length != 16 : head.length + tail.length > 14)) return null;
        byte[] out = Arrays.copyOf(head, 16);
        System.arraycopy(tail, 0, out, 16 - tail.length, tail.length);
        return out;
    }

    private static byte[] pairs(String text) {
        if (text.isEmpty()) return new byte[0];
        String[] parts = text.split(":", -1);
        if (parts.length > 8) return null;
        byte[] out = new byte[16];
        int n = 0;
        for (int i = 0; i < parts.length; i++) {
            if (i == parts.length - 1 && parts[i].indexOf('.') >= 0) {
                byte[] last = four(parts[i]);
                if (last == null || n > 12) return null;
                System.arraycopy(last, 0, out, n, 4);
                n += 4;
                continue;
            }
            if (parts[i].isEmpty() || parts[i].length() > 4) return null;
            int sum = 0;
            for (int k = 0; k < parts[i].length(); k++) {
                int digit = Character.digit(parts[i].charAt(k), 16);
                if (digit < 0) return null;
                sum = sum << 4 | digit;
            }
            out[n++] = (byte) (sum >> 8);
            out[n++] = (byte) sum;
        }
        return Arrays.copyOf(out, n);
    }

    private int first() { return bytes[0] & 255; }
    private boolean old() { return bytes.length == 4; }

    public String getHostName() { return name != null ? name : getHostAddress(); }
    public String getCanonicalHostName() { return getHostName(); }
    public byte[] getAddress() { return bytes.clone(); }

    public String getHostAddress() {
        StringBuilder out = new StringBuilder();
        if (old()) {
            for (int i = 0; i < 4; i++) out.append(i == 0 ? "" : ".").append(bytes[i] & 255);
            return out.toString();
        }
        // The longest row of zeros is left out.
        int best = -1, long_ = 1;
        for (int i = 0; i < 8; i++) {
            int n = 0;
            while (i + n < 8 && bytes[2 * (i + n)] == 0 && bytes[2 * (i + n) + 1] == 0) n++;
            if (n > long_) {
                best = i;
                long_ = n;
            }
            if (n > 0) i += n - 1;
        }
        for (int i = 0; i < 8; i++) {
            if (i == best) {
                out.append("::");
                i += long_ - 1;
                continue;
            }
            if (out.length() > 0 && out.charAt(out.length() - 1) != ':') out.append(':');
            out.append(Integer.toHexString((bytes[2 * i] & 255) << 8 | bytes[2 * i + 1] & 255));
        }
        return out.toString();
    }

    private boolean all(int from, int last) {
        for (int i = from; i < bytes.length - 1; i++) if (bytes[i] != 0) return false;
        return bytes[bytes.length - 1] == last;
    }

    public boolean isAnyLocalAddress() { return all(0, 0); }
    public boolean isLoopbackAddress() { return old() ? first() == 127 : all(0, 1); }
    public boolean isLinkLocalAddress() { return old() ? first() == 169 && (bytes[1] & 255) == 254 : first() == 0xfe && (bytes[1] & 0xc0) == 0x80; }
    public boolean isSiteLocalAddress() { return old() ? first() == 10 || first() == 172 && (bytes[1] & 0xf0) == 16 || first() == 192 && (bytes[1] & 255) == 168 : first() == 0xfe && (bytes[1] & 0xc0) == 0xc0; }
    public boolean isMulticastAddress() { return old() ? (first() & 0xf0) == 0xe0 : first() == 0xff; }

    /** How far a call to many goes: for a new address it is written inside. */
    private boolean far(int reach) { return !old() && isMulticastAddress() && (bytes[1] & 15) == reach; }

    private boolean many(int second, int from, int to) { return old() && first() == second && (bytes[1] & 255) >= from && (bytes[1] & 255) <= to; }
    public boolean isMCGlobal() { return far(14) || old() && isMulticastAddress() && first() <= 238 && !(first() == 224 && bytes[1] == 0 && bytes[2] == 0); }
    public boolean isMCNodeLocal() { return far(1); }
    public boolean isMCLinkLocal() { return far(2) || many(224, 0, 0) && bytes[2] == 0; }
    public boolean isMCSiteLocal() { return far(5) || many(239, 255, 255); }
    public boolean isMCOrgLocal() { return far(8) || many(239, 192, 195); }

    public boolean isReachable(NetworkInterface through, int hops, int timeout) throws java.io.IOException {
        if (hops < 0) throw new IllegalArgumentException("ttl can't be negative");
        if (timeout < 0) throw new IllegalArgumentException("timeout can't be negative");
        return isReachable(timeout);
    }

    /** There is no way to knock, so it knocks on a door that most have. */
    public boolean isReachable(int timeout) throws java.io.IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(this, 7), timeout);
            return true;
        } catch (ConnectException e) {
            return String.valueOf(e.getMessage()).contains("refused");
        } catch (java.io.IOException e) {
            return false;
        }
    }

    public int hashCode() { return Arrays.hashCode(bytes); }
    public boolean equals(Object other) { return other instanceof InetAddress && Arrays.equals(bytes, ((InetAddress) other).bytes); }
    public String toString() { return (name == null ? "" : name) + "/" + getHostAddress(); }
}
