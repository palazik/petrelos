// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;
import org.w3c.dom.*;

/** A document as a tree. */
public final class Dom implements DOMImplementation {
    static final Dom ONLY = new Dom();

    private Dom() {}

    public static Document document() { return new Doc(); }

    public boolean hasFeature(String name, String version) {
        if (name.startsWith("+")) name = name.substring(1);
        boolean known = version == null || version.isEmpty() || version.equals("1.0") || version.equals("2.0") || version.equals("3.0");
        return known && (name.equalsIgnoreCase("Core") || name.equalsIgnoreCase("XML"));
    }

    public Object getFeature(String name, String version) { return hasFeature(name, version) ? this : null; }

    public DocumentType createDocumentType(String name, String publicId, String systemId) {
        check(null, name);
        return new Type(null, name, publicId, systemId);
    }

    public Document createDocument(String space, String name, DocumentType type) {
        Doc doc = new Doc();
        if (type != null) {
            if (type.getOwnerDocument() != null) throw wrong(DOMException.WRONG_DOCUMENT_ERR, "the document type is used already");
            ((Type) type).doc = doc;
            doc.appendChild(type);
        }
        if (name != null) doc.appendChild(doc.createElementNS(space, name));
        return doc;
    }

    private static DOMException wrong(short code, String why) { return new DOMException(code, why); }

    private static void check(String space, String name) {
        if (name == null || !TextXml.isName(name)) throw wrong(DOMException.INVALID_CHARACTER_ERR, "not a name: " + name);
    }

    /** Names of both levels: those with a namespace, and those without that do not know of any. */
    private abstract static class Named extends Item {
        String space, name;
        boolean old;

        Named(Doc doc, String name) {
            super(doc);
            check(null, name);
            this.name = name;
            old = true;
        }

        Named(Doc doc, String space, String name) {
            super(doc);
            rename(space, name);
        }

        void rename(String space, String name) {
            check(null, name);
            if (space != null && space.isEmpty()) space = null;
            int colon = name.indexOf(':');
            String prefix = colon < 0 ? null : name.substring(0, colon);
            boolean bad = colon == 0 || colon == name.length() - 1 || colon != name.lastIndexOf(':') || prefix != null && space == null
                || "xml".equals(prefix) && !TextXml.XML_SPACE.equals(space)
                || (name.equals("xmlns") || "xmlns".equals(prefix)) != TextXml.NAMES_SPACE.equals(space) && this instanceof Attribute;
            if (bad) throw wrong(DOMException.NAMESPACE_ERR, "the name " + name + " does not fit to the namespace " + space);
            this.space = space;
            this.name = name;
            old = false;
        }

        public String getNodeName() { return name; }
        public String getNamespaceURI() { return space; }
        public String getPrefix() { return old || name.indexOf(':') < 0 ? null : name.substring(0, name.indexOf(':')); }
        public String getLocalName() { return old ? null : name.substring(name.indexOf(':') + 1); }
        public void setPrefix(String prefix) { rename(space, prefix == null || prefix.isEmpty() ? getLocalName() : prefix + ":" + getLocalName()); }
        boolean is(String space, String local) { return Objects.equals(this.space, space) && local.equals(old ? name : getLocalName()); }
    }

    /** What all nodes are. Children are in a chain. */
    private abstract static class Item implements Node, NodeList {
        Doc doc;
        Item up, before, after, first, last;
        int count;
        private HashMap<String, Object[]> data;
        private Item found;
        private int foundAt;

        Item(Doc doc) { this.doc = doc; }

        public String getNodeValue() { return null; }
        public void setNodeValue(String value) {}
        public Node getParentNode() { return up; }
        public NodeList getChildNodes() { return this; }
        public Node getFirstChild() { return first; }
        public Node getLastChild() { return last; }
        public Node getPreviousSibling() { return before; }
        public Node getNextSibling() { return after; }
        public NamedNodeMap getAttributes() { return null; }
        public Document getOwnerDocument() { return doc; }
        public boolean hasChildNodes() { return first != null; }
        public boolean hasAttributes() { return false; }
        public String getNamespaceURI() { return null; }
        public String getPrefix() { return null; }
        public void setPrefix(String prefix) { throw wrong(DOMException.NAMESPACE_ERR, "this node has no prefix"); }
        public String getLocalName() { return null; }
        public String getBaseURI() { return doc == null ? null : doc.getDocumentURI(); }
        public boolean isSupported(String name, String version) { return ONLY.hasFeature(name, version); }
        public Object getFeature(String name, String version) { return isSupported(name, version) ? this : null; }
        public boolean isSameNode(Node other) { return this == other; }
        public String toString() { return "[" + getNodeName() + ": " + getNodeValue() + "]"; }
        public int getLength() { return count; }

        public Node item(int index) {
            if (index < 0 || index >= count) return null;
            Item one = found;
            int at = foundAt;
            if (one == null || one.up != this || index < at / 2) {
                one = first;
                at = 0;
            }
            for (; at < index; at++) one = one.after;
            for (; at > index; at--) one = one.before;
            found = one;
            foundAt = at;
            return one;
        }

        /** Whether something of this kind may stand here. */
        boolean takes(int kind) { return false; }

        private void changed() {
            found = null;
            (this instanceof Doc ? (Doc) this : doc).changes++;
        }

        private void fits(Node node, Item leaves) {
            if (!(node instanceof Item)) throw wrong(DOMException.WRONG_DOCUMENT_ERR, "a node of something else");
            Item item = (Item) node;
            Doc mine = this instanceof Doc ? (Doc) this : doc;
            if (!(item instanceof Type && item.doc == null) && item.doc != mine) throw wrong(DOMException.WRONG_DOCUMENT_ERR, "WRONG_DOCUMENT_ERR: A node is used in a different document than the one that created it.");
            for (Item one = this; one != null; one = one.up) if (one == item) throw wrong(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted.");
            if (item instanceof Fragment) {
                for (Item one = item.first; one != null; one = one.after) fits(one, leaves);
                return;
            }
            boolean good = takes(item.getNodeType());
            if (this instanceof Doc && item instanceof Tag) good = mine.getDocumentElement() == null || mine.getDocumentElement() == leaves || item.up == this;
            if (this instanceof Doc && item instanceof Type) good = mine.getDoctype() == null || mine.getDoctype() == leaves || item.up == this;
            if (!good) throw wrong(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted.");
        }

        private void link(Item item, Item next) {
            if (item.up != null) item.up.cut(item);
            if (item.doc == null) item.doc = (Doc) this;
            item.up = this;
            item.after = next;
            item.before = next == null ? last : next.before;
            if (item.before == null) first = item;
            else item.before.after = item;
            if (next == null) last = item;
            else next.before = item;
            count++;
            changed();
        }

        private void cut(Item item) {
            if (item.before == null) first = item.after;
            else item.before.after = item.after;
            if (item.after == null) last = item.before;
            else item.after.before = item.before;
            item.up = item.before = item.after = null;
            count--;
            changed();
        }

        /** Adds a new child without asking, for those who build a tree. */
        void add(Item item) { link(item, null); }

        private Item child(Node node) {
            if (node == null || !(node instanceof Item) || ((Item) node).up != this) throw wrong(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
            return (Item) node;
        }

        public Node appendChild(Node node) { return insertBefore(node, null); }

        public Node insertBefore(Node node, Node next) {
            Item to = next == null ? null : child(next);
            fits(node, null);
            if (node == next) return node;
            if (node instanceof Fragment) {
                Item from = (Item) node;
                while (from.first != null) link(from.first, to);
            } else {
                link((Item) node, to);
            }
            return node;
        }

        public Node replaceChild(Node node, Node old) {
            Item leaves = child(old);
            fits(node, leaves);
            if (node == old) return old;
            Item next = leaves.after == node ? leaves.after.after : leaves.after;
            cut(leaves);
            insertBefore(node, next);
            return old;
        }

        public Node removeChild(Node node) {
            cut(child(node));
            return node;
        }

        public void normalize() {
            for (Item one = first; one != null; ) {
                Item next = one.after;
                if (one.getNodeType() == TEXT_NODE) {
                    while (next != null && next.getNodeType() == TEXT_NODE) {
                        ((Letters) one).data += ((Letters) next).data;
                        cut(next);
                        next = one.after;
                    }
                    if (((Letters) one).data.isEmpty()) cut(one);
                } else {
                    one.normalize();
                }
                one = next;
            }
        }

        public String getTextContent() {
            if (first == null) return "";
            if (first == last && first instanceof Letters) return first.isSeen() ? ((Letters) first).data : "";
            StringBuilder out = new StringBuilder();
            text(out);
            return out.toString();
        }

        private boolean isSeen() { return !(this instanceof Note) && !(this instanceof Order); }

        private void text(StringBuilder out) {
            for (Item one = first; one != null; one = one.after) {
                if (one instanceof Letters && one.isSeen()) out.append(((Letters) one).data);
                else if (one.isSeen()) one.text(out);
            }
        }

        public void setTextContent(String text) {
            while (first != null) cut(first);
            if (text != null && !text.isEmpty()) appendChild(doc.createTextNode(text));
        }

        public String lookupNamespaceURI(String prefix) {
            if ("xml".equals(prefix)) return TextXml.XML_SPACE;
            if ("xmlns".equals(prefix)) return TextXml.NAMES_SPACE;
            if (prefix != null && prefix.isEmpty()) prefix = null;
            for (Item one = this instanceof Attribute ? ((Attribute) this).owner : this; one != null; one = one.up) {
                if (!(one instanceof Tag)) continue;
                Tag tag = (Tag) one;
                if (tag.space != null && Objects.equals(tag.getPrefix(), prefix)) return tag.space;
                Attribute said = tag.get(prefix == null ? "xmlns" : "xmlns:" + prefix);
                if (said != null) return said.value.isEmpty() ? null : said.value;
            }
            return null;
        }

        public String lookupPrefix(String space) {
            if (space == null || space.isEmpty()) return null;
            for (Item one = this instanceof Attribute ? ((Attribute) this).owner : this; one != null; one = one.up) {
                if (!(one instanceof Tag)) continue;
                Tag tag = (Tag) one;
                if (space.equals(tag.space) && tag.getPrefix() != null && space.equals(lookupNamespaceURI(tag.getPrefix()))) return tag.getPrefix();
                for (Attribute said : tag.attributes) if (said.name.startsWith("xmlns:") && said.value.equals(space) && space.equals(lookupNamespaceURI(said.name.substring(6)))) return said.name.substring(6);
            }
            return null;
        }

        public boolean isDefaultNamespace(String space) { return Objects.equals(lookupNamespaceURI(null), space == null || space.isEmpty() ? null : space); }

        public boolean isEqualNode(Node other) {
            if (other == this) return true;
            if (other == null || other.getNodeType() != getNodeType()) return false;
            boolean same = getNodeName().equals(other.getNodeName()) && Objects.equals(getLocalName(), other.getLocalName()) && Objects.equals(getNamespaceURI(), other.getNamespaceURI())
                && Objects.equals(getPrefix(), other.getPrefix()) && Objects.equals(getNodeValue(), other.getNodeValue());
            if (!same || hasAttributes() != other.hasAttributes()) return false;
            if (this instanceof Attribute) return true;
            if (hasAttributes()) {
                if (getAttributes().getLength() != other.getAttributes().getLength()) return false;
                for (Attribute one : ((Tag) this).attributes) {
                    Node like = one.old ? other.getAttributes().getNamedItem(one.name) : other.getAttributes().getNamedItemNS(one.space, one.getLocalName());
                    if (!one.isEqualNode(like)) return false;
                }
            }
            Node b = other.getFirstChild();
            for (Node a = first; a != null; a = a.getNextSibling(), b = b.getNextSibling()) if (b == null || !a.isEqualNode(b)) return false;
            return b == null;
        }

        /** The way from the root to here. */
        private ArrayList<Item> way() {
            ArrayList<Item> out = new ArrayList<>();
            for (Item one = this; one != null; one = one instanceof Attribute ? ((Attribute) one).owner : one.up) out.add(0, one);
            return out;
        }

        public short compareDocumentPosition(Node other) {
            if (other == this) return 0;
            if (!(other instanceof Item)) throw wrong(DOMException.NOT_SUPPORTED_ERR, "a node of something else");
            ArrayList<Item> a = way(), b = ((Item) other).way();
            if (a.get(0) != b.get(0)) return (short) (DOCUMENT_POSITION_DISCONNECTED | DOCUMENT_POSITION_IMPLEMENTATION_SPECIFIC | (System.identityHashCode(a.get(0)) < System.identityHashCode(b.get(0)) ? DOCUMENT_POSITION_FOLLOWING : DOCUMENT_POSITION_PRECEDING));
            int i = 0;
            while (i < a.size() && i < b.size() && a.get(i) == b.get(i)) i++;
            if (i == a.size()) return DOCUMENT_POSITION_CONTAINED_BY | DOCUMENT_POSITION_FOLLOWING;
            if (i == b.size()) return DOCUMENT_POSITION_CONTAINS | DOCUMENT_POSITION_PRECEDING;
            Item one = a.get(i), two = b.get(i);
            if (one instanceof Attribute || two instanceof Attribute) {
                if (!(two instanceof Attribute)) return DOCUMENT_POSITION_FOLLOWING;
                if (!(one instanceof Attribute)) return DOCUMENT_POSITION_PRECEDING;
                ArrayList<Attribute> all = ((Tag) a.get(i - 1)).attributes;
                return (short) (DOCUMENT_POSITION_IMPLEMENTATION_SPECIFIC | (all.indexOf(one) < all.indexOf(two) ? DOCUMENT_POSITION_FOLLOWING : DOCUMENT_POSITION_PRECEDING));
            }
            for (Item next = one.after; next != null; next = next.after) if (next == two) return DOCUMENT_POSITION_FOLLOWING;
            return DOCUMENT_POSITION_PRECEDING;
        }

        public Object setUserData(String key, Object value, UserDataHandler handler) {
            if (data == null) data = new HashMap<>();
            Object[] old = value == null ? data.remove(key) : data.put(key, new Object[] {value, handler});
            return old == null ? null : old[0];
        }

        public Object getUserData(String key) {
            Object[] found = data == null ? null : data.get(key);
            return found == null ? null : found[0];
        }

        void tell(short what, Node to) {
            if (data == null) return;
            for (String key : new ArrayList<>(data.keySet())) {
                Object[] one = data.get(key);
                if (one[1] != null) ((UserDataHandler) one[1]).handle(what, key, one[0], this, to);
            }
        }

        /** The same without children, for that document. */
        abstract Item copy(Doc doc);

        Item copy(Doc doc, boolean deep, short what) {
            Item out = copy(doc);
            if (deep || this instanceof Attribute) for (Item one = first; one != null; one = one.after) out.add(one.copy(doc, true, what));
            tell(what, out);
            return out;
        }

        public Node cloneNode(boolean deep) { return copy(doc, deep, UserDataHandler.NODE_CLONED); }

        void move(Doc doc) {
            this.doc = doc;
            for (Item one = first; one != null; one = one.after) one.move(doc);
        }
    }

    private static final class Fragment extends Item implements DocumentFragment {
        Fragment(Doc doc) { super(doc); }
        public String getNodeName() { return "#document-fragment"; }
        public short getNodeType() { return DOCUMENT_FRAGMENT_NODE; }
        boolean takes(int kind) { return Tag.holds(kind); }
        Item copy(Doc doc) { return new Fragment(doc); }
    }

    private abstract static class Letters extends Item implements CharacterData {
        String data;

        Letters(Doc doc, String data) {
            super(doc);
            this.data = data == null ? "" : data;
        }

        public String getNodeValue() { return data; }
        public void setNodeValue(String value) { setData(value); }
        public String getTextContent() { return data; }
        public void setTextContent(String text) { setData(text); }
        public String getData() { return data; }
        public void setData(String value) { data = value == null ? "" : value; }
        public int getLength() { return data.length(); }
        public Node item(int index) { return null; }
        public NodeList getChildNodes() { return NOTHING; }

        private int end(int from, int count) {
            if (from < 0 || from > data.length() || count < 0) throw wrong(DOMException.INDEX_SIZE_ERR, "INDEX_SIZE_ERR: The index or size is negative, or greater than the allowed value.");
            return (int) Math.min((long) from + count, data.length());
        }

        public String substringData(int from, int count) { return data.substring(from, end(from, count)); }
        public void appendData(String text) { data += text; }
        public void insertData(int at, String text) { replaceData(at, 0, text); }
        public void deleteData(int from, int count) { replaceData(from, count, ""); }
        public void replaceData(int from, int count, String text) { data = data.substring(0, from < 0 || from > data.length() ? end(from, 0) : from) + text + data.substring(end(from, count)); }
    }

    private static final NodeList NOTHING = new NodeList() {
        public int getLength() { return 0; }
        public Node item(int index) { return null; }
    };

    private static class Words extends Letters implements Text {
        Words(Doc doc, String data) { super(doc, data); }
        public String getNodeName() { return "#text"; }
        public short getNodeType() { return TEXT_NODE; }
        Item copy(Doc doc) { return new Words(doc, data); }
        public boolean isElementContentWhitespace() { return false; }

        public Text splitText(int at) {
            if (at < 0 || at > data.length()) throw wrong(DOMException.INDEX_SIZE_ERR, "INDEX_SIZE_ERR: The index or size is negative, or greater than the allowed value.");
            Words rest = (Words) copy(doc);
            rest.data = data.substring(at);
            data = data.substring(0, at);
            if (up != null) up.insertBefore(rest, after);
            return rest;
        }

        public String getWholeText() {
            Item from = this;
            while (from.before instanceof Words) from = from.before;
            StringBuilder out = new StringBuilder();
            for (Item one = from; one instanceof Words; one = one.after) out.append(((Words) one).data);
            return out.toString();
        }

        public Text replaceWholeText(String text) {
            while (before instanceof Words) up.removeChild(before);
            while (after instanceof Words) up.removeChild(after);
            data = text == null ? "" : text;
            if (!data.isEmpty()) return this;
            if (up != null) up.removeChild(this);
            return null;
        }
    }

    private static final class Raw extends Words implements CDATASection {
        Raw(Doc doc, String data) { super(doc, data); }
        public String getNodeName() { return "#cdata-section"; }
        public short getNodeType() { return CDATA_SECTION_NODE; }
        Item copy(Doc doc) { return new Raw(doc, data); }
    }

    private static final class Note extends Letters implements Comment {
        Note(Doc doc, String data) { super(doc, data); }
        public String getNodeName() { return "#comment"; }
        public short getNodeType() { return COMMENT_NODE; }
        Item copy(Doc doc) { return new Note(doc, data); }
    }

    private static final class Order extends Item implements ProcessingInstruction {
        private final String target;
        private String data;

        Order(Doc doc, String target, String data) {
            super(doc);
            check(null, target);
            this.target = target;
            this.data = data == null ? "" : data;
        }

        public String getNodeName() { return target; }
        public short getNodeType() { return PROCESSING_INSTRUCTION_NODE; }
        public String getNodeValue() { return data; }
        public void setNodeValue(String value) { data = value; }
        public String getTextContent() { return data; }
        public void setTextContent(String value) { data = value; }
        public String getTarget() { return target; }
        public String getData() { return data; }
        public void setData(String value) { data = value; }
        Item copy(Doc doc) { return new Order(doc, target, data); }
    }

    private static final class Reference extends Item implements EntityReference {
        private final String name;

        Reference(Doc doc, String name) {
            super(doc);
            check(null, name);
            this.name = name;
        }

        public String getNodeName() { return name; }
        public short getNodeType() { return ENTITY_REFERENCE_NODE; }
        Item copy(Doc doc) { return new Reference(doc, name); }
    }

    private static final class Type extends Item implements DocumentType {
        private final String name, publicId, systemId;
        String subset;

        Type(Doc doc, String name, String publicId, String systemId) {
            super(doc);
            this.name = name;
            this.publicId = publicId;
            this.systemId = systemId;
        }

        public String getNodeName() { return name; }
        public short getNodeType() { return DOCUMENT_TYPE_NODE; }
        public String getTextContent() { return null; }
        public String getName() { return name; }
        public NamedNodeMap getEntities() { return new Attributes(null); }
        public NamedNodeMap getNotations() { return new Attributes(null); }
        public String getPublicId() { return publicId; }
        public String getSystemId() { return systemId; }
        public String getInternalSubset() { return subset; }

        Item copy(Doc doc) {
            Type out = new Type(doc, name, publicId, systemId);
            out.subset = subset;
            return out;
        }
    }

    private static final class Attribute extends Named implements Attr {
        String value = "";
        Tag owner;
        boolean id, specified = true;

        Attribute(Doc doc, String name) { super(doc, name); }
        Attribute(Doc doc, String space, String name) { super(doc, space, name); }

        public short getNodeType() { return ATTRIBUTE_NODE; }
        public String getNodeValue() { return value; }
        public void setNodeValue(String value) { setValue(value); }
        public String getTextContent() { return value; }
        public void setTextContent(String text) { setValue(text); }
        public Node getParentNode() { return null; }
        public String getName() { return name; }
        public boolean getSpecified() { return specified; }
        public String getValue() { return value; }
        public Element getOwnerElement() { return owner; }
        public TypeInfo getSchemaTypeInfo() { return NO_TYPE; }
        public boolean isId() { return id; }

        public void setValue(String value) {
            this.value = value == null ? "" : value;
            specified = true;
            while (first != null) super.removeChild(first);
        }

        /** The text of it is a child too, for those who ask. */
        private Item whole() {
            if (first == null && !value.isEmpty()) add(new Words(doc, value));
            return this;
        }

        public NodeList getChildNodes() { return whole(); }
        public Node getFirstChild() { return whole().first; }
        public Node getLastChild() { return whole().last; }
        public boolean hasChildNodes() { return !value.isEmpty(); }
        boolean takes(int kind) { return kind == TEXT_NODE || kind == ENTITY_REFERENCE_NODE; }

        public Node insertBefore(Node node, Node next) {
            whole();
            super.insertBefore(node, next);
            value = super.getTextContent();
            return node;
        }

        public Node removeChild(Node node) {
            super.removeChild(node);
            value = super.getTextContent();
            return node;
        }

        Item copy(Doc doc) {
            Attribute out = old ? new Attribute(doc, name) : new Attribute(doc, space, name);
            out.value = value;
            out.id = id;
            return out;
        }

        Item copy(Doc doc, boolean deep, short what) {
            Item out = copy(doc);
            tell(what, out);
            return out;
        }
    }

    private static final TypeInfo NO_TYPE = new TypeInfo() {
        public String getTypeName() { return null; }
        public String getTypeNamespace() { return null; }
        public boolean isDerivedFrom(String space, String name, int how) { return false; }
    };

    /** The attributes of an element, in their order. */
    private static final class Attributes implements NamedNodeMap {
        private final Tag tag;

        Attributes(Tag tag) { this.tag = tag; }

        public int getLength() { return tag == null ? 0 : tag.attributes.size(); }
        public Node item(int index) { return index < 0 || index >= getLength() ? null : tag.attributes.get(index); }
        public Node getNamedItem(String name) { return tag == null ? null : tag.get(name); }
        public Node getNamedItemNS(String space, String name) { return tag == null ? null : tag.get(space, name); }

        private Node set(Node node, boolean spaces) {
            if (!(node instanceof Attribute)) throw wrong(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted.");
            return spaces ? tag.setAttributeNodeNS((Attr) node) : tag.setAttributeNode((Attr) node);
        }

        public Node setNamedItem(Node node) { return set(node, false); }
        public Node setNamedItemNS(Node node) { return set(node, true); }

        private Node remove(Attribute one) {
            if (one == null) throw wrong(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
            return tag.removeAttributeNode(one);
        }

        public Node removeNamedItem(String name) { return remove(tag == null ? null : tag.get(name)); }
        public Node removeNamedItemNS(String space, String name) { return remove(tag == null ? null : tag.get(space, name)); }
    }

    private static final class Tag extends Named implements Element {
        final ArrayList<Attribute> attributes = new ArrayList<>(2);

        Tag(Doc doc, String name) { super(doc, name); }
        Tag(Doc doc, String space, String name) { super(doc, space, name); }

        static boolean holds(int kind) { return kind != ATTRIBUTE_NODE && kind != DOCUMENT_NODE && kind != DOCUMENT_TYPE_NODE && kind != ENTITY_NODE && kind != NOTATION_NODE; }

        public short getNodeType() { return ELEMENT_NODE; }
        public String getTagName() { return name; }
        boolean takes(int kind) { return holds(kind); }
        public NamedNodeMap getAttributes() { return new Attributes(this); }
        public boolean hasAttributes() { return !attributes.isEmpty(); }
        public TypeInfo getSchemaTypeInfo() { return NO_TYPE; }

        Attribute get(String name) {
            for (Attribute one : attributes) if (one.name.equals(name)) return one;
            return null;
        }

        Attribute get(String space, String local) {
            if (space != null && space.isEmpty()) space = null;
            for (Attribute one : attributes) if (one.is(space, local)) return one;
            return null;
        }

        void put(Attribute one) {
            one.owner = this;
            attributes.add(one);
        }

        private static String value(Attribute one) { return one == null ? "" : one.value; }
        public String getAttribute(String name) { return value(get(name)); }
        public String getAttributeNS(String space, String name) { return value(get(space, name)); }
        public boolean hasAttribute(String name) { return get(name) != null; }
        public boolean hasAttributeNS(String space, String name) { return get(space, name) != null; }
        public Attr getAttributeNode(String name) { return get(name); }
        public Attr getAttributeNodeNS(String space, String name) { return get(space, name); }

        public void setAttribute(String name, String value) {
            Attribute one = get(name);
            if (one == null) put(one = new Attribute(doc, name));
            one.setValue(value);
        }

        public void setAttributeNS(String space, String name, String value) {
            Attribute one = get(space, name.substring(name.indexOf(':') + 1));
            if (one == null) put(one = new Attribute(doc, space, name));
            else one.rename(space, name);
            one.setValue(value);
        }

        private void leave(Attribute one) {
            if (one == null) return;
            attributes.remove(one);
            one.owner = null;
        }

        public void removeAttribute(String name) { leave(get(name)); }
        public void removeAttributeNS(String space, String name) { leave(get(space, name)); }

        private Attr set(Attr attribute, Attribute old) {
            Attribute one = (Attribute) attribute;
            if (one.doc != doc) throw wrong(DOMException.WRONG_DOCUMENT_ERR, "WRONG_DOCUMENT_ERR: A node is used in a different document than the one that created it.");
            if (one.owner != null && one.owner != this) throw wrong(DOMException.INUSE_ATTRIBUTE_ERR, "INUSE_ATTRIBUTE_ERR: An attempt is made to add an attribute that is already in use elsewhere.");
            if (old == one) return one;
            if (old == null) {
                put(one);
            } else {
                attributes.set(attributes.indexOf(old), one);
                old.owner = null;
                one.owner = this;
            }
            return old;
        }

        public Attr setAttributeNode(Attr one) { return set(one, get(one.getName())); }
        public Attr setAttributeNodeNS(Attr one) { return set(one, get(one.getNamespaceURI(), one.getLocalName() == null ? one.getName() : one.getLocalName())); }

        public Attr removeAttributeNode(Attr one) {
            if (!attributes.contains(one)) throw wrong(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
            leave((Attribute) one);
            return one;
        }

        public NodeList getElementsByTagName(String name) { return new Live(this, null, name, false); }
        public NodeList getElementsByTagNameNS(String space, String name) { return new Live(this, space, name, true); }

        private void id(Attribute one, boolean on) {
            if (one == null) throw wrong(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
            one.id = on;
        }

        public void setIdAttribute(String name, boolean on) { id(get(name), on); }
        public void setIdAttributeNS(String space, String name, boolean on) { id(get(space, name), on); }
        public void setIdAttributeNode(Attr one, boolean on) { id(attributes.contains(one) ? (Attribute) one : null, on); }

        public void normalize() {
            super.normalize();
            doc.changes++;
        }

        Item copy(Doc doc) {
            Tag out = old ? new Tag(doc, name) : new Tag(doc, space, name);
            for (Attribute one : attributes) out.put((Attribute) one.copy(doc, true, UserDataHandler.NODE_CLONED));
            return out;
        }

        void move(Doc doc) {
            super.move(doc);
            for (Attribute one : attributes) one.move(doc);
        }
    }

    /** The elements with a name below something, also those that come later. */
    private static final class Live implements NodeList {
        private final Item root;
        private final String space, name;
        private final boolean spaces;
        private ArrayList<Tag> all;
        private int changes;

        Live(Item root, String space, String name, boolean spaces) {
            this.root = root;
            this.space = space != null && space.isEmpty() ? null : space;
            this.name = name;
            this.spaces = spaces;
        }

        private ArrayList<Tag> all() {
            Doc doc = root instanceof Doc ? (Doc) root : root.doc;
            if (all != null && changes == doc.changes) return all;
            all = new ArrayList<>();
            changes = doc.changes;
            for (Item one = root.first; one != null; one = next(one)) if (one instanceof Tag && fits((Tag) one)) all.add((Tag) one);
            return all;
        }

        private Item next(Item one) {
            if (one.first != null) return one.first;
            while (one != root && one.after == null) one = one.up;
            return one == root ? null : one.after;
        }

        private boolean fits(Tag one) {
            if (!spaces) return name.equals("*") || name.equals(one.name);
            return ("*".equals(space) || Objects.equals(space, one.space)) && (name.equals("*") || name.equals(one.getLocalName()));
        }

        public int getLength() { return all().size(); }
        public Node item(int index) { return index < 0 || index >= all().size() ? null : all.get(index); }
    }

    private static final class Doc extends Item implements Document {
        int changes;
        private String encoding, said, version = "1.0", uri;
        private boolean alone, strict = true;
        private Settings settings;

        Doc() { super(null); }

        public String getNodeName() { return "#document"; }
        public short getNodeType() { return DOCUMENT_NODE; }
        public String getTextContent() { return null; }
        public void setTextContent(String text) {}
        boolean takes(int kind) { return kind == COMMENT_NODE || kind == PROCESSING_INSTRUCTION_NODE; }
        public DOMImplementation getImplementation() { return ONLY; }

        private Item only(int kind) {
            for (Item one = first; one != null; one = one.after) if (one.getNodeType() == kind) return one;
            return null;
        }

        public DocumentType getDoctype() { return (DocumentType) only(DOCUMENT_TYPE_NODE); }
        public Element getDocumentElement() { return (Element) only(ELEMENT_NODE); }
        public Element createElement(String name) { return new Tag(this, name); }
        public Element createElementNS(String space, String name) { return new Tag(this, space, name); }
        public Attr createAttribute(String name) { return new Attribute(this, name); }
        public Attr createAttributeNS(String space, String name) { return new Attribute(this, space, name); }
        public DocumentFragment createDocumentFragment() { return new Fragment(this); }
        public Text createTextNode(String text) { return new Words(this, text); }
        public Comment createComment(String text) { return new Note(this, text); }
        public CDATASection createCDATASection(String text) { return new Raw(this, text); }
        public ProcessingInstruction createProcessingInstruction(String target, String data) { return new Order(this, target, data); }
        public EntityReference createEntityReference(String name) { return new Reference(this, name); }
        public NodeList getElementsByTagName(String name) { return new Live(this, null, name, false); }
        public NodeList getElementsByTagNameNS(String space, String name) { return new Live(this, space, name, true); }

        public Element getElementById(String id) {
            NodeList all = getElementsByTagName("*");
            for (int i = 0; i < all.getLength(); i++) for (Attribute one : ((Tag) all.item(i)).attributes) if (one.id && one.value.equals(id)) return one.owner;
            return null;
        }

        public String getInputEncoding() { return encoding; }
        public String getXmlEncoding() { return said; }
        public boolean getXmlStandalone() { return alone; }
        public void setXmlStandalone(boolean on) { alone = on; }
        public String getXmlVersion() { return version; }

        public void setXmlVersion(String version) {
            if (version == null || !version.equals("1.0") && !version.equals("1.1")) throw wrong(DOMException.NOT_SUPPORTED_ERR, "XML version " + version);
            this.version = version;
        }

        public boolean getStrictErrorChecking() { return strict; }
        public void setStrictErrorChecking(boolean on) { strict = on; }
        public String getDocumentURI() { return uri; }
        public void setDocumentURI(String uri) { this.uri = uri; }
        public String getBaseURI() { return uri; }

        private static Item own(Node node) {
            if (!(node instanceof Item) || node instanceof Document || node instanceof DocumentType) throw wrong(DOMException.NOT_SUPPORTED_ERR, "NOT_SUPPORTED_ERR: The implementation does not support the requested type of object or operation.");
            return (Item) node;
        }

        public Node importNode(Node node, boolean deep) { return own(node).copy(this, deep, UserDataHandler.NODE_IMPORTED); }

        public Node adoptNode(Node node) {
            Item one = own(node);
            if (one.up != null) one.up.removeChild(one);
            if (one instanceof Attribute && ((Attribute) one).owner != null) ((Attribute) one).owner.leave((Attribute) one);
            one.move(this);
            one.tell(UserDataHandler.NODE_ADOPTED, null);
            return one;
        }

        public Node renameNode(Node node, String space, String name) {
            if (!(node instanceof Named)) throw wrong(DOMException.NOT_SUPPORTED_ERR, "only elements and attributes have names to change");
            if (((Item) node).doc != this) throw wrong(DOMException.WRONG_DOCUMENT_ERR, "WRONG_DOCUMENT_ERR: A node is used in a different document than the one that created it.");
            ((Named) node).rename(space, name);
            changes++;
            ((Item) node).tell(UserDataHandler.NODE_RENAMED, null);
            return node;
        }

        public DOMConfiguration getDomConfig() {
            if (settings == null) settings = new Settings();
            return settings;
        }

        public void normalizeDocument() {
            Settings how = (Settings) getDomConfig();
            change(this, !how.is("comments"), !how.is("cdata-sections"));
            normalize();
        }

        private static void change(Item root, boolean notes, boolean raw) {
            for (Item one = root.first; one != null; ) {
                Item next = one.after;
                if (notes && one instanceof Note) root.removeChild(one);
                else if (raw && one instanceof Raw) root.replaceChild(new Words(one.doc, ((Raw) one).data), one);
                else change(one, notes, raw);
                one = next;
            }
        }

        Item copy(Doc none) {
            Doc out = new Doc();
            out.encoding = encoding;
            out.said = said;
            out.version = version;
            out.alone = alone;
            out.uri = uri;
            return out;
        }

        Item copy(Doc none, boolean deep, short what) {
            Doc out = (Doc) copy(none);
            if (deep) for (Item one = first; one != null; one = one.after) out.add(one.copy(out, true, what));
            tell(what, out);
            return out;
        }
    }

    private static final class Settings implements DOMConfiguration {
        private static final String ON = " cdata-sections comments element-content-whitespace entities namespaces namespace-declarations split-cdata-sections well-formed infoset ";
        private static final String OFF = " canonical-form check-character-normalization datatype-normalization normalize-characters validate validate-if-schema ";
        private final HashMap<String, Object> set = new HashMap<>();

        private static boolean knows(String list, String name) { return list.contains(" " + name.toLowerCase(java.util.Locale.ROOT) + " "); }
        boolean is(String name) { return !Boolean.FALSE.equals(set.get(name)); }

        public boolean canSetParameter(String name, Object value) {
            if (name.equals("error-handler")) return value == null || value instanceof DOMErrorHandler;
            return knows(name.equals("comments") || name.equals("cdata-sections") ? " " + name + " " : ON, name) && (value == Boolean.TRUE || name.equals("comments") || name.equals("cdata-sections")) || knows(OFF, name) && value == Boolean.FALSE;
        }

        public void setParameter(String name, Object value) {
            if (!canSetParameter(name, value)) throw wrong(knows(ON + OFF, name) ? DOMException.NOT_SUPPORTED_ERR : DOMException.NOT_FOUND_ERR, name + " = " + value);
            set.put(name.toLowerCase(java.util.Locale.ROOT), value);
        }

        public Object getParameter(String name) {
            if (name.equals("error-handler") || set.containsKey(name)) return set.get(name);
            if (!knows(ON + OFF, name)) throw wrong(DOMException.NOT_FOUND_ERR, name);
            return knows(ON, name);
        }

        public DOMStringList getParameterNames() {
            ArrayList<String> all = new ArrayList<>(java.util.Arrays.asList((ON + OFF + "error-handler").trim().split(" +")));
            return new DOMStringList() {
                public int getLength() { return all.size(); }
                public String item(int index) { return index < 0 || index >= all.size() ? null : all.get(index); }
                public boolean contains(String name) { return all.contains(name); }
            };
        }
    }

    /** Makes a tree of what it is told. */
    static final class Builder extends org.xml.sax.ext.DefaultHandler2 {
        private final Doc doc;
        private final TextXml parser;
        private final boolean spaces, notes, join;
        private Item at;
        private final Item root, next;
        private boolean raw, inType;
        private final StringBuilder text = new StringBuilder();
        private ArrayList<String> names;

        /** `parser` is who tells, if that is our own, and `next` what is behind all that is new. */
        Builder(Node root, Node next, TextXml parser, boolean spaces, boolean notes, boolean join) {
            this.root = at = (Item) root;
            this.next = (Item) next;
            doc = root instanceof Doc ? (Doc) root : this.root.doc;
            this.parser = parser;
            this.spaces = spaces;
            this.notes = notes;
            this.join = join;
        }

        private void add(Item item) {
            if (at == root && next != null) at.insertBefore(item, next);
            else at.add(item);
        }

        private void flush() {
            if (text.length() == 0) return;
            if (at != doc) add(raw ? new Raw(doc, text.toString()) : new Words(doc, text.toString()));
            text.setLength(0);
        }

        public void startDocument() {
            if (parser == null || root != doc) return;
            doc.encoding = parser.getInputEncoding();
            doc.said = parser.getInputEncoding();
            if (parser.version != null) doc.version = parser.version;
            doc.alone = parser.alone != null && parser.alone;
        }

        public void startPrefixMapping(String prefix, String uri) {
            if (parser != null) return;
            if (names == null) names = new ArrayList<>();
            names.add(prefix.isEmpty() ? "xmlns" : "xmlns:" + prefix);
            names.add(uri);
        }

        public void startElement(String space, String local, String full, org.xml.sax.Attributes all) {
            flush();
            boolean aware = spaces && (parser != null || local != null && !local.isEmpty());
            Tag tag = aware ? new Tag(doc, space, full == null || full.isEmpty() ? local : full) : new Tag(doc, full);
            for (int i = 0; i < all.getLength(); i++) {
                String name = all.getQName(i) == null || all.getQName(i).isEmpty() ? all.getLocalName(i) : all.getQName(i);
                boolean names = name.equals("xmlns") || name.startsWith("xmlns:");
                Attribute one = aware ? new Attribute(doc, names ? TextXml.NAMES_SPACE : all.getURI(i), name) : new Attribute(doc, name);
                one.value = all.getValue(i);
                one.id = "ID".equals(all.getType(i));
                if (parser != null) one.specified = !parser.isAttributeDefault(i);
                tag.put(one);
            }
            for (int i = 0; names != null && i < names.size(); i += 2) if (tag.get(names.get(i)) == null) tag.setAttributeNS(TextXml.NAMES_SPACE, names.get(i), names.get(i + 1));
            names = null;
            add(tag);
            at = tag;
        }

        public void endElement(String space, String local, String full) {
            flush();
            at = at.up;
        }

        public void endDocument() { flush(); }

        public void characters(char[] letters, int start, int count) { text.append(letters, start, count); }
        public void ignorableWhitespace(char[] letters, int start, int count) { characters(letters, start, count); }

        public void startCDATA() {
            if (join) return;
            flush();
            raw = true;
        }

        public void endCDATA() {
            if (!raw) return;
            if (text.length() == 0) add(new Raw(doc, ""));
            flush();
            raw = false;
        }

        public void comment(char[] letters, int start, int count) {
            if (inType || !notes) return;
            flush();
            add(new Note(doc, new String(letters, start, count)));
        }

        public void processingInstruction(String target, String data) {
            flush();
            add(new Order(doc, target, data));
        }

        public void startDTD(String name, String publicId, String systemId) {
            inType = true;
            if (root != doc) return;
            Type type = new Type(doc, name, publicId, systemId);
            if (parser != null) type.subset = parser.subset;
            add(type);
        }

        public void endDTD() { inType = false; }
    }
}
