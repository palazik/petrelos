// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

public interface Checksum {
    void update(int value);
    void update(byte[] bytes, int start, int count);
    long getValue();
    void reset();
}
