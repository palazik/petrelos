// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public final class VersionedPackage {
    private final String name;
    private final long version;

    public VersionedPackage(String name, int version) {
        this(name, (long) version);
    }

    public VersionedPackage(String name, long version) {
        this.name = name;
        this.version = version;
    }

    public String getPackageName() { return name; }
    public int getVersionCode() { return (int) version; }
    public long getLongVersionCode() { return version; }
}
