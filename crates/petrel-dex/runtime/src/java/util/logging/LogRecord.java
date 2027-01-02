// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.time.Instant;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicLong;

public class LogRecord implements java.io.Serializable {
    private static final AtomicLong NEXT = new AtomicLong();

    private Level level;
    private String message, logger, className, method, bundleName;
    private long number = NEXT.getAndIncrement();
    private int thread = (int) Thread.currentThread().getId();
    private Instant time = Instant.now();
    private Throwable thrown;
    private ResourceBundle bundle;
    private Object[] parameters;

    public LogRecord(Level level, String message) {
        if (level == null) throw new NullPointerException();
        this.level = level;
        this.message = message;
    }

    public String getLoggerName() { return logger; }
    public void setLoggerName(String name) { logger = name; }
    public ResourceBundle getResourceBundle() { return bundle; }
    public void setResourceBundle(ResourceBundle bundle) { this.bundle = bundle; }
    public String getResourceBundleName() { return bundleName; }
    public void setResourceBundleName(String name) { bundleName = name; }
    public Level getLevel() { return level; }

    public void setLevel(Level level) {
        if (level == null) throw new NullPointerException();
        this.level = level;
    }

    public long getSequenceNumber() { return number; }
    public void setSequenceNumber(long number) { this.number = number; }
    public String getSourceClassName() { return className; }
    public void setSourceClassName(String name) { className = name; }
    public String getSourceMethodName() { return method; }
    public void setSourceMethodName(String name) { method = name; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Object[] getParameters() { return parameters; }
    public void setParameters(Object[] all) { parameters = all; }
    public int getThreadID() { return thread; }
    public void setThreadID(int number) { thread = number; }
    public long getMillis() { return time.toEpochMilli(); }
    public void setMillis(long millis) { time = Instant.ofEpochMilli(millis); }
    public Instant getInstant() { return time; }

    public void setInstant(Instant time) {
        time.toEpochMilli();
        this.time = time;
    }

    public Throwable getThrown() { return thrown; }
    public void setThrown(Throwable thrown) { this.thrown = thrown; }
}
