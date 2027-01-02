// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.io.UnsupportedEncodingException;

public abstract class Handler {
    private Level level = Level.ALL;
    private Filter filter;
    private Formatter formatter;
    private String encoding;
    private ErrorManager errors = new ErrorManager();

    protected Handler() {}

    public abstract void publish(LogRecord record);
    public abstract void flush();
    public abstract void close() throws SecurityException;

    public synchronized void setFormatter(Formatter formatter) {
        if (formatter == null) throw new NullPointerException();
        this.formatter = formatter;
    }

    public Formatter getFormatter() { return formatter; }

    public synchronized void setEncoding(String name) throws UnsupportedEncodingException {
        if (name != null && !java.nio.charset.Charset.isSupported(name)) throw new UnsupportedEncodingException(name);
        encoding = name;
    }

    public String getEncoding() { return encoding; }
    public synchronized void setFilter(Filter filter) { this.filter = filter; }
    public Filter getFilter() { return filter; }

    public synchronized void setErrorManager(ErrorManager errors) {
        if (errors == null) throw new NullPointerException();
        this.errors = errors;
    }

    public ErrorManager getErrorManager() { return errors; }
    protected void reportError(String text, Exception error, int code) { errors.error(text, error, code); }

    public synchronized void setLevel(Level level) {
        if (level == null) throw new NullPointerException();
        this.level = level;
    }

    public Level getLevel() { return level; }

    public boolean isLoggable(LogRecord record) {
        int least = level.intValue();
        if (record == null || record.getLevel().intValue() < least || least == Level.OFF.intValue()) return false;
        return filter == null || filter.isLoggable(record);
    }
}
