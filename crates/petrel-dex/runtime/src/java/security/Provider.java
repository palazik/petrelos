// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public abstract class Provider extends java.util.Properties {
    private final String name, info;
    private final double version;
    protected Provider(String name, double version, String info) {
        this.name = name;
        this.version = version;
        this.info = info;
    }
    public String getName() { return name; }
    public double getVersion() { return version; }
    public String getInfo() { return info; }
    public String toString() { return name + " version " + version; }
}
