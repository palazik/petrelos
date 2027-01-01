// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class MissingResourceException extends RuntimeException {
    public MissingResourceException(String message, String owner, String key) {
        super(message);
    }
}
