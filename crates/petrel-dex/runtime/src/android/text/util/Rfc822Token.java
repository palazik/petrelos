// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.util;

import java.util.Objects;

/** One address of a mail: a name, the address itself, and a comment. */
public class Rfc822Token {
    private String name, address, comment;

    public Rfc822Token(String name, String address, String comment) {
        this.name = name;
        this.address = address;
        this.comment = comment;
    }

    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getComment() { return comment; }
    public void setName(String name) { this.name = name; }
    public void setAddress(String address) { this.address = address; }
    public void setComment(String comment) { this.comment = comment; }

    public String toString() {
        StringBuilder out = new StringBuilder();
        if (name != null && !name.isEmpty()) out.append(quoteNameIfNecessary(name)).append(' ');
        if (comment != null && !comment.isEmpty()) out.append('(').append(quoteComment(comment)).append(") ");
        if (address != null && !address.isEmpty()) out.append('<').append(address).append('>');
        return out.toString();
    }

    public static String quoteNameIfNecessary(String name) {
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c == ' ' || c >= '0' && c <= '9')) return '"' + quoteName(name) + '"';
        }
        return name;
    }

    private static String quote(String text, String signs) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (signs.indexOf(text.charAt(i)) >= 0) out.append('\\');
            out.append(text.charAt(i));
        }
        return out.toString();
    }

    public static String quoteName(String name) { return quote(name, "\\\""); }
    public static String quoteComment(String comment) { return quote(comment, "()\\"); }
    public int hashCode() { return Objects.hash(name, address, comment); }

    public boolean equals(Object other) {
        if (!(other instanceof Rfc822Token)) return false;
        Rfc822Token o = (Rfc822Token) other;
        return Objects.equals(name, o.name) && Objects.equals(address, o.address) && Objects.equals(comment, o.comment);
    }
}
