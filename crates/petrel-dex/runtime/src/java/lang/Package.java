// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class Package {
    private final String name;

    Package(String name) {
        this.name = name;
    }

    public String getName() { return name; }
    public String toString() { return "package " + name; }
    public String getImplementationVersion() { return null; }
    public static Package getPackage(String name) { return new Package(name); }
}
