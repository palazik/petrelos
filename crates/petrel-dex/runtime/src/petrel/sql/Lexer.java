// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.util.ArrayList;

/** Cuts a statement into words. */
final class Lexer {
    static final int END = 0, NAME = 1, QUOTED = 2, TEXT = 3, NUMBER = 4, BLOB = 5, SIGN = 6, BIND = 7;

    static final class Token {
        int kind, from, to;
        String text;
        Object value;
    }

    static ArrayList<Token> cut(String sql) {
        ArrayList<Token> out = new ArrayList<>();
        int at = 0, n = sql.length();
        while (true) {
            while (at < n) {
                char c = sql.charAt(at);
                if (c <= ' ' || c == '\ufeff') {
                    at++;
                } else if (c == '-' && at + 1 < n && sql.charAt(at + 1) == '-') {
                    while (at < n && sql.charAt(at) != '\n') at++;
                } else if (c == '/' && at + 1 < n && sql.charAt(at + 1) == '*') {
                    int end = sql.indexOf("*/", at + 2);
                    at = end < 0 ? n : end + 2;
                } else {
                    break;
                }
            }
            Token token = new Token();
            token.from = at;
            out.add(token);
            if (at >= n) {
                token.to = at;
                token.text = "";
                return out;
            }
            at = read(sql, at, token);
            token.to = at;
        }
    }

    private static boolean letter(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_' || c > 127; }
    private static boolean digit(char c) { return c >= '0' && c <= '9'; }

    private static int read(String sql, int at, Token out) {
        int n = sql.length(), from = at;
        char c = sql.charAt(at), next = at + 1 < n ? sql.charAt(at + 1) : 0;
        if ((c == 'x' || c == 'X') && next == '\'') {
            int end = sql.indexOf('\'', at + 2);
            if (end < 0 || (end - at) % 2 != 0) throw new SQLiteException("unrecognized token: \"" + sql.substring(at) + "\" (code 1 SQLITE_ERROR)");
            byte[] bytes = new byte[(end - at - 2) / 2];
            for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) Integer.parseInt(sql.substring(at + 2 + 2 * i, at + 4 + 2 * i), 16);
            out.kind = BLOB;
            out.value = bytes;
            out.text = sql.substring(from, end + 1);
            return end + 1;
        }
        if (letter(c)) {
            while (at < n && (letter(sql.charAt(at)) || digit(sql.charAt(at)) || sql.charAt(at) == '$')) at++;
            out.kind = NAME;
            out.text = sql.substring(from, at);
            return at;
        }
        if (digit(c) || c == '.' && digit(next)) {
            out.kind = NUMBER;
            if (c == '0' && (next == 'x' || next == 'X')) {
                at += 2;
                while (at < n && Character.digit(sql.charAt(at), 16) >= 0) at++;
                out.value = new java.math.BigInteger(sql.substring(from + 2, at), 16).longValue();
            } else {
                while (at < n && (digit(sql.charAt(at)) || sql.charAt(at) == '.')) at++;
                if (at + 1 < n && (sql.charAt(at) | 32) == 'e' && (digit(sql.charAt(at + 1)) || at + 2 < n && digit(sql.charAt(at + 2)))) {
                    at += 2;
                    while (at < n && digit(sql.charAt(at))) at++;
                }
                out.value = Values.number(sql.substring(from, at));
            }
            out.text = sql.substring(from, at);
            return at;
        }
        if (c == '\'' || c == '"' || c == '`' || c == '[') {
            char end = c == '[' ? ']' : c;
            StringBuilder text = new StringBuilder();
            for (at++; ; at++) {
                if (at >= n) throw new SQLiteException("unrecognized token: \"" + sql.substring(from) + "\" (code 1 SQLITE_ERROR)");
                char one = sql.charAt(at);
                if (one == end) {
                    if (end == ']' || at + 1 >= n || sql.charAt(at + 1) != end) break;
                    at++;
                }
                text.append(one);
            }
            out.kind = c == '\'' ? TEXT : QUOTED;
            out.text = text.toString();
            return at + 1;
        }
        if (c == '?' || c == ':' || c == '@' || c == '$') {
            at++;
            while (at < n && (letter(sql.charAt(at)) || digit(sql.charAt(at)))) at++;
            out.kind = BIND;
            out.text = sql.substring(from, at);
            return at;
        }
        out.kind = SIGN;
        String two = at + 1 < n ? sql.substring(at, at + 2) : "";
        boolean pair = two.equals("||") || two.equals("<=") || two.equals(">=") || two.equals("<>") || two.equals("!=") || two.equals("==") || two.equals("<<") || two.equals(">>") || two.equals("->");
        out.text = pair ? two : String.valueOf(c);
        return at + out.text.length();
    }
}
