// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** What walking through XML is, whatever it was read from. Namespaces of names are only known by their prefix. */
public abstract class Xml implements XmlPullParser {
    protected static final class Attribute {
        public String space = "", prefix, name, value;
    }

    protected int type = START_DOCUMENT, depth, line = 1;
    protected String name, text, space = "";
    protected boolean empty;
    protected final ArrayList<Attribute> attributes = new ArrayList<>();

    public void setFeature(String name, boolean on) {}
    public boolean getFeature(String name) { return false; }
    public void setProperty(String name, Object value) {}
    public Object getProperty(String name) { return null; }
    public String getInputEncoding() { return "UTF-8"; }
    public void defineEntityReplacementText(String name, String text) {}
    public int getNamespaceCount(int depth) { return 0; }
    public String getNamespacePrefix(int index) { return null; }
    public String getNamespaceUri(int index) { return null; }
    public String getNamespace(String prefix) { return null; }
    public int getDepth() { return depth; }
    public int getLineNumber() { return line; }
    public int getColumnNumber() { return -1; }
    public boolean isWhitespace() { return text != null && text.trim().isEmpty(); }
    public String getText() { return text; }
    public String getNamespace() { return space; }
    public String getName() { return name; }
    public String getPrefix() { return null; }
    public boolean isEmptyElementTag() { return empty; }
    public int getAttributeCount() { return type == START_TAG ? attributes.size() : -1; }
    public String getAttributeNamespace(int index) { return attributes.get(index).space; }
    public String getAttributeName(int index) { return attributes.get(index).name; }
    public String getAttributePrefix(int index) { return attributes.get(index).prefix; }
    public String getAttributeType(int index) { return "CDATA"; }
    public boolean isAttributeDefault(int index) { return false; }
    public String getAttributeValue(int index) { return attributes.get(index).value; }
    public int getEventType() { return type; }

    public char[] getTextCharacters(int[] place) {
        place[0] = 0;
        place[1] = text.length();
        return text.toCharArray();
    }

    protected int find(String space, String name) {
        for (int i = 0; i < attributes.size(); i++) {
            Attribute one = attributes.get(i);
            if (one.name.equals(name) && (space == null || space.equals(one.space))) return i;
        }
        return -1;
    }

    public String getAttributeValue(String space, String name) {
        int i = find(space, name);
        return i < 0 ? null : getAttributeValue(i);
    }

    public String getPositionDescription() {
        String[] names = {"START_DOCUMENT", "END_DOCUMENT", "START_TAG", "END_TAG", "TEXT"};
        return (type < names.length ? names[type] : "OTHER") + (name == null ? "" : " <" + name + ">") + " at line " + line;
    }

    public void require(int type, String space, String name) throws XmlPullParserException {
        boolean fits = type == this.type && (name == null || name.equals(this.name)) && (space == null || space.equals(this.space));
        if (!fits) throw new XmlPullParserException("expected " + type + " " + name + ", found " + getPositionDescription());
    }

    public int nextToken() throws XmlPullParserException, IOException { return next(); }

    public String nextText() throws XmlPullParserException, IOException {
        if (type != START_TAG) throw new XmlPullParserException("precondition: START_TAG");
        next();
        String found = "";
        if (type == TEXT) {
            found = text;
            next();
        }
        if (type != END_TAG) throw new XmlPullParserException("END_TAG expected, found " + getPositionDescription());
        return found;
    }

    public int nextTag() throws XmlPullParserException, IOException {
        next();
        if (type == TEXT && isWhitespace()) next();
        if (type != START_TAG && type != END_TAG) throw new XmlPullParserException("expected a tag, found " + getPositionDescription());
        return type;
    }
}
