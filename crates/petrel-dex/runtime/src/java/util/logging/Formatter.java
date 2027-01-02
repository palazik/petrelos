// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.text.MessageFormat;
import java.util.MissingResourceException;

public abstract class Formatter {
    protected Formatter() {}

    public abstract String format(LogRecord record);
    public String getHead(Handler handler) { return ""; }
    public String getTail(Handler handler) { return ""; }

    public String formatMessage(LogRecord record) {
        String text = record.getMessage();
        if (record.getResourceBundle() != null) {
            try {
                text = record.getResourceBundle().getString(text);
            } catch (MissingResourceException e) {
                // Then it is the text itself.
            }
        }
        Object[] all = record.getParameters();
        if (all == null || all.length == 0 || text == null) return text;
        int at = -1;
        while ((at = text.indexOf('{', at + 1)) >= 0 && at + 1 < text.length()) {
            char next = text.charAt(at + 1);
            if (next < '0' || next > '9') continue;
            try {
                return MessageFormat.format(text, all);
            } catch (IllegalArgumentException e) {
                return text;
            }
        }
        return text;
    }
}
