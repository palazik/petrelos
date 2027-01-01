// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class ResourceBundle {
    public static ResourceBundle getBundle(String name) {
        throw new MissingResourceException("Can't find bundle for base name " + name, name, "");
    }

    public static ResourceBundle getBundle(String name, Locale locale) { return getBundle(name); }
    protected abstract Object handleGetObject(String key);
    public abstract Enumeration<String> getKeys();

    public final Object getObject(String key) {
        Object value = handleGetObject(key);
        if (value == null) throw new MissingResourceException("Can't find resource for " + key, getClass().getName(), key);
        return value;
    }

    public final String getString(String key) { return (String) getObject(key); }
}
