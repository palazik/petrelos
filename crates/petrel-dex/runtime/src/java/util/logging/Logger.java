// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.util.ResourceBundle;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

public class Logger {
    public static final String GLOBAL_LOGGER_NAME = "global";
    @Deprecated
    public static final Logger global = new Logger(GLOBAL_LOGGER_NAME, null);

    private final String name, bundleName;
    private ResourceBundle bundle;
    private final CopyOnWriteArrayList<Handler> handlers = new CopyOnWriteArrayList<>();
    private volatile Level level;
    private volatile Filter filter;
    private volatile Logger parent;
    private volatile boolean useParents = true;

    protected Logger(String name, String bundleName) {
        this.name = name;
        this.bundleName = bundleName;
        if (bundleName != null) bundle = ResourceBundle.getBundle(bundleName);
    }

    public static final Logger getGlobal() {
        LogManager.getLogManager().addLogger(global);
        return global;
    }

    public static Logger getLogger(String name) { return getLogger(name, null); }

    public static Logger getLogger(String name, String bundle) {
        if (name == null) throw new NullPointerException();
        return name.equals(GLOBAL_LOGGER_NAME) ? getGlobal() : LogManager.getLogManager().demand(name, bundle);
    }

    public static Logger getAnonymousLogger() { return getAnonymousLogger(null); }

    public static Logger getAnonymousLogger(String bundle) {
        Logger out = new Logger(null, bundle);
        out.parent = LogManager.getLogManager().getLogger("");
        return out;
    }

    public ResourceBundle getResourceBundle() { return bundle; }
    public String getResourceBundleName() { return bundleName; }
    public void setResourceBundle(ResourceBundle bundle) { this.bundle = bundle; }
    public String getName() { return name; }
    public void setFilter(Filter filter) { this.filter = filter; }
    public Filter getFilter() { return filter; }
    public void setLevel(Level level) { this.level = level; }
    public Level getLevel() { return level; }

    public boolean isLoggable(Level asked) {
        Logger one = this;
        while (one.level == null && one.parent != null) one = one.parent;
        int least = (one.level == null ? Level.INFO : one.level).intValue();
        return asked.intValue() >= least && least != Level.OFF.intValue();
    }

    public void addHandler(Handler handler) {
        if (handler == null) throw new NullPointerException();
        handlers.add(handler);
    }

    public void removeHandler(Handler handler) { if (handler != null) handlers.remove(handler); }
    public Handler[] getHandlers() { return handlers.toArray(new Handler[0]); }
    public void setUseParentHandlers(boolean on) { useParents = on; }
    public boolean getUseParentHandlers() { return useParents; }
    public Logger getParent() { return parent; }

    public void setParent(Logger parent) {
        if (parent == null) throw new NullPointerException();
        this.parent = parent;
    }

    public void log(LogRecord record) {
        if (!isLoggable(record.getLevel()) || filter != null && !filter.isLoggable(record)) return;
        for (Logger one = this; one != null; one = one.useParents ? one.parent : null) {
            for (Handler handler : one.handlers) handler.publish(record);
        }
    }

    private void send(Level level, String from, String method, String text, Throwable thrown, Object... parameters) {
        LogRecord record = new LogRecord(level, text);
        record.setLoggerName(name);
        record.setSourceClassName(from);
        record.setSourceMethodName(method);
        record.setThrown(thrown);
        if (parameters != null && parameters.length > 0) record.setParameters(parameters);
        if (bundle != null) {
            record.setResourceBundle(bundle);
            record.setResourceBundleName(bundleName);
        }
        log(record);
    }

    public void log(Level level, String text) { if (isLoggable(level)) send(level, null, null, text, null); }
    public void log(Level level, Supplier<String> text) { if (isLoggable(level)) send(level, null, null, text.get(), null); }
    public void log(Level level, String text, Object one) { if (isLoggable(level)) send(level, null, null, text, null, one); }
    public void log(Level level, String text, Object[] all) { if (isLoggable(level)) send(level, null, null, text, null, all); }
    public void log(Level level, String text, Throwable thrown) { if (isLoggable(level)) send(level, null, null, text, thrown); }
    public void log(Level level, Throwable thrown, Supplier<String> text) { if (isLoggable(level)) send(level, null, null, text.get(), thrown); }
    public void logp(Level level, String from, String method, String text) { if (isLoggable(level)) send(level, from, method, text, null); }
    public void logp(Level level, String from, String method, Supplier<String> text) { if (isLoggable(level)) send(level, from, method, text.get(), null); }
    public void logp(Level level, String from, String method, String text, Object one) { if (isLoggable(level)) send(level, from, method, text, null, one); }
    public void logp(Level level, String from, String method, String text, Object[] all) { if (isLoggable(level)) send(level, from, method, text, null, all); }
    public void logp(Level level, String from, String method, String text, Throwable thrown) { if (isLoggable(level)) send(level, from, method, text, thrown); }
    public void logp(Level level, String from, String method, Throwable thrown, Supplier<String> text) { if (isLoggable(level)) send(level, from, method, text.get(), thrown); }
    public void entering(String from, String method) { logp(Level.FINER, from, method, "ENTRY"); }
    public void entering(String from, String method, Object one) { logp(Level.FINER, from, method, "ENTRY {0}", one); }

    public void entering(String from, String method, Object[] all) {
        StringBuilder text = new StringBuilder("ENTRY");
        for (int i = 0; all != null && i < all.length; i++) text.append(" {").append(i).append('}');
        logp(Level.FINER, from, method, text.toString(), all);
    }

    public void exiting(String from, String method) { logp(Level.FINER, from, method, "RETURN"); }
    public void exiting(String from, String method, Object result) { logp(Level.FINER, from, method, "RETURN {0}", result); }
    public void throwing(String from, String method, Throwable thrown) { logp(Level.FINER, from, method, "THROW", thrown); }
    public void severe(String text) { log(Level.SEVERE, text); }
    public void warning(String text) { log(Level.WARNING, text); }
    public void info(String text) { log(Level.INFO, text); }
    public void config(String text) { log(Level.CONFIG, text); }
    public void fine(String text) { log(Level.FINE, text); }
    public void finer(String text) { log(Level.FINER, text); }
    public void finest(String text) { log(Level.FINEST, text); }
    public void severe(Supplier<String> text) { log(Level.SEVERE, text); }
    public void warning(Supplier<String> text) { log(Level.WARNING, text); }
    public void info(Supplier<String> text) { log(Level.INFO, text); }
    public void config(Supplier<String> text) { log(Level.CONFIG, text); }
    public void fine(Supplier<String> text) { log(Level.FINE, text); }
    public void finer(Supplier<String> text) { log(Level.FINER, text); }
    public void finest(Supplier<String> text) { log(Level.FINEST, text); }
}
