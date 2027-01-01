// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class PathPermission extends android.os.PatternMatcher {
    private final String read, write;

    public PathPermission(String pattern, int kind, String read, String write) {
        super(pattern, kind);
        this.read = read;
        this.write = write;
    }

    public String getReadPermission() { return read; }
    public String getWritePermission() { return write; }
}
