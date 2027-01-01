// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;

public class CharsetDecoder {
    private final Charset charset;
    private boolean report = true;

    CharsetDecoder(Charset charset) {
        this.charset = charset;
    }

    public final Charset charset() { return charset; }
    public final CharsetDecoder reset() { return this; }
    public final float maxCharsPerByte() { return 1; }
    public final float averageCharsPerByte() { return 1; }

    public final CharsetDecoder onMalformedInput(CodingErrorAction action) {
        report = action == CodingErrorAction.REPORT;
        return this;
    }

    public final CharsetDecoder onUnmappableCharacter(CodingErrorAction action) { return this; }

    public final CharBuffer decode(ByteBuffer bytes) throws CharacterCodingException {
        CharBuffer out = charset.decode(bytes);
        if (report && out.toString().indexOf('\ufffd') >= 0) throw new CharacterCodingException();
        return out;
    }

    public final CoderResult decode(ByteBuffer bytes, CharBuffer out, boolean last) {
        while (bytes.hasRemaining() && out.hasRemaining()) {
            // As many as surely fit, and never half a letter.
            byte[] part = new byte[Math.min(bytes.remaining(), Math.max(out.remaining(), 4))];
            int at = bytes.position();
            bytes.get(part);
            int whole = last && !bytes.hasRemaining() ? part.length : charset.petrelWhole(part, part.length);
            String text = new String(part, 0, whole, charset);
            if (text.length() > out.remaining()) {
                bytes.position(at);
                return CoderResult.OVERFLOW;
            }
            bytes.position(at + whole);
            if (report && text.indexOf('\ufffd') >= 0) return new CoderResult(2);
            out.put(text);
            if (whole == 0) break;
        }
        return bytes.hasRemaining() && !out.hasRemaining() ? CoderResult.OVERFLOW : CoderResult.UNDERFLOW;
    }

    public final CoderResult flush(CharBuffer out) { return CoderResult.UNDERFLOW; }
}
