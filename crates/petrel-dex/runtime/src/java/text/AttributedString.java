// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.text.AttributedCharacterIterator.Attribute;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** A text with attributes: for each letter the attributes it has. */
public class AttributedString {
    private final String text;
    private final Map<Attribute, Object>[] all;

    @SuppressWarnings("unchecked") private static Map<Attribute, Object>[] some(int count) {
        Map<Attribute, Object>[] out = new Map[count];
        for (int i = 0; i < count; i++) out[i] = new HashMap<>();
        return out;
    }

    public AttributedString(String text) {
        this.text = Objects.requireNonNull(text);
        all = some(text.length());
    }

    public AttributedString(String text, Map<? extends Attribute, ?> attributes) {
        this(text);
        if (text.isEmpty() && !attributes.isEmpty()) throw new IllegalArgumentException("Can't add attribute to 0-length text");
        for (Map<Attribute, Object> one : all) one.putAll(attributes);
    }

    public AttributedString(AttributedCharacterIterator from) { this(from, from.getBeginIndex(), from.getEndIndex(), null); }
    public AttributedString(AttributedCharacterIterator from, int begin, int end) { this(from, begin, end, null); }

    public AttributedString(AttributedCharacterIterator from, int begin, int end, Attribute[] only) {
        if (begin < from.getBeginIndex() || end > from.getEndIndex() || begin > end) throw new IllegalArgumentException("Invalid substring range");
        StringBuilder out = new StringBuilder();
        all = some(end - begin);
        for (int i = begin; i < end; i++) {
            out.append(from.setIndex(i));
            all[i - begin].putAll(from.getAttributes());
            if (only != null) all[i - begin].keySet().retainAll(Arrays.asList(only));
        }
        text = out.toString();
    }

    public void addAttribute(Attribute one, Object value) {
        if (text.isEmpty()) throw new IllegalArgumentException("Can't add attribute to 0-length text");
        addAttribute(one, value, 0, text.length());
    }

    public void addAttribute(Attribute one, Object value, int begin, int end) {
        Objects.requireNonNull(one);
        if (begin < 0 || end > text.length() || begin >= end) throw new IllegalArgumentException("Invalid substring range");
        for (int i = begin; i < end; i++) all[i].put(one, value);
    }

    public void addAttributes(Map<? extends Attribute, ?> some, int begin, int end) {
        if (begin < 0 || end > text.length() || begin > end) throw new IllegalArgumentException("Invalid substring range");
        for (int i = begin; i < end; i++) all[i].putAll(some);
    }

    public AttributedCharacterIterator getIterator() { return new Walk(text, all, 0, text.length()); }
    public AttributedCharacterIterator getIterator(Attribute[] only) { return getIterator(); }
    public AttributedCharacterIterator getIterator(Attribute[] only, int begin, int end) { return new Walk(text, all, begin, end); }

    private static final class Walk implements AttributedCharacterIterator {
        private final String text;
        private final Map<Attribute, Object>[] all;
        private final StringCharacterIterator at;

        Walk(String text, Map<Attribute, Object>[] all, int begin, int end) {
            this.text = text;
            this.all = all;
            at = new StringCharacterIterator(text, begin, end, begin);
        }

        private boolean same(int a, int b, Set<? extends Attribute> some) {
            if (some == null) return all[a].equals(all[b]);
            for (Attribute one : some) if (!Objects.equals(all[a].get(one), all[b].get(one))) return false;
            return true;
        }

        public int getRunStart(Set<? extends Attribute> some) {
            int i = getIndex();
            if (i >= getEndIndex()) return i;
            while (i > getBeginIndex() && same(i - 1, getIndex(), some)) i--;
            return i;
        }

        public int getRunLimit(Set<? extends Attribute> some) {
            int i = getIndex();
            while (i < getEndIndex() && same(i, getIndex(), some)) i++;
            return i;
        }

        public int getRunStart() { return getRunStart((Set<? extends Attribute>) null); }
        public int getRunStart(Attribute one) { return getRunStart(java.util.Collections.singleton(one)); }
        public int getRunLimit() { return getRunLimit((Set<? extends Attribute>) null); }
        public int getRunLimit(Attribute one) { return getRunLimit(java.util.Collections.singleton(one)); }
        public Map<Attribute, Object> getAttributes() { return getIndex() < getEndIndex() ? new HashMap<>(all[getIndex()]) : new HashMap<>(); }
        public Object getAttribute(Attribute one) { return getIndex() < getEndIndex() ? all[getIndex()].get(one) : null; }

        public Set<Attribute> getAllAttributeKeys() {
            Set<Attribute> out = new HashSet<>();
            for (int i = getBeginIndex(); i < getEndIndex(); i++) out.addAll(all[i].keySet());
            return out;
        }

        public char first() { return at.first(); }
        public char last() { return at.last(); }
        public char current() { return at.current(); }
        public char next() { return at.next(); }
        public char previous() { return at.previous(); }
        public char setIndex(int place) { return at.setIndex(place); }
        public int getBeginIndex() { return at.getBeginIndex(); }
        public int getEndIndex() { return at.getEndIndex(); }
        public int getIndex() { return at.getIndex(); }

        public Object clone() {
            Walk out = new Walk(text, all, getBeginIndex(), getEndIndex());
            out.setIndex(getIndex());
            return out;
        }
    }
}
