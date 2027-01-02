// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import javax.xml.namespace.NamespaceContext;
import javax.xml.namespace.QName;
import javax.xml.xpath.*;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** Finds things in trees with XPath 1.0. A value is a Double, a String, a Boolean or a Nodes. */
public final class Ways implements XPath {
    private NamespaceContext spaces;
    private XPathVariableResolver variables;
    private XPathFunctionResolver functions;

    public void reset() {
        spaces = null;
        variables = null;
        functions = null;
    }

    public void setXPathVariableResolver(XPathVariableResolver one) { variables = java.util.Objects.requireNonNull(one); }
    public XPathVariableResolver getXPathVariableResolver() { return variables; }
    public void setXPathFunctionResolver(XPathFunctionResolver one) { functions = java.util.Objects.requireNonNull(one); }
    public XPathFunctionResolver getXPathFunctionResolver() { return functions; }
    public void setNamespaceContext(NamespaceContext one) { spaces = java.util.Objects.requireNonNull(one); }
    public NamespaceContext getNamespaceContext() { return spaces; }
    public Object evaluate(String text, Object item, QName as) throws XPathExpressionException { return compile(text).evaluate(item, as); }
    public String evaluate(String text, Object item) throws XPathExpressionException { return compile(text).evaluate(item); }
    public Object evaluate(String text, InputSource from, QName as) throws XPathExpressionException { return compile(text).evaluate(from, as); }
    public String evaluate(String text, InputSource from) throws XPathExpressionException { return compile(text).evaluate(from); }

    public XPathExpression compile(String text) throws XPathExpressionException {
        if (text == null) throw new NullPointerException("expression == null");
        Reader reader = new Reader(text);
        Part part = reader.or();
        if (reader.at < reader.tokens.size()) throw new XPathExpressionException("unexpected '" + reader.tokens.get(reader.at) + "' in " + text);
        return new XPathExpression() {
            public Object evaluate(Object item, QName as) throws XPathExpressionException {
                if (as == null) throw new NullPointerException("returnType == null");
                if (item != null && !(item instanceof Node)) throw new IllegalArgumentException("not a node: " + item.getClass().getName());
                if (!Arrays.asList(XPathConstants.NUMBER, XPathConstants.STRING, XPathConstants.BOOLEAN, XPathConstants.NODE, XPathConstants.NODESET).contains(as)) throw new IllegalArgumentException("Unsupported return type " + as);
                Place place = new Place();
                // Without anything to look at there still are numbers and texts.
                place.node = item == null ? Dom.document() : (Node) item;
                place.at = place.count = 1;
                return as(part.of(place), as);
            }

            public String evaluate(Object item) throws XPathExpressionException { return (String) evaluate(item, XPathConstants.STRING); }
            public String evaluate(InputSource from) throws XPathExpressionException { return (String) evaluate(from, XPathConstants.STRING); }

            public Object evaluate(InputSource from, QName as) throws XPathExpressionException {
                try {
                    return evaluate(new TreeReader(true, true, false).parse(from), as);
                } catch (org.xml.sax.SAXException | java.io.IOException e) {
                    throw new XPathExpressionException(e);
                }
            }
        };
    }

    private static Object as(Object value, QName as) throws XPathExpressionException {
        if (as.equals(XPathConstants.STRING)) return text(value);
        if (as.equals(XPathConstants.NUMBER)) return number(value);
        if (as.equals(XPathConstants.BOOLEAN)) return truth(value);
        if (!(value instanceof Nodes)) throw new XPathExpressionException("this expression finds no nodes");
        if (as.equals(XPathConstants.NODESET)) return value;
        return ((Nodes) value).all.isEmpty() ? null : ((Nodes) value).all.get(0);
    }

    /** Nodes in the order of the document. */
    private static final class Nodes implements NodeList {
        final ArrayList<Node> all;
        Nodes(ArrayList<Node> all) { this.all = all; }
        public int getLength() { return all.size(); }
        public Node item(int index) { return index < 0 || index >= all.size() ? null : all.get(index); }
    }

    private static final class Place {
        Node node;
        int at, count;
    }

    private interface Part {
        Object of(Place place) throws XPathExpressionException;
    }

    // ---- Values

    private static String text(Node node) {
        int kind = node.getNodeType();
        if (kind != Node.DOCUMENT_NODE) return none(node.getTextContent());
        StringBuilder out = new StringBuilder();
        for (Node one = node.getFirstChild(); one != null; one = one.getNextSibling()) if (one.getNodeType() == Node.ELEMENT_NODE) out.append(one.getTextContent());
        return out.toString();
    }

    private static String none(String text) { return text == null ? "" : text; }

    private static String text(Object value) {
        if (value instanceof Nodes) return ((Nodes) value).all.isEmpty() ? "" : text(((Nodes) value).all.get(0));
        if (!(value instanceof Double)) return value.toString();
        double number = (Double) value;
        if (Double.isNaN(number) || Double.isInfinite(number)) return value.toString();
        if (number == Math.rint(number) && Math.abs(number) < 1e15) return Long.toString((long) number);
        return new java.math.BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
    }

    private static double number(Object value) {
        if (value instanceof Double) return (Double) value;
        if (value instanceof Boolean) return (Boolean) value ? 1 : 0;
        String text = text(value).trim();
        boolean good = !text.isEmpty() && !text.equals("-") && !text.equals(".");
        for (int i = 0, dots = 0; i < text.length() && good; i++) {
            char c = text.charAt(i);
            good = c >= '0' && c <= '9' || c == '.' && dots++ == 0 || c == '-' && i == 0;
        }
        try {
            return good ? Double.parseDouble(text) : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private static boolean truth(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof Nodes) return !((Nodes) value).all.isEmpty();
        if (value instanceof Double) return (Double) value != 0 && !((Double) value).isNaN();
        return !text(value).isEmpty();
    }

    private static boolean compare(String how, double a, double b) {
        switch (how) {
            case "<": return a < b;
            case "<=": return a <= b;
            case ">": return a > b;
            default: return a >= b;
        }
    }

    private static boolean compare(String how, Object a, Object b) {
        boolean same = how.equals("="), other = how.equals("!=");
        if (a instanceof Nodes && !(b instanceof Boolean)) {
            for (Node one : ((Nodes) a).all) if (compare(how, text(one), b)) return true;
            return false;
        }
        if (b instanceof Nodes && !(a instanceof Boolean)) {
            for (Node one : ((Nodes) b).all) if (compare(how, a, text(one))) return true;
            return false;
        }
        if (!same && !other) return compare(how, number(a), number(b));
        boolean equal;
        if (a instanceof Boolean || b instanceof Boolean) equal = truth(a) == truth(b);
        else if (a instanceof Double || b instanceof Double) return same ? number(a) == number(b) : number(a) != number(b);
        else equal = text(a).equals(text(b));
        return equal == same;
    }

    // ---- Where to look

    private static Node up(Node node) { return node.getNodeType() == Node.ATTRIBUTE_NODE ? ((org.w3c.dom.Attr) node).getOwnerElement() : node.getParentNode(); }

    private static void below(Node node, ArrayList<Node> out) {
        for (Node one = node.getNodeType() == Node.ATTRIBUTE_NODE ? null : node.getFirstChild(); one != null; one = one.getNextSibling()) {
            if (one.getNodeType() == Node.DOCUMENT_TYPE_NODE) continue;
            out.add(one);
            below(one, out);
        }
    }

    /** All nodes that an axis leads to, the nearest first. */
    private static ArrayList<Node> axis(String axis, Node node) throws XPathExpressionException {
        ArrayList<Node> out = new ArrayList<>();
        boolean attribute = node.getNodeType() == Node.ATTRIBUTE_NODE;
        switch (axis) {
            case "child":
                if (!attribute) for (Node one = node.getFirstChild(); one != null; one = one.getNextSibling()) if (one.getNodeType() != Node.DOCUMENT_TYPE_NODE) out.add(one);
                break;
            case "descendant-or-self": out.add(node); below(node, out); break;
            case "descendant": below(node, out); break;
            case "self": out.add(node); break;
            case "parent": if (up(node) != null) out.add(up(node)); break;
            case "ancestor-or-self": out.add(node);
                // And then all above it.
            case "ancestor": for (Node one = up(node); one != null; one = up(one)) out.add(one); break;
            case "following-sibling": if (!attribute) for (Node one = node.getNextSibling(); one != null; one = one.getNextSibling()) out.add(one); break;
            case "preceding-sibling": if (!attribute) for (Node one = node.getPreviousSibling(); one != null; one = one.getPreviousSibling()) out.add(one); break;
            case "following":
                if (attribute) {
                    node = up(node);
                    below(node, out);
                }
                for (; node != null; node = node.getParentNode()) for (Node one = node.getNextSibling(); one != null; one = one.getNextSibling()) out.addAll(axis("descendant-or-self", one));
                break;
            case "preceding":
                for (node = attribute ? up(node) : node; node != null; node = node.getParentNode()) {
                    for (Node one = node.getPreviousSibling(); one != null; one = one.getPreviousSibling()) {
                        if (one.getNodeType() == Node.DOCUMENT_TYPE_NODE) continue;
                        ArrayList<Node> all = axis("descendant-or-self", one);
                        Collections.reverse(all);
                        out.addAll(all);
                    }
                }
                break;
            case "attribute": {
                NamedNodeMap all = node.getAttributes();
                for (int i = 0; all != null && i < all.getLength(); i++) {
                    String name = all.item(i).getNodeName();
                    if (!name.equals("xmlns") && !name.startsWith("xmlns:")) out.add(all.item(i));
                }
                break;
            }
            default: throw new XPathExpressionException("the axis " + axis + " is not supported");
        }
        return out;
    }

    /** One step of a path: an axis, what a node has to be, and what has to hold for it. */
    private static final class Step {
        String axis = "child", kind, space, name, target;
        final ArrayList<Part> wants = new ArrayList<>();

        private boolean fits(Node node) {
            int type = node.getNodeType();
            if (kind != null) {
                switch (kind) {
                    case "node": return true;
                    case "text": return type == Node.TEXT_NODE || type == Node.CDATA_SECTION_NODE;
                    case "comment": return type == Node.COMMENT_NODE;
                    default: return type == Node.PROCESSING_INSTRUCTION_NODE && (target == null || target.equals(node.getNodeName()));
                }
            }
            if (type != (axis.equals("attribute") ? Node.ATTRIBUTE_NODE : Node.ELEMENT_NODE)) return false;
            if (name.equals("*")) return space == null || space.equals(node.getNamespaceURI());
            String local = node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
            return name.equals(local) && none(space).equals(none(node.getNamespaceURI()));
        }

        ArrayList<Node> from(Node node) throws XPathExpressionException {
            ArrayList<Node> out = new ArrayList<>();
            for (Node one : axis(axis, node)) if (fits(one)) out.add(one);
            return only(out, wants);
        }

        boolean isBackwards() { return axis.startsWith("ancestor") || axis.startsWith("preceding"); }
    }

    private static ArrayList<Node> only(ArrayList<Node> all, ArrayList<Part> wants) throws XPathExpressionException {
        for (Part want : wants) {
            ArrayList<Node> good = new ArrayList<>();
            Place place = new Place();
            place.count = all.size();
            for (Node one : all) {
                place.node = one;
                place.at++;
                Object value = want.of(place);
                if (value instanceof Double ? (Double) value == place.at : truth(value)) good.add(one);
            }
            all = good;
        }
        return all;
    }

    private static ArrayList<Node> sorted(ArrayList<Node> all) {
        Collections.sort(all, (a, b) -> a == b ? 0 : (a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING) != 0 ? -1 : 1);
        return all;
    }

    private static Nodes walk(ArrayList<Node> from, List<Step> steps) throws XPathExpressionException {
        ArrayList<Node> all = from;
        for (Step step : steps) {
            ArrayList<Node> next;
            if (all.size() == 1) {
                next = step.from(all.get(0));
                if (step.isBackwards()) Collections.reverse(next);
            } else {
                LinkedHashSet<Node> found = new LinkedHashSet<>();
                for (Node one : all) found.addAll(step.from(one));
                next = new ArrayList<>(found);
                if (!step.axis.equals("attribute") && !step.axis.equals("self")) sorted(next);
            }
            all = next;
        }
        return new Nodes(all);
    }

    // ---- Reading an expression

    private final class Reader {
        private final String text;
        final ArrayList<String> tokens = new ArrayList<>();
        int at;

        Reader(String text) throws XPathExpressionException {
            this.text = text;
            for (int i = 0; i < text.length(); ) {
                char c = text.charAt(i);
                int start = i;
                if (c <= ' ') {
                    i++;
                    continue;
                }
                if (c == '"' || c == '\'') {
                    i = text.indexOf(c, i + 1) + 1;
                    if (i == 0) throw wrong("a text does not end");
                } else if (c >= '0' && c <= '9' || c == '.' && i + 1 < text.length() && Character.isDigit(text.charAt(i + 1))) {
                    while (i < text.length() && (Character.isDigit(text.charAt(i)) || text.charAt(i) == '.')) i++;
                } else if (isStart(c)) {
                    while (i < text.length() && (isStart(text.charAt(i)) || Character.isDigit(text.charAt(i)) || text.charAt(i) == '-' || text.charAt(i) == '.')) i++;
                    // One colon is a part of a name, and two are behind an axis.
                    if (i + 1 < text.length() && text.charAt(i) == ':' && text.charAt(i + 1) != ':') {
                        i++;
                        if (text.charAt(i) == '*') i++;
                        else while (i < text.length() && (isStart(text.charAt(i)) || Character.isDigit(text.charAt(i)) || text.charAt(i) == '-' || text.charAt(i) == '.')) i++;
                    }
                } else if (i + 1 < text.length() && Arrays.asList("//", "..", "::", "<=", ">=", "!=").contains(text.substring(i, i + 2))) {
                    i += 2;
                } else if ("/.@()[],|+-=<>*$".indexOf(c) >= 0) {
                    i++;
                } else {
                    throw wrong("unexpected '" + c + "'");
                }
                tokens.add(text.substring(start, i));
            }
            if (tokens.isEmpty()) throw wrong("Empty expression!");
        }

        private boolean isStart(char c) { return Character.isLetter(c) || c == '_'; }
        private XPathExpressionException wrong(String why) { return new XPathExpressionException(why + " in " + text); }
        private String peek(int ahead) { return at + ahead < tokens.size() ? tokens.get(at + ahead) : ""; }

        private boolean takes(String token) {
            if (!peek(0).equals(token)) return false;
            at++;
            return true;
        }

        private void wants(String token) throws XPathExpressionException { if (!takes(token)) throw wrong("expected '" + token + "' and found '" + peek(0) + "'"); }

        Part or() throws XPathExpressionException {
            Part left = and();
            while (takes("or")) {
                Part a = left, b = and();
                left = place -> truth(a.of(place)) || truth(b.of(place));
            }
            return left;
        }

        private Part and() throws XPathExpressionException {
            Part left = compared(0);
            while (takes("and")) {
                Part a = left, b = compared(0);
                left = place -> truth(a.of(place)) && truth(b.of(place));
            }
            return left;
        }

        private Part compared(int level) throws XPathExpressionException {
            Part left = level == 0 ? compared(1) : sum();
            while (Arrays.asList(level == 0 ? new String[] {"=", "!="} : new String[] {"<", "<=", ">", ">="}).contains(peek(0))) {
                String how = tokens.get(at++);
                Part a = left, b = level == 0 ? compared(1) : sum();
                left = place -> compare(how, a.of(place), b.of(place));
            }
            return left;
        }

        private Part sum() throws XPathExpressionException {
            Part left = product();
            while (peek(0).equals("+") || peek(0).equals("-")) {
                int sign = tokens.get(at++).equals("+") ? 1 : -1;
                Part a = left, b = product();
                left = place -> number(a.of(place)) + sign * number(b.of(place));
            }
            return left;
        }

        private Part product() throws XPathExpressionException {
            Part left = negative();
            while (peek(0).equals("*") || peek(0).equals("div") || peek(0).equals("mod")) {
                String how = tokens.get(at++);
                Part a = left, b = negative();
                left = place -> {
                    double x = number(a.of(place)), y = number(b.of(place));
                    return how.equals("*") ? x * y : how.equals("div") ? x / y : x % y;
                };
            }
            return left;
        }

        private Part negative() throws XPathExpressionException {
            if (!takes("-")) return union();
            Part of = negative();
            return place -> -number(of.of(place));
        }

        private Nodes nodes(Object value) throws XPathExpressionException {
            if (value instanceof Nodes) return (Nodes) value;
            throw wrong("nodes are needed");
        }

        private Part union() throws XPathExpressionException {
            Part left = path();
            while (takes("|")) {
                Part a = left, b = path();
                left = place -> {
                    LinkedHashSet<Node> all = new LinkedHashSet<>(nodes(a.of(place)).all);
                    all.addAll(nodes(b.of(place)).all);
                    return new Nodes(sorted(new ArrayList<>(all)));
                };
            }
            return left;
        }

        private boolean isStep() {
            String next = peek(0);
            return next.equals(".") || next.equals("..") || next.equals("@") || next.equals("*") || !next.isEmpty() && isStart(next.charAt(0));
        }

        private Part path() throws XPathExpressionException {
            String next = peek(0);
            char first = next.isEmpty() ? 0 : next.charAt(0);
            boolean call = first != 0 && isStart(first) && peek(1).equals("(") && !Arrays.asList("node", "text", "comment", "processing-instruction").contains(next);
            if (first != '$' && first != '(' && first != '"' && first != '\'' && !(first >= '0' && first <= '9') && !(first == '.' && next.length() > 1 && !next.equals("..")) && !call) {
                boolean root = false;
                ArrayList<Step> steps = new ArrayList<>();
                if (takes("/")) {
                    root = true;
                    if (isStep()) steps.add(step());
                } else if (next.equals("//")) {
                    root = true;
                } else {
                    steps.add(step());
                }
                more(steps);
                boolean fromRoot = root;
                return place -> {
                    Node node = place.node;
                    if (fromRoot && !(node instanceof Document)) node = node.getOwnerDocument() == null ? node : node.getOwnerDocument();
                    return walk(new ArrayList<>(Collections.singletonList(node)), steps);
                };
            }
            Part from = primary();
            ArrayList<Part> wants = wants();
            ArrayList<Step> steps = new ArrayList<>();
            if (peek(0).equals("/") || peek(0).equals("//")) more(steps);
            if (wants.isEmpty() && steps.isEmpty()) return from;
            return place -> walk(only(nodes(from.of(place)).all, wants), steps);
        }

        private void more(ArrayList<Step> steps) throws XPathExpressionException {
            while (peek(0).equals("/") || peek(0).equals("//")) {
                boolean deep = tokens.get(at++).equals("//");
                Step next = step();
                if (deep && next.axis.equals("child") && next.wants.isEmpty()) {
                    next.axis = "descendant";
                } else if (deep) {
                    Step all = new Step();
                    all.axis = "descendant-or-self";
                    all.kind = "node";
                    steps.add(all);
                }
                steps.add(next);
            }
        }

        private ArrayList<Part> wants() throws XPathExpressionException {
            ArrayList<Part> out = new ArrayList<>();
            while (takes("[")) {
                out.add(or());
                wants("]");
            }
            return out;
        }

        private Step step() throws XPathExpressionException {
            Step step = new Step();
            if (takes(".") || takes("..")) {
                step.axis = tokens.get(at - 1).equals(".") ? "self" : "parent";
                step.kind = "node";
                return step;
            }
            if (takes("@")) {
                step.axis = "attribute";
            } else if (peek(1).equals("::")) {
                step.axis = tokens.get(at);
                at += 2;
                if (!Arrays.asList("child", "descendant", "descendant-or-self", "self", "parent", "ancestor", "ancestor-or-self", "following", "following-sibling", "preceding", "preceding-sibling", "attribute").contains(step.axis)) throw wrong("the axis " + step.axis + " is not supported");
            }
            if (!isStep() || peek(0).startsWith(".") || peek(0).equals("@")) throw wrong("A location step was expected following the '/' or '//' token.");
            String name = tokens.get(at++);
            if (takes("(")) {
                step.kind = name;
                if (!Arrays.asList("node", "text", "comment", "processing-instruction").contains(name)) throw wrong("unknown kind of node " + name);
                if (name.startsWith("p") && !peek(0).equals(")")) step.target = literal(tokens.get(at++));
                wants(")");
            } else {
                int colon = name.indexOf(':');
                step.name = name.substring(colon + 1);
                if (colon >= 0) step.space = space(name.substring(0, colon));
            }
            step.wants.addAll(wants());
            return step;
        }

        private String space(String prefix) throws XPathExpressionException {
            String found = prefix.equals("xml") ? javax.xml.XMLConstants.XML_NS_URI : spaces == null ? null : spaces.getNamespaceURI(prefix);
            if (found == null || found.isEmpty()) throw wrong("Prefix must resolve to a namespace: " + prefix);
            return found;
        }

        private String literal(String token) { return token.substring(1, token.length() - 1); }

        private Part primary() throws XPathExpressionException {
            String token = tokens.get(at++);
            char first = token.charAt(0);
            if (first == '(') {
                Part inner = or();
                wants(")");
                return inner;
            }
            if (first == '"' || first == '\'') {
                String value = literal(token);
                return place -> value;
            }
            if (first == '$') {
                QName name = name(tokens.get(at++));
                XPathVariableResolver from = variables;
                return place -> {
                    Object found = from == null ? null : from.resolveVariable(name);
                    if (found == null) throw wrong("the variable " + name + " is not known");
                    return value(found);
                };
            }
            if (!isStart(first)) {
                try {
                    Double value = Double.valueOf(token);
                    return place -> value;
                } catch (NumberFormatException e) {
                    throw wrong("bad number " + token);
                }
            }
            wants("(");
            ArrayList<Part> given = new ArrayList<>();
            while (!peek(0).equals(")")) {
                if (!given.isEmpty()) wants(",");
                given.add(or());
            }
            at++;
            return call(token, given.toArray(new Part[0]));
        }

        private QName name(String text) throws XPathExpressionException {
            int colon = text.indexOf(':');
            return colon < 0 ? new QName(text) : new QName(space(text.substring(0, colon)), text.substring(colon + 1), text.substring(0, colon));
        }

        /** What a function of the app gives, as one of our values. */
        private Object value(Object found) {
            if (found instanceof Number) return ((Number) found).doubleValue();
            if (found instanceof Node) return new Nodes(new ArrayList<>(Collections.singletonList((Node) found)));
            if (!(found instanceof NodeList) || found instanceof Nodes) return found;
            ArrayList<Node> all = new ArrayList<>();
            for (int i = 0; i < ((NodeList) found).getLength(); i++) all.add(((NodeList) found).item(i));
            return new Nodes(all);
        }

        private Node first(Part[] given, Place place) throws XPathExpressionException {
            if (given.length == 0) return place.node;
            ArrayList<Node> all = nodes(given[0].of(place)).all;
            return all.isEmpty() ? null : all.get(0);
        }

        private Part call(String name, Part[] a) throws XPathExpressionException {
            String counts = " last:0 position:0 count:1 id:1 local-name:01 namespace-uri:01 name:01 string:01 concat:+ starts-with:2 contains:2 substring-before:2 substring-after:2 substring:23 "
                + "string-length:01 normalize-space:01 translate:3 boolean:1 not:1 true:0 false:0 lang:1 number:01 sum:1 floor:1 ceiling:1 round:1 ";
            int known = counts.indexOf(" " + name + ":");
            if (known < 0) {
                QName full = name(name);
                XPathFunction found = functions == null ? null : functions.resolveFunction(full, a.length);
                if (found == null) throw wrong("Could not find function: " + name);
                return place -> {
                    ArrayList<Object> values = new ArrayList<>();
                    for (Part one : a) values.add(one.of(place));
                    return value(found.evaluate(values));
                };
            }
            String count = counts.substring(known + name.length() + 2, counts.indexOf(' ', known + 1));
            if (count.equals("+") ? a.length < 2 : count.indexOf('0' + a.length) < 0) throw wrong(name + "() does not take " + a.length + " arguments");
            switch (name) {
                case "last": return place -> (double) place.count;
                case "position": return place -> (double) place.at;
                case "count": return place -> (double) nodes(a[0].of(place)).all.size();
                case "id": return place -> {
                    Object value = a[0].of(place);
                    StringBuilder ids = new StringBuilder();
                    if (value instanceof Nodes) for (Node one : ((Nodes) value).all) ids.append(text(one)).append(' ');
                    else ids.append(text(value));
                    LinkedHashSet<Node> all = new LinkedHashSet<>();
                    Document doc = place.node instanceof Document ? (Document) place.node : place.node.getOwnerDocument();
                    for (String id : ids.toString().trim().split("\\s+")) if (doc.getElementById(id) != null) all.add(doc.getElementById(id));
                    return new Nodes(sorted(new ArrayList<>(all)));
                };
                case "local-name": return place -> {
                    Node node = first(a, place);
                    int type = node == null ? 0 : node.getNodeType();
                    if (type == Node.PROCESSING_INSTRUCTION_NODE) return node.getNodeName();
                    return type != Node.ELEMENT_NODE && type != Node.ATTRIBUTE_NODE ? "" : node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
                };
                case "namespace-uri": return place -> {
                    Node node = first(a, place);
                    return node == null ? "" : none(node.getNamespaceURI());
                };
                case "name": return place -> {
                    Node node = first(a, place);
                    return node == null || node.getNodeName().startsWith("#") ? "" : node.getNodeName();
                };
                case "string": return place -> a.length == 0 ? text(place.node) : text(a[0].of(place));
                case "concat": return place -> {
                    StringBuilder out = new StringBuilder();
                    for (Part one : a) out.append(text(one.of(place)));
                    return out.toString();
                };
                case "starts-with": return place -> text(a[0].of(place)).startsWith(text(a[1].of(place)));
                case "contains": return place -> text(a[0].of(place)).contains(text(a[1].of(place)));
                case "substring-before": return place -> {
                    String in = text(a[0].of(place));
                    int i = in.indexOf(text(a[1].of(place)));
                    return i < 0 ? "" : in.substring(0, i);
                };
                case "substring-after": return place -> {
                    String in = text(a[0].of(place)), what = text(a[1].of(place));
                    int i = in.indexOf(what);
                    return i < 0 ? "" : in.substring(i + what.length());
                };
                case "substring": return place -> {
                    String in = text(a[0].of(place));
                    double from = Math.floor(number(a[1].of(place)) + 0.5), to = a.length < 3 ? Double.POSITIVE_INFINITY : from + Math.floor(number(a[2].of(place)) + 0.5);
                    StringBuilder out = new StringBuilder();
                    for (int i = 0; i < in.length(); i++) if (i + 1 >= from && i + 1 < to) out.append(in.charAt(i));
                    return out.toString();
                };
                case "string-length": return place -> (double) (a.length == 0 ? text(place.node) : text(a[0].of(place))).length();
                case "normalize-space": return place -> (a.length == 0 ? text(place.node) : text(a[0].of(place))).trim().replaceAll("[ \t\r\n]+", " ");
                case "translate": return place -> {
                    String in = text(a[0].of(place)), from = text(a[1].of(place)), to = text(a[2].of(place));
                    StringBuilder out = new StringBuilder();
                    for (char c : in.toCharArray()) {
                        int i = from.indexOf(c);
                        if (i < 0) out.append(c);
                        else if (i < to.length()) out.append(to.charAt(i));
                    }
                    return out.toString();
                };
                case "boolean": return place -> truth(a[0].of(place));
                case "not": return place -> !truth(a[0].of(place));
                case "true": return place -> true;
                case "false": return place -> false;
                case "lang": return place -> {
                    String want = text(a[0].of(place)).toLowerCase(java.util.Locale.ROOT);
                    for (Node one = place.node; one != null; one = up(one)) {
                        Node said = one.getAttributes() == null ? null : one.getAttributes().getNamedItem("xml:lang");
                        if (said == null) continue;
                        String has = said.getNodeValue().toLowerCase(java.util.Locale.ROOT);
                        return has.equals(want) || has.startsWith(want + "-");
                    }
                    return false;
                };
                case "number": return place -> a.length == 0 ? number(text(place.node)) : number(a[0].of(place));
                case "sum": return place -> {
                    double sum = 0;
                    for (Node one : nodes(a[0].of(place)).all) sum += number(text(one));
                    return sum;
                };
                case "floor": return place -> Math.floor(number(a[0].of(place)));
                case "ceiling": return place -> Math.ceil(number(a[0].of(place)));
                default: return place -> Math.floor(number(a[0].of(place)) + 0.5);
            }
        }
    }
}
