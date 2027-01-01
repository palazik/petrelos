// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;

public interface SeekableByteChannel extends ByteChannel {
    long position() throws IOException;
    SeekableByteChannel position(long place) throws IOException;
    long size() throws IOException;
    SeekableByteChannel truncate(long size) throws IOException;
}
