// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import javax.xml.namespace.NamespaceContext;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXResult;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.*;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;

/** XML as trees, as events and as text, and finding things in it. */
public final class Papers implements Runnable {
    private static final String SHOP = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        + "<!DOCTYPE shop [\n<!ENTITY who \"Anna &amp; Ben\">\n<!ELEMENT item (#PCDATA)>\n<!ATTLIST item id ID #REQUIRED kind CDATA \"plain\">\n]>\n"
        + "<?style big?>\n<shop xmlns:p=\"urn:price\" owner=\"&who;\">\n  <!-- first -->\n"
        + "  <item id=\"a\" p:cost=\"3.5\">Tea &lt;green&gt;</item>\n  <item id=\"b\" kind=\"hot\" p:cost=\"12\">Cof<![CDATA[<f>]]>ee</item>\n"
        + "  <p:note lang=\"de\" xml:lang=\"de-AT\">Gr\u00fc\u00dfe &who; &#x1F600;</p:note>\n"
        + "  <box><item id=\"c\" p:cost=\"-1\">Cup<b>big</b>tail</item><empty/></box>\n</shop>";

    private final StringBuilder out = new StringBuilder();

    private interface Try {
        Object go() throws Exception;
    }

    private void say(String what, Try one) {
        String found;
        try {
            found = String.valueOf(one.go());
        } catch (DOMException e) {
            found = "DOMException " + e.code;
        } catch (Exception e) {
            found = e.getClass().getName();
        }
        out.append(what).append(": ").append(found.replace("\n", "\\n")).append('\n');
    }

    private static Document read(String text, boolean spaces) throws Exception {
        DocumentBuilderFactory how = DocumentBuilderFactory.newInstance();
        how.setNamespaceAware(spaces);
        DocumentBuilder builder = how.newDocumentBuilder();
        builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
        return builder.parse(new InputSource(new StringReader(text)));
    }

    private static void tree(Node node, String before, StringBuilder out) {
        out.append(before).append(node.getNodeType()).append(' ').append(node.getNodeName()).append(" ns=").append(node.getNamespaceURI()).append(" local=").append(node.getLocalName())
            .append(" prefix=").append(node.getPrefix()).append(" value=").append(node.getNodeValue());
        NamedNodeMap all = node.getAttributes();
        String[] said = new String[all == null ? 0 : all.getLength()];
        for (int i = 0; i < said.length; i++) said[i] = all.item(i).getNodeName() + "{" + all.item(i).getNamespaceURI() + "}=" + all.item(i).getNodeValue() + (((Attr) all.item(i)).getSpecified() ? "" : " (default)") + (((Attr) all.item(i)).isId() ? " (id)" : "");
        Arrays.sort(said);
        if (said.length > 0) out.append(' ').append(Arrays.toString(said));
        out.append('|');
        for (Node one = node.getFirstChild(); one != null; one = one.getNextSibling()) tree(one, before + ">", out);
    }

    private static String write(Source from, String... how) throws Exception {
        Transformer one = TransformerFactory.newInstance().newTransformer();
        for (int i = 0; i < how.length; i += 2) one.setOutputProperty(how[i], how[i + 1]);
        StringWriter out = new StringWriter();
        one.transform(from, new StreamResult(out));
        return out.toString();
    }

    private static String names(NodeList all) {
        StringBuilder out = new StringBuilder().append(all.getLength());
        for (int i = 0; i < all.getLength(); i++) out.append(' ').append(all.item(i).getNodeName()).append('=').append(all.item(i).getTextContent().trim());
        return out.toString();
    }

    private void trees() throws Exception {
        Document doc = read(SHOP, true);
        say("tree", () -> { StringBuilder all = new StringBuilder(); tree(doc, "", all); return all; });
        say("without namespaces", () -> { StringBuilder all = new StringBuilder(); tree(read("<a:b xmlns:a='u' a:c='1'><d/></a:b>", false), "", all); return all; });
        say("text", () -> doc.getDocumentElement().getTextContent());
        say("about", () -> doc.getXmlVersion() + " " + doc.getXmlStandalone() + " " + doc.getDoctype().getName() + " " + doc.getDoctype().getPublicId());
        say("by id", () -> doc.getElementById("b").getTextContent() + " " + doc.getElementById("z"));
        say("by name", () -> names(doc.getElementsByTagName("item")));
        say("by namespace", () -> names(doc.getElementsByTagNameNS("urn:price", "*")) + " / " + names(doc.getElementsByTagNameNS("*", "item")));
        say("lookup", () -> doc.getDocumentElement().lookupNamespaceURI("p") + " " + doc.getDocumentElement().lookupPrefix("urn:price") + " " + doc.getDocumentElement().lookupNamespaceURI("q"));
        for (String bad : new String[] {"<a>", "<a></b>", "<a b='1' b='2'/>", "<a>&none;</a>", "<a b=c/>", "", "<a/><b/>", "<x:a/>", "<a>]]></a>", "<a b='<'/>", "text", "<a><!-- -- --></a>"}) say("bad " + bad, () -> read(bad, true));
    }

    private void changes() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("list");
        doc.appendChild(root);
        NodeList live = root.getElementsByTagName("one");
        for (int i = 0; i < 4; i++) {
            Element one = doc.createElement("one");
            one.setAttribute("n", "" + i);
            one.appendChild(doc.createTextNode("t" + i));
            root.appendChild(one);
        }
        say("live", () -> live.getLength());
        root.insertBefore(root.getLastChild(), root.getFirstChild());
        root.removeChild(live.item(1));
        root.replaceChild(doc.createComment("gone"), live.item(1));
        say("changed", () -> write(new DOMSource(doc), OutputKeys.OMIT_XML_DECLARATION, "yes") + live.getLength());
        DocumentFragment some = doc.createDocumentFragment();
        some.appendChild(doc.createElement("x"));
        some.appendChild(doc.createCDATASection("raw <&>"));
        root.insertBefore(some, root.getFirstChild());
        say("fragment", () -> write(new DOMSource(root), OutputKeys.OMIT_XML_DECLARATION, "yes") + some.hasChildNodes());
        say("second root", () -> doc.appendChild(doc.createElement("more")));
        say("itself", () -> root.getFirstChild().appendChild(root));
        say("not there", () -> root.removeChild(doc.createElement("q")));
        say("other document", () -> root.appendChild(read("<a/>", true).getDocumentElement()));
        say("bad name", () -> doc.createElement("1 2"));
        say("bad prefix", () -> doc.createElementNS(null, "a:b"));
        say("import", () -> {
            Node mine = doc.importNode(read("<a b='1'><c/>d</a>", true).getDocumentElement(), true);
            root.appendChild(mine);
            return mine.getOwnerDocument() == doc && mine.getChildNodes().getLength() == 2;
        });
        say("copy", () -> root.cloneNode(true).isEqualNode(root) + " " + root.cloneNode(false).isEqualNode(root));
        say("rename", () -> doc.renameNode(root.getLastChild(), "urn:n", "n:new").getNodeName());
        say("order", () -> root.compareDocumentPosition(root.getFirstChild()) + " " + root.getFirstChild().compareDocumentPosition(root) + " " + root.getFirstChild().compareDocumentPosition(root.getLastChild()));
        Text text = doc.createTextNode("Hello world");
        root.appendChild(text);
        say("split", () -> text.splitText(5).getData() + "|" + text.getData() + "|" + text.getWholeText());
        root.normalize();
        say("joined", () -> root.getLastChild().getNodeValue());
        say("letters", () -> { text.replaceData(0, 5, "Bye"); text.insertData(3, "!"); text.deleteData(4, 2); text.appendData("."); return text.getData() + text.getLength() + text.substringData(2, 100); });
        say("too far", () -> text.substringData(99, 1));
        say("attributes", () -> {
            Element one = doc.createElementNS("urn:a", "a:e");
            one.setAttributeNS("urn:b", "b:k", "1");
            one.setAttributeNS("urn:b", "c:k", "2");
            one.setAttribute("z", "<\"'\t&>");
            return one.getAttributeNS("urn:b", "k") + one.getAttributes().getLength() + one.getAttribute("c:k") + one.hasAttribute("b:k") + "[" + one.getAttribute("no") + "]";
        });
        say("signs", () -> { Element one = doc.createElement("o"); one.setAttribute("z", "<\"'\t&>"); return write(new DOMSource(one), OutputKeys.OMIT_XML_DECLARATION, "yes"); });
        say("used attribute", () -> { Element one = doc.createElement("o"); one.setAttribute("a", "1"); return doc.createElement("p").setAttributeNode(one.getAttributeNode("a")); });
        root.setTextContent("only <this>");
        say("set text", () -> write(new DOMSource(doc)));
    }

    private void writing() throws Exception {
        String indent = "{http://xml.apache.org/xslt}indent-amount";
        Document doc = read("<a><b x='1'><c/></b><d>text</d><!-- note --><?go on?></a>", true);
        say("plain", () -> write(new DOMSource(doc)));
        say("indented", () -> write(new DOMSource(doc), OutputKeys.INDENT, "yes", indent, "2", OutputKeys.OMIT_XML_DECLARATION, "yes"));
        say("ascii", () -> write(new DOMSource(read("<a b='\u00e9'>\u20ac\ud83d\ude00</a>", true)), OutputKeys.ENCODING, "US-ASCII"));
        say("text", () -> write(new DOMSource(doc), OutputKeys.METHOD, "text"));
        say("doctype", () -> write(new DOMSource(doc.getElementsByTagName("b").item(0)), OutputKeys.DOCTYPE_SYSTEM, "b.dtd", OutputKeys.DOCTYPE_PUBLIC, "-//B", OutputKeys.OMIT_XML_DECLARATION, "yes"));
        say("raw", () -> write(new DOMSource(doc), OutputKeys.CDATA_SECTION_ELEMENTS, "d", OutputKeys.OMIT_XML_DECLARATION, "yes"));
        say("stream", () -> write(new StreamSource(new StringReader("<a xmlns='u' xmlns:q='v'><q:b q:c='1'/>&#13;x</a>"))));
        say("namespaces", () -> {
            Document made = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element root = made.createElementNS("urn:r", "r");
            made.appendChild(root);
            root.appendChild(made.createElementNS("urn:s", "s:in")).appendChild(made.createElementNS("urn:r", "r"));
            root.appendChild(made.createElementNS(null, "none"));
            return write(new DOMSource(made), OutputKeys.OMIT_XML_DECLARATION, "yes");
        });
        say("to a tree", () -> {
            DOMResult to = new DOMResult();
            TransformerFactory.newInstance().newTransformer().transform(new StreamSource(new StringReader("<a b='1'>x<c/><!--n--></a>")), to);
            return write(new DOMSource(to.getNode()), OutputKeys.OMIT_XML_DECLARATION, "yes");
        });
        say("to events", () -> {
            Told told = new Told();
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(doc), new SAXResult(told));
            return told.out;
        });
        say("bad property", () -> write(new DOMSource(doc), "nothing", "1"));
    }

    private static final class Told extends org.xml.sax.ext.DefaultHandler2 {
        final StringBuilder out = new StringBuilder();
        public void startElement(String space, String local, String name, Attributes all) {
            out.append('<').append(space).append('|').append(local).append('|').append(name);
            for (int i = 0; i < all.getLength(); i++) out.append(' ').append(all.getURI(i)).append('|').append(all.getLocalName(i)).append('|').append(all.getQName(i)).append('|').append(all.getType(i)).append('=').append(all.getValue(i));
            out.append('>');
        }
        public void endElement(String space, String local, String name) { out.append("</").append(name).append('>'); }
        public void characters(char[] text, int start, int count) { out.append(text, start, count); }
        public void processingInstruction(String target, String data) { out.append("<?").append(target).append(' ').append(data).append("?>"); }
        public void startPrefixMapping(String prefix, String uri) { out.append("(+").append(prefix).append('=').append(uri).append(')'); }
        public void endPrefixMapping(String prefix) { out.append("(-").append(prefix).append(')'); }
    }

    private void events() {
        say("events", () -> {
            Told told = new Told();
            SAXParserFactory how = SAXParserFactory.newInstance();
            how.setNamespaceAware(true);
            how.newSAXParser().parse(new InputSource(new StringReader(SHOP)), told);
            return told.out;
        });
    }

    private void finding() throws Exception {
        Document doc = read(SHOP, true);
        XPath path = XPathFactory.newInstance().newXPath();
        path.setNamespaceContext(new NamespaceContext() {
            public String getNamespaceURI(String prefix) { return prefix.equals("p") ? "urn:price" : ""; }
            public String getPrefix(String uri) { return null; }
            public Iterator<String> getPrefixes(String uri) { return Collections.<String>emptyList().iterator(); }
        });
        path.setXPathVariableResolver(name -> name.equals(new QName("want")) ? "hot" : null);
        for (String one : new String[] {"/shop/item", "//item", "//item[2]", "//item[last()]", "/shop/item[position()<2]", "//item[@kind=$want]", "//@id", "//p:note", "//*[@p:cost>3]", "//item/..", "//b/ancestor::*",
            "//b/ancestor::*[1]", "//empty/preceding::item", "//item[1]/following::*", "//item[@id='b']/preceding-sibling::*[1]", "//item[@id='a']/following-sibling::*", "//comment()", "//processing-instruction('style')",
            "//item | //empty", "(//item)[3]", "//item[b]", "//item[not(b)]", "/shop/box/item/text()", "descendant::box/child::node()", "//*[self::empty or self::b]", "id('c a')", "//*[lang('de')]", "//item[@id='a' or @id='c'][2]", "nowhere"}) {
            say(one, () -> names((NodeList) path.evaluate(one, doc, XPathConstants.NODESET)));
        }
        for (String one : new String[] {"count(//item)", "sum(//item/@p:cost)", "string(//item)", "name(//p:note)", "local-name(//p:note)", "namespace-uri(//p:note)", "concat('a', 1, true())", "substring('12345', 2, 3)", "substring('12345', 1.5, 2.6)",
            "substring('12345', 0)", "substring-before('1999/04', '/')", "substring-after('1999/04', '/')", "normalize-space('  a  b ')", "translate('bar', 'abc', 'AB')", "string-length('h\u00e9\ud83d\ude00')", "floor(-1.5)", "ceiling(-1.5)", "round(-1.5)", "round(2.5)",
            "7 mod -2", "-7 mod 2", "1 div 0", "-1 div 0", "0 div 0", "1 div 3", "1.0", "1000000 * 1000000", "0.0001", "2 + 3 * 4 - 1", "-(3)", "'a' = 'a'", "1 = '1'", "true() = 'x'", "//item = 'Cupbigtail'", "//item != 'Cupbigtail'", "//@p:cost < 0", "1 < 2 and 2 < 1", "1 < 2 or nowhere",
            "starts-with('abc', 'ab')", "contains('abc', 'd')", "boolean(//item)", "number('x')", "number(' 12 ')", "not(0)", "/shop/@owner", "string(/)", "count(//item[1])", "div", "1 +", "//", "foo()", "$none", "//item[", "q:x", "'open"}) {
            say(one, () -> path.evaluate(one, doc));
        }
        say("as number", () -> path.evaluate("//item[2]/@p:cost", doc, XPathConstants.NUMBER));
        say("as truth", () -> path.evaluate("//none", doc, XPathConstants.BOOLEAN));
        say("as node", () -> ((Node) path.evaluate("//b", doc, XPathConstants.NODE)).getNodeName() + path.evaluate("//none", doc, XPathConstants.NODE));
        say("number as nodes", () -> path.evaluate("1", doc, XPathConstants.NODESET));
        say("from text", () -> path.evaluate("/a/b", new InputSource(new StringReader("<a><b>7</b></a>"))));
        say("from a node", () -> path.evaluate("item/b", doc.getElementsByTagName("box").item(0)));
    }

    public void run() {
        for (Try part : new Try[] {() -> { trees(); return null; }, () -> { changes(); return null; }, () -> { writing(); return null; }, () -> { events(); return null; }, () -> { finding(); return null; }}) {
            try {
                part.go();
            } catch (Exception e) {
                out.append("failed: ").append(e).append('\n');
            }
        }
    }

    @Override public String toString() {
        if (out.length() == 0) run();
        return out.toString();
    }

    public static void main(String[] args) { System.out.print(new Papers()); }
}
