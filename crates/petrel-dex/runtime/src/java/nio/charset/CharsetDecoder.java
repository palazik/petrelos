// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;

public class CharsetDecoder {
    private final Charset charset;
    private String instead = "\ufffd";

    CharsetDecoder(Charset charset) {
        this.charset = charset;
    }

    private CodingErrorAction malformed = CodingErrorAction.REPORT, unmappable = CodingErrorAction.REPORT;
    public final Charset charset() { return charset; }
    public CodingErrorAction malformedInputAction() { return malformed; }
    public CodingErrorAction unmappableCharacterAction() { return unmappable; }

    public final CharsetDecoder reset() { return this; }

    public final CharsetDecoder onMalformedInput(CodingErrorAction action) {
        malformed = java.util.Objects.requireNonNull(action, "Null action");
        return this;
    }

    public final CharsetDecoder onUnmappableCharacter(CodingErrorAction action) {
        unmappable = java.util.Objects.requireNonNull(action, "Null action");
        return this;
    }

    public final float maxCharsPerByte() { return 1; }
    public final float averageCharsPerByte() { return 1; }
    public final String replacement() { return instead; }
    public boolean isAutoDetecting() { return false; }

    public final CharsetDecoder replaceWith(String text) {
        if (text.isEmpty()) throw new IllegalArgumentException("Empty replacement");
        if (text.length() > maxCharsPerByte()) throw new IllegalArgumentException("Replacement too long");
        instead = text;
        return this;
    }

    public final CharBuffer decode(ByteBuffer bytes) throws CharacterCodingException {
        CharBuffer out = CharBuffer.allocate(bytes.remaining() + 1);
        CoderResult result = decode(bytes, out, true);
        if (!result.isUnderflow()) result.throwException();
        return out.flip();
    }

    /** Where the first wrong bytes are, and how many: both in one number. Below zero if there are none. */
    private long wrong(byte[] bytes, int count) {
        if (charset.kind == 2) {
            for (int i = 0; i < count; i++) if (bytes[i] < 0) return (long) i << 32 | 1;
            return -1;
        }
        if (charset.kind != 0) return -1;
        for (int i = 0; i < count; ) {
            int first = bytes[i] & 255;
            if (first < 0x80) {
                i++;
                continue;
            }
            int more = first < 0xc2 || first > 0xf4 ? 0 : first < 0xe0 ? 1 : first < 0xf0 ? 2 : 3, size = 1;
            while (size <= more && i + size < count) {
                int next = bytes[i + size] & 255;
                int least = size > 1 ? 0x80 : first == 0xe0 ? 0xa0 : first == 0xf0 ? 0x90 : 0x80, most = size > 1 ? 0xbf : first == 0xed ? 0x9f : first == 0xf4 ? 0x8f : 0xbf;
                if (next < least || next > most) break;
                size++;
            }
            if (more == 0 || size <= more) return (long) i << 32 | size;
            i += size;
        }
        return -1;
    }

    public final CoderResult decode(ByteBuffer bytes, CharBuffer out, boolean last) {
        while (bytes.hasRemaining()) {
            if (!out.hasRemaining()) return CoderResult.OVERFLOW;
            // As many as surely fit, and never half a letter.
            byte[] part = new byte[Math.min(bytes.remaining(), Math.max(out.remaining(), 4))];
            int at = bytes.position();
            bytes.get(part);
            int whole = last && !bytes.hasRemaining() ? part.length : charset.petrelWhole(part, part.length);
            String text = new String(part, 0, whole, charset);
            long wrong = text.indexOf('\ufffd') < 0 ? -1 : wrong(part, whole);
            if (wrong >= 0) text = new String(part, 0, whole = (int) (wrong >> 32), charset);
            if (text.length() > out.remaining()) {
                bytes.position(at);
                return CoderResult.OVERFLOW;
            }
            out.put(text);
            bytes.position(at + whole);
            if (wrong >= 0) {
                int count = (int) wrong;
                if (malformed == CodingErrorAction.REPORT) return CoderResult.malformedForLength(count);
                if (malformed == CodingErrorAction.REPLACE) {
                    if (out.remaining() < instead.length()) return CoderResult.OVERFLOW;
                    out.put(instead);
                }
                bytes.position(at + whole + count);
            } else if (whole == 0) {
                break;
            }
        }
        return CoderResult.UNDERFLOW;
    }

    public final CoderResult flush(CharBuffer out) { return CoderResult.UNDERFLOW; }
}
