// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.namespace;

public class QName implements java.io.Serializable {
    private final String space, name, prefix;

    public QName(String name) {
        this("", name, "");
    }

    public QName(String space, String name) {
        this(space, name, "");
    }

    public QName(String space, String name, String prefix) {
        if (name == null) throw new IllegalArgumentException("local part cannot be \"null\" when creating a QName");
        if (prefix == null) throw new IllegalArgumentException("prefix cannot be \"null\" when creating a QName");
        this.space = space == null ? "" : space;
        this.name = name;
        this.prefix = prefix;
    }

    public String getNamespaceURI() { return space; }
    public String getLocalPart() { return name; }
    public String getPrefix() { return prefix; }
    public final boolean equals(Object other) { return other instanceof QName && ((QName) other).name.equals(name) && ((QName) other).space.equals(space); }
    public final int hashCode() { return space.hashCode() ^ name.hashCode(); }
    public String toString() { return space.isEmpty() ? name : "{" + space + "}" + name; }

    public static QName valueOf(String text) {
        if (text == null) throw new IllegalArgumentException("cannot create QName from \"null\" or \"\" String");
        if (!text.startsWith("{")) return new QName(text);
        int end = text.indexOf('}');
        if (end < 0 || end == 1) throw new IllegalArgumentException("cannot create QName from \"" + text + "\"");
        return new QName(text.substring(1, end), text.substring(end + 1));
    }
}
