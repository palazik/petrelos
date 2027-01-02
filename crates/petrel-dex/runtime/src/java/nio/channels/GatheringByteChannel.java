// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;

public interface GatheringByteChannel extends WritableByteChannel {
    long write(ByteBuffer[] in, int from, int count) throws IOException;
    long write(ByteBuffer[] in) throws IOException;
}
