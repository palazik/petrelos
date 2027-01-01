// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public final class Paths {
    private Paths() {}

    public static Path get(String first, String... more) {
        StringBuilder out = new StringBuilder(first);
        for (String part : more) out.append('/').append(part);
        return new Path(new java.io.File(out.toString()));
    }

    public static Path get(java.net.URI uri) { return new Path(new java.io.File(uri)); }
}
