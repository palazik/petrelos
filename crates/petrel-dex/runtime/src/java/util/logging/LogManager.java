// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;

public class LogManager {
    public static final String LOGGING_MXBEAN_NAME = "java.util.logging:type=Logging";
    private static final LogManager ONE = new LogManager();

    private final HashMap<String, Logger> all = new HashMap<>();

    /** Goes to the log of the phone, like everything else that an app says there. */
    private static final class ToLog extends Handler {
        public void publish(LogRecord record) {
            if (!isLoggable(record)) return;
            int level = record.getLevel().intValue();
            int priority = level >= 1000 ? android.util.Log.ERROR : level >= 900 ? android.util.Log.WARN : level >= 800 ? android.util.Log.INFO : android.util.Log.DEBUG;
            android.util.Log.println(priority, String.valueOf(record.getLoggerName()), getFormatter().format(record));
        }

        public void flush() {}
        public void close() {}
    }

    protected LogManager() {}

    static {
        Logger root = new Logger("", null);
        root.setLevel(Level.INFO);
        Handler log = new ToLog();
        log.setFormatter(new SimpleFormatter());
        root.addHandler(log);
        ONE.all.put("", root);
    }

    public static LogManager getLogManager() { return ONE; }

    /** Puts it between those whose names begin like its own. False if there is one already. */
    public synchronized boolean addLogger(Logger logger) {
        String name = logger.getName();
        if (name == null) throw new NullPointerException();
        if (all.containsKey(name)) return false;
        all.put(name, logger);
        logger.setParent(above(name));
        for (Logger one : all.values()) {
            if (one != logger && one.getName().startsWith(name + ".")) one.setParent(above(one.getName()));
        }
        return true;
    }

    private Logger above(String name) {
        for (int end = name.lastIndexOf('.'); end > 0; end = name.lastIndexOf('.', end - 1)) {
            Logger one = all.get(name.substring(0, end));
            if (one != null) return one;
        }
        return all.get("");
    }

    public synchronized Logger getLogger(String name) { return all.get(name); }
    public synchronized Enumeration<String> getLoggerNames() { return Collections.enumeration(new java.util.ArrayList<>(all.keySet())); }
    public String getProperty(String name) { return null; }
    public void readConfiguration() {}
    public void readConfiguration(java.io.InputStream in) {}
    public void checkAccess() {}

    public synchronized void reset() {
        for (Logger one : all.values()) {
            for (Handler handler : one.getHandlers()) {
                one.removeHandler(handler);
                try {
                    handler.close();
                } catch (Exception e) {
                    // It is gone anyway.
                }
            }
            one.setLevel(one.getName().isEmpty() ? Level.INFO : null);
        }
    }

    synchronized Logger demand(String name, String bundle) {
        Logger known = all.get(name);
        if (known != null) return known;
        Logger made = new Logger(name, bundle);
        addLogger(made);
        return made;
    }
}
