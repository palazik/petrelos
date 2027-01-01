// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public final class Paths {
    private Paths() {}

    public static Path get(String first, String... more) {
        StringBuilder out = new StringBuilder(first);
        for (String part : more) if (!part.isEmpty()) out.append(out.length() == 0 ? "" : "/").append(part);
        return Place.of(out.toString());
    }

    public static Path get(java.net.URI uri) { return Place.of(new java.io.File(uri).getPath()); }
}
