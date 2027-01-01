// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public interface Closeable extends AutoCloseable {
    void close() throws IOException;
}
