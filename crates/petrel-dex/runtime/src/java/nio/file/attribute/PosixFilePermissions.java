// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

import java.util.EnumSet;
import java.util.Set;

public final class PosixFilePermissions {
    private PosixFilePermissions() {}

    public static String toString(Set<PosixFilePermission> all) {
        StringBuilder out = new StringBuilder();
        for (PosixFilePermission one : PosixFilePermission.values()) out.append(all.contains(one) ? "rwx".charAt(one.ordinal() % 3) : '-');
        return out.toString();
    }

    public static Set<PosixFilePermission> fromString(String text) {
        if (text.length() != 9) throw new IllegalArgumentException("Invalid mode");
        Set<PosixFilePermission> out = EnumSet.noneOf(PosixFilePermission.class);
        for (PosixFilePermission one : PosixFilePermission.values()) {
            char c = text.charAt(one.ordinal());
            if (c == "rwx".charAt(one.ordinal() % 3)) out.add(one);
            else if (c != '-') throw new IllegalArgumentException("Invalid mode");
        }
        return out;
    }

    public static FileAttribute<Set<PosixFilePermission>> asFileAttribute(Set<PosixFilePermission> all) {
        Set<PosixFilePermission> copy = EnumSet.noneOf(PosixFilePermission.class);
        copy.addAll(all);
        return new FileAttribute<Set<PosixFilePermission>>() {
            public String name() { return "posix:permissions"; }
            public Set<PosixFilePermission> value() { return java.util.Collections.unmodifiableSet(copy); }
        };
    }
}
