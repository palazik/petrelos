// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class OptionalDataException extends ObjectStreamException {
    public int length;
    public boolean eof;
    OptionalDataException(int length, boolean eof) { this.length = length; this.eof = eof; }
}
