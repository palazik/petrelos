// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.IOException;
import java.io.InputStream;

public abstract class ResourceBundle {
    /** How to find them. What an app changes here about forms and places is used. */
    public static class Control {
        public static final List<String> FORMAT_DEFAULT = Collections.unmodifiableList(Arrays.asList("java.class", "java.properties"));
        public static final List<String> FORMAT_CLASS = Collections.singletonList("java.class");
        public static final List<String> FORMAT_PROPERTIES = Collections.singletonList("java.properties");
        public static final long TTL_DONT_CACHE = -1, TTL_NO_EXPIRATION_CONTROL = -2;
        private static final Control PLAIN = new Control();
        private List<String> forms = FORMAT_DEFAULT;
        private boolean falls = true;

        protected Control() {}

        private static Control of(List<String> forms, boolean falls) {
            if (!forms.equals(FORMAT_DEFAULT) && !forms.equals(FORMAT_CLASS) && !forms.equals(FORMAT_PROPERTIES)) throw new IllegalArgumentException();
            Control out = new Control();
            out.forms = forms;
            out.falls = falls;
            return out;
        }

        public static final Control getControl(List<String> forms) { return of(forms, true); }
        public static final Control getNoFallbackControl(List<String> forms) { return of(forms, false); }
        public List<String> getFormats(String name) { Objects.requireNonNull(name); return forms; }

        public List<Locale> getCandidateLocales(String name, Locale locale) {
            Objects.requireNonNull(name);
            List<Locale> out = new ArrayList<>();
            String language = locale.getLanguage(), country = locale.getCountry(), variant = locale.getVariant();
            if (!variant.isEmpty()) out.add(new Locale(language, country, variant));
            if (!country.isEmpty()) out.add(new Locale(language, country));
            if (!language.isEmpty()) out.add(new Locale(language));
            out.add(Locale.ROOT);
            return out;
        }

        public Locale getFallbackLocale(String name, Locale locale) {
            Objects.requireNonNull(name);
            Locale own = Locale.getDefault();
            return !falls || locale.equals(own) ? null : own;
        }

        public ResourceBundle newBundle(String name, Locale locale, String form, ClassLoader loader, boolean again) throws IllegalAccessException, InstantiationException, IOException {
            String full = toBundleName(name, locale);
            if (form.equals("java.class")) {
                try {
                    Class<?> type = Class.forName(full, true, loader);
                    return ResourceBundle.class.isAssignableFrom(type) ? (ResourceBundle) type.newInstance() : null;
                } catch (ClassNotFoundException e) {
                    return null;
                }
            }
            if (!form.equals("java.properties")) throw new IllegalArgumentException("unknown format: " + form);
            try (InputStream in = loader.getResourceAsStream(toResourceName(full, "properties"))) { return in == null ? null : new PropertyResourceBundle(in); }
        }

        public long getTimeToLive(String name, Locale locale) { return TTL_NO_EXPIRATION_CONTROL; }
        public boolean needsReload(String name, Locale locale, String form, ClassLoader loader, ResourceBundle old, long when) { return false; }

        public String toBundleName(String name, Locale locale) {
            String language = locale.getLanguage(), country = locale.getCountry(), variant = locale.getVariant();
            if (language.isEmpty() && country.isEmpty() && variant.isEmpty()) return name;
            return name + "_" + language + (country.isEmpty() && variant.isEmpty() ? "" : "_" + country) + (variant.isEmpty() ? "" : "_" + variant);
        }

        public final String toResourceName(String name, String end) { return name.replace('.', '/') + "." + end; }
    }

    private static final Map<String, ResourceBundle> KEPT = new HashMap<>();

    protected ResourceBundle parent;
    private Locale locale;
    private String name;

    public ResourceBundle() {}

    public static final ResourceBundle getBundle(String name) { return getBundle(name, Locale.getDefault(), ClassLoader.getSystemClassLoader(), Control.PLAIN); }
    public static final ResourceBundle getBundle(String name, Control how) { return getBundle(name, Locale.getDefault(), ClassLoader.getSystemClassLoader(), how); }
    public static final ResourceBundle getBundle(String name, Locale locale) { return getBundle(name, locale, ClassLoader.getSystemClassLoader(), Control.PLAIN); }
    public static final ResourceBundle getBundle(String name, Locale locale, Control how) { return getBundle(name, locale, ClassLoader.getSystemClassLoader(), how); }
    public static ResourceBundle getBundle(String name, Locale locale, ClassLoader loader) { return getBundle(name, locale, loader, Control.PLAIN); }

    public static ResourceBundle getBundle(String name, Locale locale, ClassLoader loader, Control how) {
        if (loader == null || how == null) throw new NullPointerException();
        ResourceBundle root = null;
        for (Locale place = locale; place != null; place = how.getFallbackLocale(name, place)) {
            List<Locale> all = how.getCandidateLocales(name, place);
            ResourceBundle first = null, last = null;
            for (Locale one : all) {
                ResourceBundle found = find(name, one, loader, how);
                if (found == null) continue;
                if (first == null) first = found;
                else if (last.parent == null) last.setParent(found);
                last = found;
            }
            // Only the plain one is taken when there is nothing better at any place.
            if (first != null && (!Locale.ROOT.equals(first.locale) || all.size() == 1)) return first;
            if (root == null) root = first;
        }
        if (root != null) return root;
        throw new MissingResourceException("Can't find bundle for base name " + name + ", locale " + locale, name + "_" + locale, "");
    }

    private static ResourceBundle find(String name, Locale locale, ClassLoader loader, Control how) {
        String key = name + "\n" + locale;
        boolean keep = how.getTimeToLive(name, locale) != Control.TTL_DONT_CACHE && how.getClass() == Control.class;
        synchronized (KEPT) {
            ResourceBundle there = keep ? KEPT.get(key) : null;
            if (there != null) return there;
        }
        for (String form : how.getFormats(name)) {
            try {
                ResourceBundle made = how.newBundle(name, locale, form, loader, false);
                if (made == null) continue;
                made.locale = locale;
                made.name = name;
                if (keep) synchronized (KEPT) { KEPT.put(key, made); }
                return made;
            } catch (ReflectiveOperationException | IOException e) {
                MissingResourceException out = new MissingResourceException("Can't find bundle for base name " + name + ", locale " + locale, name + "_" + locale, "");
                out.initCause(e);
                throw out;
            }
        }
        return null;
    }

    public static final void clearCache() { synchronized (KEPT) { KEPT.clear(); } }
    public static final void clearCache(ClassLoader loader) { clearCache(); }

    protected abstract Object handleGetObject(String key);
    public abstract Enumeration<String> getKeys();
    public String getBaseBundleName() { return name; }
    public Locale getLocale() { return locale; }
    protected void setParent(ResourceBundle parent) { this.parent = parent; }

    public final Object getObject(String key) {
        for (ResourceBundle one = this; one != null; one = one.parent) {
            Object value = one.handleGetObject(key);
            if (value != null) return value;
        }
        throw new MissingResourceException("Can't find resource for bundle " + getClass().getName() + ", key " + key, getClass().getName(), key);
    }

    public final String getString(String key) { return (String) getObject(key); }
    public final String[] getStringArray(String key) { return (String[]) getObject(key); }

    public boolean containsKey(String key) {
        Objects.requireNonNull(key);
        for (ResourceBundle one = this; one != null; one = one.parent) if (one.handleGetObject(key) != null) return true;
        return false;
    }

    public Set<String> keySet() {
        Set<String> out = new HashSet<>();
        for (ResourceBundle one = this; one != null; one = one.parent) out.addAll(one.handleKeySet());
        return out;
    }

    protected Set<String> handleKeySet() {
        Set<String> out = new HashSet<>();
        for (Enumeration<String> all = getKeys(); all.hasMoreElements(); ) {
            String key = all.nextElement();
            if (handleGetObject(key) != null) out.add(key);
        }
        return out;
    }
}
