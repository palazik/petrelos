// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Tells a handler what a parser finds. */
public final class Sax {
    private Sax() {}

    private static String none(String text) { return text == null ? "" : text; }
    private static String full(String prefix, String name) { return prefix == null || prefix.isEmpty() ? name : prefix + ":" + name; }

    public static void run(XmlPullParser parser, ContentHandler to) throws XmlPullParserException, IOException, SAXException {
        for (int type = parser.getEventType(); ; type = parser.next()) {
            switch (type) {
                case XmlPullParser.START_DOCUMENT: to.startDocument(); break;
                case XmlPullParser.END_DOCUMENT: to.endDocument(); return;
                case XmlPullParser.START_TAG: {
                    for (int i = parser.getNamespaceCount(parser.getDepth() - 1); i < parser.getNamespaceCount(parser.getDepth()); i++) to.startPrefixMapping(none(parser.getNamespacePrefix(i)), none(parser.getNamespaceUri(i)));
                    AttributesImpl all = new AttributesImpl();
                    for (int i = 0; i < parser.getAttributeCount(); i++) all.addAttribute(none(parser.getAttributeNamespace(i)), parser.getAttributeName(i), full(parser.getAttributePrefix(i), parser.getAttributeName(i)), "CDATA", parser.getAttributeValue(i));
                    to.startElement(none(parser.getNamespace()), parser.getName(), full(parser.getPrefix(), parser.getName()), all);
                    break;
                }
                case XmlPullParser.END_TAG:
                    to.endElement(none(parser.getNamespace()), parser.getName(), full(parser.getPrefix(), parser.getName()));
                    for (int i = parser.getNamespaceCount(parser.getDepth()) - 1; i >= parser.getNamespaceCount(parser.getDepth() - 1); i--) to.endPrefixMapping(none(parser.getNamespacePrefix(i)));
                    break;
                case XmlPullParser.TEXT: {
                    String text = parser.getText();
                    if (text != null) to.characters(text.toCharArray(), 0, text.length());
                    break;
                }
            }
        }
    }
}
