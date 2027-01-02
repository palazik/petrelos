// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

public class SimpleFormatter extends Formatter {
    public String format(LogRecord record) {
        StringBuilder out = new StringBuilder(new java.util.Date(record.getMillis()).toString()).append(' ');
        if (record.getSourceClassName() == null) out.append(record.getLoggerName());
        else out.append(record.getSourceClassName());
        if (record.getSourceMethodName() != null) out.append(' ').append(record.getSourceMethodName());
        out.append('\n').append(record.getLevel().getLocalizedName()).append(": ").append(formatMessage(record)).append('\n');
        if (record.getThrown() != null) {
            java.io.StringWriter trace = new java.io.StringWriter();
            record.getThrown().printStackTrace(new java.io.PrintWriter(trace, true));
            out.append(trace);
        }
        return out.toString();
    }
}
