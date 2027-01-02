// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public final class DatagramPacket {
    private byte[] data;
    private int at, length;
    private InetAddress address;
    private int port = -1;
    public DatagramPacket(byte[] data, int length) { this(data, 0, length, null, -1); }
    public DatagramPacket(byte[] data, int at, int length) { this(data, at, length, null, -1); }
    public DatagramPacket(byte[] data, int length, InetAddress address, int port) { this(data, 0, length, address, port); }
    public DatagramPacket(byte[] data, int length, SocketAddress to) { this(data, 0, length, ((InetSocketAddress) to).getAddress(), ((InetSocketAddress) to).getPort()); }
    public DatagramPacket(byte[] data, int at, int length, InetAddress address, int port) {
        setData(data, at, length);
        this.address = address;
        this.port = port;
    }
    public byte[] getData() { return data; }
    public int getOffset() { return at; }
    public int getLength() { return length; }
    public InetAddress getAddress() { return address; }
    public int getPort() { return port; }
    public SocketAddress getSocketAddress() { return new InetSocketAddress(address, port); }
    public void setData(byte[] data) { setData(data, 0, data.length); }
    public void setData(byte[] data, int at, int length) {
        petrel.Files.check(data.length, at, length);
        this.data = data;
        this.at = at;
        this.length = length;
    }
    public void setLength(int length) { setData(data, at, length); }
    public void setAddress(InetAddress address) { this.address = address; }
    public void setPort(int port) { this.port = port; }
    public DatagramPacket(byte[] data, int at, int length, SocketAddress to) { this(data, at, length); setSocketAddress(to); }

    public void setSocketAddress(SocketAddress to) {
        if (!(to instanceof InetSocketAddress)) throw new IllegalArgumentException("unsupported address type");
        InetSocketAddress one = (InetSocketAddress) to;
        if (one.isUnresolved()) throw new IllegalArgumentException("unresolved address");
        address = one.getAddress();
        port = one.getPort();
    }
}
