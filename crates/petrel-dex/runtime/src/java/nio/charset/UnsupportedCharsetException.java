// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

public class UnsupportedCharsetException extends IllegalArgumentException {
    private final String name;

    public UnsupportedCharsetException(String name) {
        super(String.valueOf(name));
        this.name = name;
    }

    public String getCharsetName() { return name; }
}
