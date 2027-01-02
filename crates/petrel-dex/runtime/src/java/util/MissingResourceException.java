// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class MissingResourceException extends RuntimeException {
    private final String type, key;

    public MissingResourceException(String message, String type, String key) {
        super(message);
        this.type = type;
        this.key = key;
    }

    public String getClassName() { return type; }
    public String getKey() { return key; }
}
