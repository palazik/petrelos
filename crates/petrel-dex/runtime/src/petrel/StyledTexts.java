// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.graphics.Typeface;
import android.text.SpannedString;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.*;
import java.util.HashMap;

/**
 * Texts of `strings.xml` that have tags in them. The machine gives only the plain text, and its number in the
 * table. So the tags are read here from the table itself, once, when the first text with a number is asked for.
 */
public final class StyledTexts {
    private static boolean read;
    /** Where the tags of each text start in `tags`, which has name, first and last letter of each of them. */
    private static int[] starts = {}, tags = {};
    private static final HashMap<Integer, String> NAMES = new HashMap<>();
    private static byte[] table;

    private StyledTexts() {}

    private static int word(int at) { return table[at] & 255 | (table[at + 1] & 255) << 8; }
    private static int number(int at) { return word(at) | word(at + 2) << 16; }

    private static void read() {
        read = true;
        table = Host.packed("resources.arsc");
        if (table == null) return;
        try {
            int pool = word(2), count = number(pool + 12);
            int first = pool + number(pool + 24), size = (pool + number(pool + 4) - first) / 4;
            if (count <= 0 || size <= 0) return;
            int offsets = pool + word(pool + 2) + 4 * number(pool + 8);
            int[] starts = new int[count], tags = new int[size];
            for (int i = 0; i < count; i++) starts[i] = number(offsets + 4 * i) / 4;
            for (int i = 0; i < size; i++) {
                int value = tags[i] = number(first + 4 * i);
                if (value == -1) continue;
                if (!NAMES.containsKey(value)) NAMES.put(value, text(pool, value));
                if (i + 2 < size) {
                    tags[i + 1] = number(first + 4 * i + 4);
                    tags[i + 2] = number(first + 4 * i + 8);
                }
                i += 2;
            }
            StyledTexts.starts = starts;
            StyledTexts.tags = tags;
        } catch (IndexOutOfBoundsException broken) {
            // Then the texts are plain.
        } finally {
            table = null;
        }
    }

    private static String text(int pool, int index) {
        int at = pool + number(pool + 20) + number(pool + word(pool + 2) + 4 * index);
        if ((number(pool + 16) & 256) != 0) {
            at += (table[at] & 128) != 0 ? 2 : 1;
            int length = table[at] & 255;
            if (length >= 128) length = (length & 127) << 8 | table[++at] & 255;
            return new String(table, at + 1, length, java.nio.charset.StandardCharsets.UTF_8);
        }
        int length = word(at);
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= length; i++) out.append((char) word(at + 2 * i));
        return out.toString();
    }

    /** The text with this number in the table, with its tags. */
    public static CharSequence of(int index, String plain) {
        if (!read) read();
        if (index < 0 || index >= starts.length || plain == null) return plain;
        int at = starts[index];
        if (at < 0 || at >= tags.length || tags[at] == -1) return plain;
        SpannableString out = new SpannableString(plain);
        for (; at + 2 < tags.length && tags[at] != -1; at += 3) {
            int from = Math.max(0, Math.min(tags[at + 1], plain.length())), to = Math.min(tags[at + 2] + 1, plain.length());
            Object look = look(NAMES.get(tags[at]), plain, from, to);
            if (look == null || to < from) continue;
            boolean paragraph = look instanceof ParagraphStyle;
            if (paragraph) {
                while (from > 0 && plain.charAt(from - 1) != '\n') from--;
                while (to < plain.length() && to > 0 && plain.charAt(to - 1) != '\n') to++;
            }
            out.setSpan(look, from, to, paragraph ? Spanned.SPAN_PARAGRAPH : Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return new SpannedString(out);
    }

    private static String value(String tag, String name) {
        for (String part : tag.split(";")) if (part.startsWith(name + "=")) return part.substring(name.length() + 1);
        return null;
    }

    private static int color(String text) {
        if (!text.startsWith("@")) return android.graphics.Color.parseColor(text);
        String name = text.substring(1);
        int id = Host.resourceId("color/" + name.substring(name.indexOf('/') + 1));
        return id == 0 ? 0xff000000 : android.content.res.Resources.getSystem().getColor(id);
    }

    private static Object look(String tag, String plain, int from, int to) {
        if (tag == null) return null;
        switch (tag) {
            case "b": return new StyleSpan(Typeface.BOLD);
            case "i": return new StyleSpan(Typeface.ITALIC);
            case "u": return new UnderlineSpan();
            case "tt": return new TypefaceSpan("monospace");
            case "big": return new RelativeSizeSpan(1.25f);
            case "small": return new RelativeSizeSpan(0.8f);
            case "sub": return new SubscriptSpan();
            case "sup": return new SuperscriptSpan();
            case "strike": case "s": return new StrikethroughSpan();
            case "li": return new BulletSpan(10);
            case "marquee": return android.text.TextUtils.TruncateAt.MARQUEE;
        }
        try {
            if (tag.startsWith("a;")) {
                String link = value(tag, "href");
                return link == null ? null : new URLSpan(link);
            }
            if (tag.startsWith("annotation;")) {
                String[] parts = tag.substring(11).split(";")[0].split("=", 2);
                return parts.length == 2 ? new android.text.Annotation(parts[0], parts[1]) : null;
            }
            if (tag.startsWith("font;")) {
                String found = value(tag, "height");
                if (found != null) return new AbsoluteSizeSpan(Integer.parseInt(found), true);
                found = value(tag, "size");
                if (found != null) return new AbsoluteSizeSpan(Integer.parseInt(found), true);
                found = value(tag, "fgcolor");
                if (found == null) found = value(tag, "color");
                if (found != null) return new ForegroundColorSpan(color(found));
                found = value(tag, "bgcolor");
                if (found != null) return new BackgroundColorSpan(color(found));
                found = value(tag, "face");
                return found == null ? null : new TypefaceSpan(found);
            }
        } catch (IllegalArgumentException unknown) {
            // A colour or a size that cannot be read changes nothing.
        }
        return null;
    }
}
