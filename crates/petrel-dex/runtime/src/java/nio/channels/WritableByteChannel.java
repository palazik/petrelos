// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

public interface WritableByteChannel extends Channel {
    int write(java.nio.ByteBuffer in) throws java.io.IOException;
}
