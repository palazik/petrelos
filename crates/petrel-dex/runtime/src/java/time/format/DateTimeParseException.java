// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.format;

public class DateTimeParseException extends java.time.DateTimeException {
    private final String text;
    private final int index;

    public DateTimeParseException(String message, CharSequence text, int index) { this(message, text, index, null); }

    public DateTimeParseException(String message, CharSequence text, int index, Throwable cause) {
        super(message, cause);
        this.text = text.toString();
        this.index = index;
    }

    public String getParsedString() { return text; }
    public int getErrorIndex() { return index; }
}
