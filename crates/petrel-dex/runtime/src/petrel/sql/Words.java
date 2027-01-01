// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.ArrayList;

/** The words of a text, for MATCH. */
final class Words {
    private Words() {}

    static ArrayList<String> cut(String text) {
        ArrayList<String> out = new ArrayList<>();
        int from = -1;
        for (int i = 0; i <= text.length(); i++) {
            boolean in = i < text.length() && Character.isLetterOrDigit(text.charAt(i));
            if (in && from < 0) from = i;
            if (in || from < 0) continue;
            out.add(text.substring(from, i).toLowerCase(java.util.Locale.ROOT));
            from = -1;
        }
        return out;
    }

    private static final class Part {
        ArrayList<String> words;
        boolean start, not, or;
        String column;
    }

    private static ArrayList<Part> parts(String wanted) {
        ArrayList<Part> out = new ArrayList<>();
        boolean not = false, or = false;
        int at = 0, n = wanted.length();
        while (at < n) {
            char sign = wanted.charAt(at);
            if (sign <= ' ' || sign == '(' || sign == ')') {
                at++;
                continue;
            }
            if (sign == '-') {
                not = true;
                at++;
                continue;
            }
            Part part = new Part();
            int colon = at;
            while (colon < n && (Character.isLetterOrDigit(wanted.charAt(colon)) || wanted.charAt(colon) == '_')) colon++;
            if (colon > at && colon < n && wanted.charAt(colon) == ':') {
                part.column = wanted.substring(at, colon);
                at = colon + 1;
                if (at == n) break;
            }
            int from = at;
            if (wanted.charAt(at) == '"') {
                at = wanted.indexOf('"', from + 1);
                if (at < 0) at = n;
                part.words = cut(wanted.substring(from + 1, at));
                if (at < n) at++;
            } else {
                while (at < n && wanted.charAt(at) > ' ' && "\"()".indexOf(wanted.charAt(at)) < 0) at++;
                String word = wanted.substring(from, at);
                if (word.equals("AND")) continue;
                if (word.equals("OR")) {
                    or = true;
                    continue;
                }
                if (word.equals("NOT")) {
                    not = true;
                    continue;
                }
                part.words = cut(word);
                part.start = word.endsWith("*");
            }
            if (at < n && wanted.charAt(at) == '*') {
                part.start = true;
                at++;
            }
            part.not = not;
            part.or = or;
            not = or = false;
            if (!part.words.isEmpty()) out.add(part);
        }
        return out;
    }

    private static boolean has(ArrayList<String> text, Part part) {
        int count = part.words.size();
        for (int i = 0; i + count <= text.size(); i++) {
            int j = 0;
            while (j < count && (part.start && j == count - 1 ? text.get(i + j).startsWith(part.words.get(j)) : text.get(i + j).equals(part.words.get(j)))) j++;
            if (j == count) return true;
        }
        return false;
    }

    static boolean fit(String wanted, Object[] row, int column, Object key, Env env) {
        Object[] known = env.kept == null ? null : (Object[]) env.kept.get(key);
        if (known == null || !known[0].equals(wanted)) Expr.keep(env, key, known = new Object[] {wanted, parts(wanted)});
        ArrayList<Part> parts = (ArrayList<Part>) known[1];
        if (parts.isEmpty()) return false;
        ArrayList<String>[] texts = new ArrayList[row.length];
        boolean out = true;
        for (Part part : parts) {
            boolean found = false;
            for (int i = 0; i < row.length && !found; i++) {
                if (column >= 0 && i != column || row[i] == null) continue;
                if (texts[i] == null) texts[i] = cut(Values.text(row[i]));
                found = has(texts[i], part);
            }
            if (part.or) out |= found;
            else out &= found != part.not;
        }
        return out;
    }
}
