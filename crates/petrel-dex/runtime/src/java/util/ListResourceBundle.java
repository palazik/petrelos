// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class ListResourceBundle extends ResourceBundle {
    private Map<String, Object> all;

    public ListResourceBundle() {}
    protected abstract Object[][] getContents();

    private synchronized Map<String, Object> all() {
        if (all == null) {
            Map<String, Object> made = new HashMap<>();
            for (Object[] pair : getContents()) made.put((String) Objects.requireNonNull(pair[0]), Objects.requireNonNull(pair[1]));
            all = made;
        }
        return all;
    }

    public final Object handleGetObject(String key) { return all().get(Objects.requireNonNull(key)); }
    public Enumeration<String> getKeys() { Set<String> out = new LinkedHashSet<>(all().keySet()); if (parent != null) out.addAll(Collections.list(parent.getKeys())); return Collections.enumeration(out); }
    protected Set<String> handleKeySet() { return all().keySet(); }
}
