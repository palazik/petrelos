// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

public interface ReadableByteChannel extends Channel {
    int read(java.nio.ByteBuffer out) throws java.io.IOException;
}
