// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.helpers;

import java.util.ArrayList;
import org.xml.sax.Attributes;

public class AttributesImpl implements Attributes {
    /** For each: URI, local name, full name, type, value. */
    private final ArrayList<String[]> all = new ArrayList<>();

    public AttributesImpl() {}

    public AttributesImpl(Attributes other) {
        setAttributes(other);
    }

    private String get(int index, int what) { return index < 0 || index >= all.size() ? null : all.get(index)[what]; }
    public int getLength() { return all.size(); }
    public String getURI(int index) { return get(index, 0); }
    public String getLocalName(int index) { return get(index, 1); }
    public String getQName(int index) { return get(index, 2); }
    public String getType(int index) { return get(index, 3); }
    public String getValue(int index) { return get(index, 4); }

    public int getIndex(String uri, String localName) {
        for (int i = 0; i < all.size(); i++) if (all.get(i)[0].equals(uri) && all.get(i)[1].equals(localName)) return i;
        return -1;
    }

    public int getIndex(String qName) {
        for (int i = 0; i < all.size(); i++) if (all.get(i)[2].equals(qName)) return i;
        return -1;
    }

    public String getType(String uri, String localName) { return getType(getIndex(uri, localName)); }
    public String getType(String qName) { return getType(getIndex(qName)); }
    public String getValue(String uri, String localName) { return getValue(getIndex(uri, localName)); }
    public String getValue(String qName) { return getValue(getIndex(qName)); }
    public void clear() { all.clear(); }

    public void setAttributes(Attributes other) {
        clear();
        for (int i = 0; i < other.getLength(); i++) addAttribute(other.getURI(i), other.getLocalName(i), other.getQName(i), other.getType(i), other.getValue(i));
    }

    public void addAttribute(String uri, String localName, String qName, String type, String value) { all.add(new String[] {uri, localName, qName, type, value}); }
    public void setAttribute(int index, String uri, String localName, String qName, String type, String value) { all.set(index, new String[] {uri, localName, qName, type, value}); }
    public void removeAttribute(int index) { all.remove(index); }
    public void setValue(int index, String value) { all.get(index)[4] = value; }
}
