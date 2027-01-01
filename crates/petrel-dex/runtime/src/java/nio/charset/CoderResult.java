// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;

public class CoderResult {
    public static final CoderResult UNDERFLOW = new CoderResult(0);
    public static final CoderResult OVERFLOW = new CoderResult(1);

    private final int kind;

    CoderResult(int kind) {
        this.kind = kind;
    }

    public boolean isUnderflow() { return kind == 0; }
    public boolean isOverflow() { return kind == 1; }
    public boolean isError() { return kind > 1; }
    public boolean isMalformed() { return kind == 2; }
    public boolean isUnmappable() { return kind == 3; }
    public int length() { return 1; }

    public void throwException() throws CharacterCodingException {
        if (kind == 0) throw new BufferUnderflowException();
        if (kind == 1) throw new BufferOverflowException();
        throw new CharacterCodingException();
    }
}
