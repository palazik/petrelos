// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.IOException;

public abstract class FileStore {
    protected FileStore() {}
    public abstract String name();
    public abstract String type();
    public abstract boolean isReadOnly();
    public abstract long getTotalSpace() throws IOException;
    public abstract long getUsableSpace() throws IOException;
    public abstract long getUnallocatedSpace() throws IOException;
    public long getBlockSize() throws IOException { throw new UnsupportedOperationException(); }
    public abstract boolean supportsFileAttributeView(Class<? extends java.nio.file.attribute.FileAttributeView> type);
    public abstract boolean supportsFileAttributeView(String name);
    public abstract Object getAttribute(String attribute) throws IOException;
}
