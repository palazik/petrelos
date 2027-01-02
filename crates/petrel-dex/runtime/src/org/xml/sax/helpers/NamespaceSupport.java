// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.helpers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

public class NamespaceSupport {
    public static final String XMLNS = "http://www.w3.org/XML/1998/namespace", NSDECL = "http://www.w3.org/xmlns/2000/";

    private final ArrayList<LinkedHashMap<String, String>> levels = new ArrayList<>();
    private boolean declares;

    public NamespaceSupport() {
        reset();
    }

    public void reset() {
        levels.clear();
        levels.add(new LinkedHashMap<>());
        levels.get(0).put("xml", XMLNS);
        declares = false;
    }

    public void pushContext() { levels.add(new LinkedHashMap<>()); }

    public void popContext() {
        if (levels.size() == 1) throw new java.util.EmptyStackException();
        levels.remove(levels.size() - 1);
    }

    public boolean declarePrefix(String prefix, String uri) {
        if (prefix.equals("xml") || prefix.equals("xmlns")) return false;
        levels.get(levels.size() - 1).put(prefix, uri);
        return true;
    }

    public String getURI(String prefix) {
        for (int i = levels.size() - 1; i >= 0; i--) {
            String found = levels.get(i).get(prefix);
            if (found != null) return found.isEmpty() ? null : found;
        }
        return null;
    }

    public String[] processName(String name, String[] parts, boolean attribute) {
        int colon = name.indexOf(':');
        String prefix = colon < 0 ? "" : name.substring(0, colon), uri;
        if (colon < 0 && attribute) uri = name.equals("xmlns") && declares ? NSDECL : "";
        else uri = prefix.equals("xmlns") && declares ? NSDECL : getURI(prefix);
        if (uri == null && colon >= 0) return null;
        parts[0] = uri == null ? "" : uri;
        parts[1] = name.substring(colon + 1);
        parts[2] = name;
        return parts;
    }

    private Map<String, String> all() {
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        for (Map<String, String> one : levels) out.putAll(one);
        return out;
    }

    public Enumeration<String> getPrefixes() {
        ArrayList<String> out = new ArrayList<>(all().keySet());
        out.remove("");
        return Collections.enumeration(out);
    }

    public Enumeration<String> getPrefixes(String uri) {
        ArrayList<String> out = new ArrayList<>();
        for (Map.Entry<String, String> one : all().entrySet()) if (one.getValue().equals(uri) && !one.getKey().isEmpty()) out.add(one.getKey());
        return Collections.enumeration(out);
    }

    public String getPrefix(String uri) {
        Enumeration<String> all = getPrefixes(uri);
        return all.hasMoreElements() ? all.nextElement() : null;
    }

    public Enumeration<String> getDeclaredPrefixes() { return Collections.enumeration(new ArrayList<>(levels.get(levels.size() - 1).keySet())); }

    public void setNamespaceDeclUris(boolean on) {
        if (levels.size() > 1) throw new IllegalStateException();
        declares = on;
    }

    public boolean isNamespaceDeclUris() { return declares; }
}
