// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

public class ErrorManager {
    public static final int GENERIC_FAILURE = 0, WRITE_FAILURE = 1, FLUSH_FAILURE = 2, CLOSE_FAILURE = 3, OPEN_FAILURE = 4, FORMAT_FAILURE = 5;

    private boolean said;

    /** Only the first one is told. */
    public synchronized void error(String text, Exception error, int code) {
        if (said) return;
        said = true;
        System.err.println("java.util.logging.ErrorManager: " + code + (text == null ? "" : ": " + text));
    }
}
