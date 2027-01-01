// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PatternMatcher;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** Which intents somebody can handle. */
public class IntentFilter implements Parcelable {
    public static final int SYSTEM_HIGH_PRIORITY = 1000, SYSTEM_LOW_PRIORITY = -1000;
    public static final int MATCH_CATEGORY_MASK = 0xfff0000, MATCH_ADJUSTMENT_MASK = 0xffff, MATCH_ADJUSTMENT_NORMAL = 0x8000, MATCH_CATEGORY_EMPTY = 0x100000,
        MATCH_CATEGORY_SCHEME = 0x200000, MATCH_CATEGORY_HOST = 0x300000, MATCH_CATEGORY_PORT = 0x400000, MATCH_CATEGORY_PATH = 0x500000,
        MATCH_CATEGORY_SCHEME_SPECIFIC_PART = 0x580000, MATCH_CATEGORY_TYPE = 0x600000, NO_MATCH_TYPE = -1, NO_MATCH_DATA = -2, NO_MATCH_ACTION = -3,
        NO_MATCH_CATEGORY = -4;
    public static final Parcelable.Creator<IntentFilter> CREATOR = new Parcelable.Creator<IntentFilter>() {
        public IntentFilter createFromParcel(Parcel in) { return new IntentFilter((IntentFilter) in.readValue(null)); }
        public IntentFilter[] newArray(int size) { return new IntentFilter[size]; }
    };

    public static class MalformedMimeTypeException extends android.util.AndroidException {
        public MalformedMimeTypeException() {}

        public MalformedMimeTypeException(String name) {
            super(name);
        }
    }

    public static final class AuthorityEntry {
        private final String host;
        private final boolean wild;
        private final int port;

        public AuthorityEntry(String host, String port) {
            wild = host.startsWith("*");
            this.host = wild ? host.substring(1) : host;
            this.port = port == null ? -1 : Integer.parseInt(port);
        }

        public String getHost() { return wild ? "*" + host : host; }
        public int getPort() { return port; }

        public int match(Uri data) {
            String name = data.getHost();
            if (name == null || wild && name.length() < host.length()) return NO_MATCH_DATA;
            if (wild) name = name.substring(name.length() - host.length());
            if (!name.equalsIgnoreCase(host)) return NO_MATCH_DATA;
            if (port < 0) return MATCH_CATEGORY_HOST;
            return port == data.getPort() ? MATCH_CATEGORY_PORT : NO_MATCH_DATA;
        }

        public boolean equals(Object other) { return other instanceof AuthorityEntry && ((AuthorityEntry) other).getHost().equals(getHost()) && ((AuthorityEntry) other).port == port; }
        public int hashCode() { return host.hashCode() + port; }
    }

    private int priority, order;
    private final ArrayList<String> actions = new ArrayList<>(), categories = new ArrayList<>(), schemes = new ArrayList<>(), types = new ArrayList<>();
    private final ArrayList<AuthorityEntry> authorities = new ArrayList<>();
    private final ArrayList<PatternMatcher> paths = new ArrayList<>(), parts = new ArrayList<>();

    public IntentFilter() {}

    public IntentFilter(String action) {
        addAction(action);
    }

    public IntentFilter(String action, String type) throws MalformedMimeTypeException {
        addAction(action);
        addDataType(type);
    }

    public IntentFilter(IntentFilter other) {
        priority = other.priority;
        order = other.order;
        actions.addAll(other.actions);
        categories.addAll(other.categories);
        schemes.addAll(other.schemes);
        types.addAll(other.types);
        authorities.addAll(other.authorities);
        paths.addAll(other.paths);
        parts.addAll(other.parts);
    }

    public static IntentFilter create(String action, String type) {
        try {
            return new IntentFilter(action, type);
        } catch (MalformedMimeTypeException e) {
            throw new RuntimeException("Bad MIME type", e);
        }
    }

    private static <T> void add(ArrayList<T> list, T one) { if (!list.contains(one)) list.add(one); }

    public final void setPriority(int priority) { this.priority = priority; }
    public final int getPriority() { return priority; }
    public final void setOrder(int order) { this.order = order; }
    public final int getOrder() { return order; }
    public final void addAction(String action) { add(actions, action); }
    public final int countActions() { return actions.size(); }
    public final String getAction(int index) { return actions.get(index); }
    public final boolean hasAction(String action) { return action != null && actions.contains(action); }
    public final boolean matchAction(String action) { return hasAction(action); }
    public final Iterator<String> actionsIterator() { return actions.isEmpty() ? null : actions.iterator(); }
    public final void addCategory(String category) { add(categories, category); }
    public final int countCategories() { return categories.size(); }
    public final String getCategory(int index) { return categories.get(index); }
    public final boolean hasCategory(String category) { return category != null && categories.contains(category); }
    public final Iterator<String> categoriesIterator() { return categories.isEmpty() ? null : categories.iterator(); }
    public final void addDataScheme(String scheme) { add(schemes, scheme); }
    public final int countDataSchemes() { return schemes.size(); }
    public final String getDataScheme(int index) { return schemes.get(index); }
    public final boolean hasDataScheme(String scheme) { return schemes.contains(scheme); }
    public final Iterator<String> schemesIterator() { return schemes.isEmpty() ? null : schemes.iterator(); }
    public final void addDataAuthority(String host, String port) { authorities.add(new AuthorityEntry(host, port)); }
    public final int countDataAuthorities() { return authorities.size(); }
    public final AuthorityEntry getDataAuthority(int index) { return authorities.get(index); }
    public final boolean hasDataAuthority(Uri data) { return matchDataAuthority(data) >= 0; }
    public final Iterator<AuthorityEntry> authoritiesIterator() { return authorities.isEmpty() ? null : authorities.iterator(); }
    public final void addDataPath(String path, int kind) { paths.add(new PatternMatcher(path, kind)); }
    public final int countDataPaths() { return paths.size(); }
    public final PatternMatcher getDataPath(int index) { return paths.get(index); }
    public final boolean hasDataPath(String data) { return fits(paths, data); }
    public final Iterator<PatternMatcher> pathsIterator() { return paths.isEmpty() ? null : paths.iterator(); }
    public final void addDataSchemeSpecificPart(String part, int kind) { parts.add(new PatternMatcher(part, kind)); }
    public final int countDataSchemeSpecificParts() { return parts.size(); }
    public final PatternMatcher getDataSchemeSpecificPart(int index) { return parts.get(index); }
    public final boolean hasDataSchemeSpecificPart(String data) { return fits(parts, data); }
    public final Iterator<PatternMatcher> schemeSpecificPartsIterator() { return parts.isEmpty() ? null : parts.iterator(); }
    public final int countDataTypes() { return types.size(); }
    public final boolean hasDataType(String type) { return fitsType(type); }
    public final Iterator<String> typesIterator() { return types.isEmpty() ? null : types.iterator(); }
    public final String getDataType(int index) { return types.get(index); }

    public final void addDataType(String type) throws MalformedMimeTypeException {
        int slash = type.indexOf('/');
        if (slash <= 0 || type.length() < slash + 2) throw new MalformedMimeTypeException(type);
        add(types, type);
    }

    private static boolean fits(ArrayList<PatternMatcher> all, String text) {
        for (PatternMatcher one : all) if (one.match(text)) return true;
        return false;
    }

    private boolean fitsType(String type) {
        if (type == null) return false;
        if (types.contains(type) || type.equals("*/*") && !types.isEmpty() || types.contains("*/*")) return true;
        int slash = type.indexOf('/');
        if (slash < 0) return false;
        String start = type.substring(0, slash + 1);
        if (types.contains(start + "*")) return true;
        if (!type.endsWith("/*")) return false;
        for (String one : types) if (one.startsWith(start)) return true;
        return false;
    }

    public final int matchDataAuthority(Uri data) {
        if (data == null) return NO_MATCH_DATA;
        int best = NO_MATCH_DATA;
        for (AuthorityEntry one : authorities) best = Math.max(best, one.match(data));
        return best;
    }

    public final int matchData(String type, String scheme, Uri data) {
        if (types.isEmpty() && schemes.isEmpty()) return type == null && data == null ? MATCH_CATEGORY_EMPTY + MATCH_ADJUSTMENT_NORMAL : NO_MATCH_DATA;
        int match = MATCH_CATEGORY_EMPTY;
        if (!schemes.isEmpty()) {
            if (!schemes.contains(scheme == null ? "" : scheme)) return NO_MATCH_DATA;
            match = MATCH_CATEGORY_SCHEME;
            boolean part = !parts.isEmpty() && data != null && fits(parts, data.getSchemeSpecificPart());
            if (part) {
                match = MATCH_CATEGORY_SCHEME_SPECIFIC_PART;
            } else if (!authorities.isEmpty()) {
                int authority = matchDataAuthority(data);
                if (authority < 0) return NO_MATCH_DATA;
                match = authority;
                if (!paths.isEmpty()) {
                    if (!fits(paths, data.getPath())) return NO_MATCH_DATA;
                    match = MATCH_CATEGORY_PATH;
                }
            } else if (!parts.isEmpty()) {
                return NO_MATCH_DATA;
            }
        } else if (scheme != null && !scheme.isEmpty() && !scheme.equals("content") && !scheme.equals("file")) {
            return NO_MATCH_DATA;
        }
        if (!types.isEmpty()) {
            if (!fitsType(type)) return NO_MATCH_TYPE;
            match = MATCH_CATEGORY_TYPE;
        } else if (type != null) {
            return NO_MATCH_TYPE;
        }
        return match + MATCH_ADJUSTMENT_NORMAL;
    }

    /** The first category that is missing here, or null. */
    public final String matchCategories(Set<String> wanted) {
        if (wanted != null) for (String one : wanted) if (!categories.contains(one)) return one;
        return null;
    }

    public final int match(ContentResolver resolver, Intent intent, boolean resolve, String tag) {
        return match(intent.getAction(), resolve ? intent.resolveType(resolver) : intent.getType(), intent.getScheme(), intent.getData(), intent.getCategories(), tag);
    }

    public final int match(String action, String type, String scheme, Uri data, Set<String> categories, String tag) {
        if (action != null && !matchAction(action)) return NO_MATCH_ACTION;
        int match = matchData(type, scheme, data);
        if (match < 0) return match;
        return matchCategories(categories) != null ? NO_MATCH_CATEGORY : match;
    }

    public void dump(android.util.Printer printer, String prefix) { printer.println(prefix + "Action: " + actions); }
    public final int describeContents() { return 0; }
    public final void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
