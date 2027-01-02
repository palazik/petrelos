// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;

public class PropertyResourceBundle extends ResourceBundle {
    private final Map<String, Object> all = new HashMap<>();

    public PropertyResourceBundle(InputStream in) throws IOException { this(new java.io.InputStreamReader(in)); }

    public PropertyResourceBundle(Reader in) throws IOException {
        Properties read = new Properties();
        read.load(in);
        for (Map.Entry<Object, Object> one : read.entrySet()) all.put((String) one.getKey(), one.getValue());
    }

    public Object handleGetObject(String key) { return all.get(Objects.requireNonNull(key)); }
    public Enumeration<String> getKeys() { Set<String> out = new LinkedHashSet<>(all.keySet()); if (parent != null) out.addAll(Collections.list(parent.getKeys())); return Collections.enumeration(out); }
    protected Set<String> handleKeySet() { return all.keySet(); }
}
