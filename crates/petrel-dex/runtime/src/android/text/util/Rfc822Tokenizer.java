// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.util;

import android.widget.MultiAutoCompleteTextView;
import java.util.ArrayList;
import java.util.Collection;

/** Takes a list of mail addresses apart. */
public class Rfc822Tokenizer implements MultiAutoCompleteTextView.Tokenizer {
    public static void tokenize(CharSequence text, Collection<Rfc822Token> out) {
        StringBuilder name = new StringBuilder(), address = new StringBuilder(), comment = new StringBuilder();
        int i = 0, n = text.length();
        while (i <= n) {
            char c = i < n ? text.charAt(i) : ',';
            if (c == ',' || c == ';') {
                // With no brackets the name was the address.
                String called = name.toString().trim(), to = address.toString().trim();
                if (to.isEmpty() && !called.isEmpty()) {
                    to = called.replace(" ", "");
                    called = "";
                }
                if (!to.isEmpty()) out.add(new Rfc822Token(called.isEmpty() ? null : called, to, comment.length() == 0 ? null : comment.toString()));
                name.setLength(0);
                address.setLength(0);
                comment.setLength(0);
                i++;
            } else if (c == '"') {
                for (i++; i < n && text.charAt(i) != '"'; i++) {
                    if (text.charAt(i) == '\\' && i + 1 < n) i++;
                    name.append(text.charAt(i));
                }
                i++;
            } else if (c == '(') {
                int level = 1;
                for (i++; i < n && level > 0; i++) {
                    c = text.charAt(i);
                    if (c == '(') level++;
                    if (c == ')' && --level == 0) continue;
                    if (c == '\\' && i + 1 < n) c = text.charAt(++i);
                    comment.append(c);
                }
            } else if (c == '<') {
                for (i++; i < n && text.charAt(i) != '>'; i++) address.append(text.charAt(i));
                i++;
            } else {
                if (c > ' ' || name.length() > 0 && name.charAt(name.length() - 1) != ' ') name.append(c < ' ' ? ' ' : c);
                i++;
            }
        }
    }

    public static Rfc822Token[] tokenize(CharSequence text) {
        ArrayList<Rfc822Token> out = new ArrayList<>();
        tokenize(text, out);
        return out.toArray(new Rfc822Token[0]);
    }

    public int findTokenStart(CharSequence text, int cursor) {
        int best = 0, i = 0;
        while (i < cursor) {
            i = findTokenEnd(text, i);
            if (i >= cursor) break;
            i++;
            while (i < cursor && text.charAt(i) == ' ') i++;
            if (i < cursor) best = i;
        }
        return best;
    }

    public int findTokenEnd(CharSequence text, int cursor) {
        int n = text.length(), level = 0;
        boolean quoted = false, inside = false;
        for (int i = cursor; i < n; i++) {
            char c = text.charAt(i);
            if (c == '\\' && (quoted || level > 0)) i++;
            else if (quoted) quoted = c != '"';
            else if (c == '(') level++;
            else if (level > 0) level -= c == ')' ? 1 : 0;
            else if (inside) inside = c != '>';
            else if (c == '"') quoted = true;
            else if (c == '<') inside = true;
            else if (c == ',' || c == ';') return i;
        }
        return n;
    }

    public CharSequence terminateToken(CharSequence text) { return text + ", "; }
}
