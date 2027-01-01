// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.XmlResourceParser;
import android.util.TypedValue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Walks through a compiled XML file. The file is one row of numbers and one of texts, see `nodes_as_arrays` in
 * `src/vm/native/resources.rs`.
 */
public final class BlockParser implements XmlResourceParser {
    private static final int WIDTH = 7;
    private static final String ANDROID = "http://schemas.android.com/apk/res/android", AUTO = "http://schemas.android.com/apk/res-auto";
    private static final int[] NO_NUMBERS = {};
    private static final String[] NO_TEXTS = {};

    /** A file that was read. Lists ask for the same few files again and again. */
    private static final class Doc {
        final int[] numbers;
        final String[] texts;
        /** For each tag what `Host.styled` wants: number, kind and data of its attributes, and their texts. */
        final int[][] own;
        final String[][] words;

        Doc(Object[] parts) {
            numbers = (int[]) parts[0];
            texts = (String[]) parts[1];
            int tags = 0;
            for (int at = 0; at < numbers.length; at += size(numbers, at)) if (numbers[at] == START_TAG) tags++;
            own = new int[tags][];
            words = new String[tags][];
        }
    }

    private static final Map<String, Doc> READ = new LinkedHashMap<String, Doc>(32, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<String, Doc> eldest) { return size() > 48; }
    };

    private final Doc doc;
    private final int[] numbers;
    private final String[] texts;
    private int type = START_DOCUMENT, depth, line = 1, at, tag = -1, count, source;
    private boolean started, leave;
    private String name, text;

    private BlockParser(Doc doc) {
        this.doc = doc;
        numbers = doc.numbers;
        texts = doc.texts;
    }

    public static BlockParser open(String path) {
        synchronized (READ) {
            Doc doc = READ.get(path);
            if (doc == null) READ.put(path, doc = new Doc(Host.xml(path)));
            return new BlockParser(doc);
        }
    }

    /** Which resource this file is, if that is known. */
    public BlockParser petrelFrom(int resource) {
        source = resource;
        return this;
    }

    /** Whether the next tag is this one, inside of the tag where the parser is. */
    public static boolean petrelHasChild(org.xmlpull.v1.XmlPullParser parser, String name) {
        if (!(parser instanceof BlockParser)) return false;
        BlockParser p = (BlockParser) parser;
        if (p.type != START_TAG) return false;
        int next = p.at + size(p.numbers, p.at);
        while (next < p.numbers.length && p.numbers[next] == TEXT) next += size(p.numbers, next);
        return next < p.numbers.length && p.numbers[next] == START_TAG && name.equals(p.texts[p.numbers[next + 1]]);
    }

    public int petrelSource() { return source; }

    private static int size(int[] numbers, int at) { return numbers[at] == START_TAG ? 4 + WIDTH * numbers[at + 3] : 2; }

    public int next() {
        if (!started) {
            started = true;
            return type;
        }
        if (type == END_DOCUMENT) return type;
        if (leave) depth--;
        leave = false;
        if (type != START_DOCUMENT) at += size(numbers, at);
        count = -1;
        name = text = null;
        if (at >= numbers.length) return type = END_DOCUMENT;
        type = numbers[at];
        String word = texts[numbers[at + 1]];
        if (type == TEXT) {
            text = word;
        } else {
            name = word;
        }
        if (type == START_TAG) {
            depth++;
            tag++;
            line = numbers[at + 2];
            count = numbers[at + 3];
        }
        leave = type == END_TAG;
        return type;
    }

    private int place(int index) {
        if (index < 0 || index >= count) throw new IndexOutOfBoundsException(String.valueOf(index));
        return at + 4 + WIDTH * index;
    }

    private String word(int number) { return number < 0 ? null : texts[number]; }

    /** The attributes of this tag as `Host.styled` takes them. */
    public int[] petrelOwn() {
        if (type != START_TAG) return NO_NUMBERS;
        int[] own = doc.own[tag];
        if (own != null) return own;
        own = new int[3 * count];
        String[] words = new String[count];
        for (int i = 0; i < count; i++) {
            int from = at + 4 + WIDTH * i;
            own[3 * i] = numbers[from + 1];
            own[3 * i + 1] = numbers[from + 4];
            own[3 * i + 2] = numbers[from + 5];
            words[i] = word(numbers[from + 6]);
        }
        doc.words[tag] = words;
        return doc.own[tag] = own;
    }

    public String[] petrelWords() {
        petrelOwn();
        return type == START_TAG ? doc.words[tag] : NO_TEXTS;
    }

    public void close() {}
    public void setFeature(String name, boolean on) throws XmlPullParserException {
        if (!on || !getFeature(name)) throw new XmlPullParserException("Unsupported feature: " + name);
    }

    public boolean getFeature(String name) { return FEATURE_PROCESS_NAMESPACES.equals(name); }
    public void setProperty(String name, Object value) throws XmlPullParserException { throw new XmlPullParserException("setProperty() not supported"); }
    public Object getProperty(String name) { return null; }
    public void setInput(java.io.Reader in) throws XmlPullParserException { throw new XmlPullParserException("setInput() not supported"); }
    public void setInput(java.io.InputStream in, String charset) throws XmlPullParserException { throw new XmlPullParserException("setInput() not supported"); }
    public void defineEntityReplacementText(String name, String text) throws XmlPullParserException { throw new XmlPullParserException("defineEntityReplacementText() not supported"); }
    public String getNamespacePrefix(int index) throws XmlPullParserException { throw new XmlPullParserException("getNamespacePrefix() not supported"); }
    public String getNamespaceUri(int index) throws XmlPullParserException { throw new XmlPullParserException("getNamespaceUri() not supported"); }
    public int getNamespaceCount(int depth) throws XmlPullParserException { throw new XmlPullParserException("getNamespaceCount() not supported"); }
    public String getNamespace(String prefix) { throw new RuntimeException("getNamespace() not supported"); }
    public String getInputEncoding() { return null; }
    public int getDepth() { return depth; }
    public int getLineNumber() { return line; }
    public int getColumnNumber() { return -1; }
    public String getText() { return text; }
    public String getNamespace() { return ""; }
    public String getName() { return name; }
    public String getPrefix() { throw new RuntimeException("getPrefix not supported"); }
    public int getEventType() { return type; }
    public int nextToken() { return next(); }

    public boolean isWhitespace() { return text != null && text.trim().isEmpty(); }

    public char[] getTextCharacters(int[] place) {
        if (text == null) return null;
        place[0] = 0;
        place[1] = text.length();
        return text.toCharArray();
    }

    public boolean isEmptyElementTag() throws XmlPullParserException {
        int next = at + size(numbers, at);
        return type == START_TAG && next < numbers.length && numbers[next] == END_TAG;
    }

    public void require(int type, String space, String name) throws XmlPullParserException {
        boolean fits = type == this.type && (space == null || space.equals(getNamespace())) && (name == null || name.equals(this.name));
        if (!fits) throw new XmlPullParserException("expected type " + type + " at " + getPositionDescription());
    }

    public String nextText() throws XmlPullParserException {
        if (type != START_TAG) throw new XmlPullParserException(getPositionDescription() + ": parser must be on START_TAG to read next text");
        next();
        String found = "";
        if (type == TEXT) {
            found = text;
            next();
        }
        if (type != END_TAG) throw new XmlPullParserException(getPositionDescription() + ": event TEXT it must be immediately followed by END_TAG");
        return found;
    }

    public int nextTag() throws XmlPullParserException {
        next();
        if (type == TEXT && isWhitespace()) next();
        if (type != START_TAG && type != END_TAG) throw new XmlPullParserException(getPositionDescription() + ": expected start or end tag");
        return type;
    }

    public String getPositionDescription() { return "Binary XML file line #" + line; }

    public int getAttributeCount() { return type == START_TAG ? count : -1; }
    public String getAttributeName(int index) { return texts[numbers[place(index)]]; }
    public int getAttributeNameResource(int index) { return numbers[place(index) + 1]; }
    public String getAttributePrefix(int index) { throw new RuntimeException("getAttributePrefix not supported"); }
    public String getAttributeType(int index) { return "CDATA"; }
    public boolean isAttributeDefault(int index) { return false; }

    public String getAttributeNamespace(int index) {
        int from = place(index);
        return numbers[from + 2] == 0 ? "" : numbers[from + 1] >>> 24 == 1 ? ANDROID : AUTO;
    }

    public String getAttributeValue(int index) {
        int from = place(index);
        String word = word(numbers[from + 6]);
        if (word == null) word = word(numbers[from + 3]);
        return word != null ? word : TypedValue.coerceToString(numbers[from + 4], numbers[from + 5]);
    }

    /** Which name space an attribute is in is only known by its number: Android's own ones start with 1. */
    private int find(String space, String name) {
        int near = -1;
        for (int i = 0; i < count; i++) {
            int from = at + 4 + WIDTH * i;
            if (!texts[numbers[from]].equals(name)) continue;
            boolean spaced = numbers[from + 2] != 0, android = numbers[from + 1] >>> 24 == 1;
            if (space == null ? !spaced : space.isEmpty() ? !spaced : spaced && android == space.equals(ANDROID)) return i;
            if (space == null || spaced && numbers[from + 1] == 0) near = i;
        }
        return near;
    }

    public String getAttributeValue(String space, String name) {
        int i = find(space, name);
        return i < 0 ? null : getAttributeValue(i);
    }

    private boolean number(int from) { return numbers[from + 4] >= TypedValue.TYPE_FIRST_INT && numbers[from + 4] <= TypedValue.TYPE_LAST_INT; }

    public int getAttributeListValue(int index, String[] options, int or) {
        int from = place(index);
        if (numbers[from + 4] != TypedValue.TYPE_STRING) return numbers[from + 5];
        int found = options == null ? -1 : java.util.Arrays.asList(options).indexOf(getAttributeValue(index));
        return found < 0 ? or : found;
    }

    public boolean getAttributeBooleanValue(int index, boolean or) {
        int from = place(index);
        return number(from) ? numbers[from + 5] != 0 : or;
    }

    public int getAttributeResourceValue(int index, int or) {
        int from = place(index);
        return numbers[from + 4] == TypedValue.TYPE_REFERENCE ? numbers[from + 5] : or;
    }

    public int getAttributeIntValue(int index, int or) {
        int from = place(index);
        return number(from) ? numbers[from + 5] : or;
    }

    public int getAttributeUnsignedIntValue(int index, int or) { return getAttributeIntValue(index, or); }

    public float getAttributeFloatValue(int index, float or) {
        int from = place(index);
        if (numbers[from + 4] == TypedValue.TYPE_FLOAT) return Float.intBitsToFloat(numbers[from + 5]);
        throw new RuntimeException("not a float!");
    }

    public int getAttributeListValue(String space, String name, String[] options, int or) {
        int i = find(space, name);
        return i < 0 ? or : getAttributeListValue(i, options, or);
    }

    public boolean getAttributeBooleanValue(String space, String name, boolean or) {
        int i = find(space, name);
        return i < 0 ? or : getAttributeBooleanValue(i, or);
    }

    public int getAttributeResourceValue(String space, String name, int or) {
        int i = find(space, name);
        return i < 0 ? or : getAttributeResourceValue(i, or);
    }

    public int getAttributeIntValue(String space, String name, int or) {
        int i = find(space, name);
        return i < 0 ? or : getAttributeIntValue(i, or);
    }

    public int getAttributeUnsignedIntValue(String space, String name, int or) { return getAttributeIntValue(space, name, or); }

    public float getAttributeFloatValue(String space, String name, float or) {
        int i = find(space, name);
        return i < 0 ? or : getAttributeFloatValue(i, or);
    }

    private int numbered(int id) {
        for (int i = 0; i < count; i++) if (numbers[at + 4 + WIDTH * i + 1] == id) return i;
        return -1;
    }

    public String getIdAttribute() {
        int i = numbered(android.R.attr.id);
        return i < 0 ? getAttributeValue(null, "id") : getAttributeValue(i);
    }

    public String getClassAttribute() { return getAttributeValue(null, "class"); }

    public int getIdAttributeResourceValue(int or) {
        int i = numbered(android.R.attr.id);
        return i < 0 ? or : getAttributeResourceValue(i, or);
    }

    public int getStyleAttribute() { return petrelStyle(null); }

    /** What `style=".."` names. It may be an attribute of a theme. */
    public int petrelStyle(android.content.res.Resources.Theme theme) {
        for (int i = 0; i < count; i++) {
            int from = at + 4 + WIDTH * i;
            if (numbers[from + 1] != 0 || numbers[from + 2] != 0 || !texts[numbers[from]].equals("style")) continue;
            if (numbers[from + 4] == TypedValue.TYPE_REFERENCE) return numbers[from + 5];
            if (numbers[from + 4] != TypedValue.TYPE_ATTRIBUTE || theme == null) return 0;
            TypedValue value = new TypedValue();
            return theme.resolveAttribute(numbers[from + 5], value, false) ? value.resourceId != 0 ? value.resourceId : value.data : 0;
        }
        return 0;
    }
}
