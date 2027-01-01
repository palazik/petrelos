// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;

public class CharsetEncoder {
    private final Charset charset;

    CharsetEncoder(Charset charset) {
        this.charset = charset;
    }

    public final Charset charset() { return charset; }
    public final CharsetEncoder reset() { return this; }
    public final CharsetEncoder onMalformedInput(CodingErrorAction action) { return this; }
    public final CharsetEncoder onUnmappableCharacter(CodingErrorAction action) { return this; }
    public final float maxBytesPerChar() { return charset.kind == 0 ? 3 : charset.kind < 3 ? 1 : 2; }
    public final float averageBytesPerChar() { return maxBytesPerChar(); }
    public boolean canEncode(char c) { return !Character.isSurrogate(c) && canEncode(String.valueOf(c)); }

    public boolean canEncode(CharSequence text) {
        int most = charset.kind == 1 ? 255 : charset.kind == 2 ? 127 : 65535;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) > most) return false;
        return true;
    }

    public final ByteBuffer encode(CharBuffer text) throws CharacterCodingException {
        ByteBuffer out = charset.encode(text);
        text.position(text.limit());
        return out;
    }

    public final CoderResult encode(CharBuffer text, ByteBuffer out, boolean last) {
        while (text.hasRemaining()) {
            int count = Character.isHighSurrogate(text.charAt(0)) && text.remaining() > 1 ? 2 : 1;
            byte[] bytes = text.subSequence(0, count).toString().getBytes(charset);
            if (bytes.length > out.remaining()) return CoderResult.OVERFLOW;
            out.put(bytes);
            text.position(text.position() + count);
        }
        return CoderResult.UNDERFLOW;
    }

    public final CoderResult flush(ByteBuffer out) { return CoderResult.UNDERFLOW; }
}
