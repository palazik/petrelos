// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;

public final class FileSystems {
    private FileSystems() {}

    private static final FileSystem ONE = new FileSystem() {
        public boolean isOpen() { return true; }
        public boolean isReadOnly() { return false; }
        public String getSeparator() { return "/"; }
        public Path getPath(String first, String... more) { return Paths.get(first, more); }
        public Iterable<Path> getRootDirectories() { return Collections.singletonList(Paths.get("/")); }
        public Set<String> supportedFileAttributeViews() { return Collections.singleton("basic"); }
        public void close() throws IOException { throw new UnsupportedOperationException(); }
    };

    public static FileSystem getDefault() { return ONE; }
}
