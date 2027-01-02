// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;

public class CoderResult {
    public static final CoderResult UNDERFLOW = new CoderResult(0, 0);
    public static final CoderResult OVERFLOW = new CoderResult(1, 0);

    private final int kind, length;

    private CoderResult(int kind, int length) {
        this.kind = kind;
        this.length = length;
    }

    private static CoderResult bad(int kind, int length) {
        if (length <= 0) throw new IllegalArgumentException("Non-positive length");
        return new CoderResult(kind, length);
    }

    public static CoderResult malformedForLength(int length) { return bad(2, length); }
    public static CoderResult unmappableForLength(int length) { return bad(3, length); }
    public boolean isUnderflow() { return kind == 0; }
    public boolean isOverflow() { return kind == 1; }
    public boolean isError() { return kind > 1; }
    public boolean isMalformed() { return kind == 2; }
    public boolean isUnmappable() { return kind == 3; }

    public int length() {
        if (!isError()) throw new UnsupportedOperationException();
        return length;
    }

    public void throwException() throws CharacterCodingException {
        if (kind == 0) throw new BufferUnderflowException();
        if (kind == 1) throw new BufferOverflowException();
        throw kind == 2 ? new MalformedInputException(length) : new UnmappableCharacterException(length);
    }

    public String toString() { return new String[] {"UNDERFLOW", "OVERFLOW", "MALFORMED", "UNMAPPABLE"}[kind] + (isError() ? "[" + length + "]" : ""); }
}
