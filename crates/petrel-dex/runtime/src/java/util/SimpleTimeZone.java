// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class SimpleTimeZone extends TimeZone {
    private int offset;

    public SimpleTimeZone(int offset, String id) {
        this.offset = offset;
        setID(id);
    }

    public int getRawOffset() { return offset; }
    public void setRawOffset(int millis) { offset = millis; }
}
