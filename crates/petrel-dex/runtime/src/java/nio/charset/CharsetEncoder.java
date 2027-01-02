// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;

public class CharsetEncoder {
    private final Charset charset;
    private byte[] instead = {'?'};

    CharsetEncoder(Charset charset) {
        this.charset = charset;
        if (charset.kind > 2 && charset.kind < 6) instead = "\ufffd".getBytes(charset);
    }

    private CodingErrorAction malformed = CodingErrorAction.REPORT, unmappable = CodingErrorAction.REPORT;
    public final Charset charset() { return charset; }
    public CodingErrorAction malformedInputAction() { return malformed; }
    public CodingErrorAction unmappableCharacterAction() { return unmappable; }

    public final CharsetEncoder reset() { return this; }

    public final CharsetEncoder onMalformedInput(CodingErrorAction action) {
        malformed = java.util.Objects.requireNonNull(action, "Null action");
        return this;
    }

    public final CharsetEncoder onUnmappableCharacter(CodingErrorAction action) {
        unmappable = java.util.Objects.requireNonNull(action, "Null action");
        return this;
    }

    public final float maxBytesPerChar() { return charset.kind == 0 ? 3 : charset.kind < 3 || charset.petrelSingle() ? 1 : 2; }
    public final float averageBytesPerChar() { return charset.kind == 0 ? 1.1f : maxBytesPerChar(); }
    public final byte[] replacement() { return instead.clone(); }
    public boolean isLegalReplacement(byte[] bytes) { return new String(bytes, charset).indexOf('\ufffd') < 0; }
    public boolean canEncode(char c) { return !Character.isSurrogate(c) && c <= most() && known(c); }
    /** Whether a letter of an older charset survives the way there and back. */
    private boolean known(char c) { return c < 128 || charset.kind < 6 || new String(String.valueOf(c).getBytes(charset), charset).charAt(0) == c; }
    private int most() { return charset.kind == 1 ? 255 : charset.kind == 2 ? 127 : 65535; }

    public final CharsetEncoder replaceWith(byte[] bytes) {
        if (bytes.length == 0) throw new IllegalArgumentException("Empty replacement");
        if (!isLegalReplacement(bytes)) throw new IllegalArgumentException("Illegal replacement");
        instead = bytes.clone();
        return this;
    }

    /** How many letters from here on can be written. */
    private int good(CharSequence text, int from, int end) {
        int most = most(), i = from;
        for (; i < end; i++) {
            char c = text.charAt(i);
            if (c > most || !known(c)) break;
            if (c < 0xd800 || c >= 0xe000) continue;
            if (!Character.isHighSurrogate(c) || i + 1 >= end || !Character.isLowSurrogate(text.charAt(i + 1))) break;
            i++;
        }
        return i - from;
    }

    public boolean canEncode(CharSequence text) { return good(text, 0, text.length()) == text.length(); }

    public final ByteBuffer encode(CharBuffer text) throws CharacterCodingException {
        ByteBuffer out = ByteBuffer.allocate((int) (text.remaining() * maxBytesPerChar()) + instead.length);
        CoderResult result = encode(text, out, true);
        if (!result.isUnderflow()) result.throwException();
        return out.flip();
    }

    public final CoderResult encode(CharBuffer text, ByteBuffer out, boolean last) {
        while (text.hasRemaining()) {
            int count = good(text, 0, Math.min(text.remaining(), Math.max(2, (int) (out.remaining() / maxBytesPerChar()))));
            if (count > 0) {
                byte[] bytes = text.subSequence(0, count).toString().getBytes(charset);
                if (bytes.length > out.remaining()) {
                    count = Character.isHighSurrogate(text.charAt(0)) ? 2 : 1;
                    bytes = text.subSequence(0, count).toString().getBytes(charset);
                    if (bytes.length > out.remaining()) return CoderResult.OVERFLOW;
                }
                out.put(bytes);
                text.position(text.position() + count);
                continue;
            }
            char c = text.charAt(0);
            boolean pair = Character.isHighSurrogate(c) && text.remaining() > 1 && Character.isLowSurrogate(text.charAt(1));
            if (Character.isHighSurrogate(c) && text.remaining() == 1 && !last) break;
            boolean half = Character.isSurrogate(c) && !pair;
            CodingErrorAction action = half ? malformedInputAction() : unmappableCharacterAction();
            if (action == CodingErrorAction.REPORT) return half ? CoderResult.malformedForLength(1) : CoderResult.unmappableForLength(pair ? 2 : 1);
            if (action == CodingErrorAction.REPLACE) {
                if (out.remaining() < instead.length) return CoderResult.OVERFLOW;
                out.put(instead);
            }
            text.position(text.position() + (pair ? 2 : 1));
        }
        return CoderResult.UNDERFLOW;
    }

    public final CoderResult flush(ByteBuffer out) { return CoderResult.UNDERFLOW; }
}
