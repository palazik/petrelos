// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

public class MalformedInputException extends CharacterCodingException {
    private final int length;
    public MalformedInputException(int length) { this.length = length; }
    public int getInputLength() { return length; }
    public String getMessage() { return "Input length = " + length; }
}
