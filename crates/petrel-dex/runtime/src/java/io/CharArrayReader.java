// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class CharArrayReader extends StringReader {
    public CharArrayReader(char[] text) {
        super(new String(text));
    }

    public CharArrayReader(char[] text, int start, int count) {
        super(new String(text, start, count));
    }
}
