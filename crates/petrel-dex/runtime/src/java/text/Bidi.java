// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Arrays;

/** How a text is written in which both directions come up, as Unicode says it in its annex 9. */
public final class Bidi {
    public static final int DIRECTION_LEFT_TO_RIGHT = 0, DIRECTION_RIGHT_TO_LEFT = 1, DIRECTION_DEFAULT_LEFT_TO_RIGHT = -2, DIRECTION_DEFAULT_RIGHT_TO_LEFT = -1;

    private static final byte L = Character.DIRECTIONALITY_LEFT_TO_RIGHT, R = Character.DIRECTIONALITY_RIGHT_TO_LEFT, AL = Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
        EN = Character.DIRECTIONALITY_EUROPEAN_NUMBER, ES = Character.DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR, ET = Character.DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR,
        AN = Character.DIRECTIONALITY_ARABIC_NUMBER, CS = Character.DIRECTIONALITY_COMMON_NUMBER_SEPARATOR, NSM = Character.DIRECTIONALITY_NONSPACING_MARK,
        BN = Character.DIRECTIONALITY_BOUNDARY_NEUTRAL, B = Character.DIRECTIONALITY_PARAGRAPH_SEPARATOR, SEG = Character.DIRECTIONALITY_SEGMENT_SEPARATOR,
        WS = Character.DIRECTIONALITY_WHITESPACE, ON = Character.DIRECTIONALITY_OTHER_NEUTRALS, LRE = Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
        LRO = Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE, RLE = Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING, RLO = Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE,
        PDF = Character.DIRECTIONALITY_POP_DIRECTIONAL_FORMAT, LRI = Character.DIRECTIONALITY_LEFT_TO_RIGHT_ISOLATE, RLI = Character.DIRECTIONALITY_RIGHT_TO_LEFT_ISOLATE,
        FSI = Character.DIRECTIONALITY_FIRST_STRONG_ISOLATE, PDI = Character.DIRECTIONALITY_POP_DIRECTIONAL_ISOLATE;
    private static final int DEEPEST = 125;
    /** Brackets that belong together, the one that opens first. */
    private static final String BRACKETS = "()[]{}\u0f3a\u0f3b\u0f3c\u0f3d\u169b\u169c\u2045\u2046\u207d\u207e\u208d\u208e\u2308\u2309\u230a\u230b\u2329\u232a\u2768\u2769\u276a\u276b\u276c\u276d"
        + "\u276e\u276f\u2770\u2771\u2772\u2773\u2774\u2775\u27c5\u27c6\u27e6\u27e7\u27e8\u27e9\u27ea\u27eb\u27ec\u27ed\u27ee\u27ef\u2983\u2984\u2985\u2986\u2987\u2988\u2989\u298a\u298b\u298c\u298d\u2990"
        + "\u298f\u298e\u2991\u2992\u2993\u2994\u2995\u2996\u2997\u2998\u29d8\u29d9\u29da\u29db\u29fc\u29fd\u2e22\u2e23\u2e24\u2e25\u2e26\u2e27\u2e28\u2e29\u2e55\u2e56\u2e57\u2e58\u2e59\u2e5a\u2e5b\u2e5c"
        + "\u3008\u3009\u300a\u300b\u300c\u300d\u300e\u300f\u3010\u3011\u3014\u3015\u3016\u3017\u3018\u3019\u301a\u301b\ufe59\ufe5a\ufe5b\ufe5c\ufe5d\ufe5e\uff08\uff09\uff3b\uff3d\uff5b\uff5d\uff5f\uff60\uff62\uff63";

    private final byte[] kinds, levels;
    private int base;
    /** Whether anything in it goes to the left, and whether anything goes to the right. */
    private boolean leftward, rightward, number, neutral;
    private int[] runs;

    public Bidi(String text, int flags) {
        this(text.toCharArray(), 0, null, 0, text.length(), flags);
    }

    public Bidi(AttributedCharacterIterator text) {
        this(letters(text), 0, null, 0, text.getEndIndex() - text.getBeginIndex(), DIRECTION_DEFAULT_LEFT_TO_RIGHT);
    }

    private static char[] letters(AttributedCharacterIterator text) {
        char[] out = new char[text.getEndIndex() - text.getBeginIndex()];
        char c = text.first();
        for (int i = 0; i < out.length; i++, c = text.next()) out[i] = c;
        return out;
    }

    public Bidi(char[] text, int start, byte[] embeddings, int embeddingStart, int count, int flags) {
        if (text == null) throw new IllegalArgumentException("Text is null");
        if (count < 0) throw new IllegalArgumentException("Bad length: " + count);
        if (start < 0 || count > text.length - start) throw new IllegalArgumentException("Bad range: " + start + " length: " + count + " for text of length: " + text.length);
        if (embeddings != null && (embeddingStart < 0 || count > embeddings.length - embeddingStart)) {
            throw new IllegalArgumentException("Bad range: " + embeddingStart + " length: " + count + " for embeddings of length: " + embeddings.length);
        }
        kinds = new byte[count];
        levels = new byte[count];
        for (int i = 0; i < count; i++) {
            char c = text[start + i];
            boolean pair = Character.isHighSurrogate(c) && i + 1 < count && Character.isLowSurrogate(text[start + i + 1]);
            kinds[i] = Character.getDirectionality(pair ? Character.toCodePoint(c, text[start + i + 1]) : c);
            if (pair) {
                // The second half goes along with the first.
                i++;
                kinds[i] = BN;
            }
        }
        int first = flags;
        int from = 0;
        boolean any = false;
        while (from < count || !any) {
            int to = from;
            while (to < count && kinds[to] != B) to++;
            // A line that ends with two signs ends once.
            if (to < count) to += text[start + to] == 13 && to + 1 < count && text[start + to + 1] == 10 ? 2 : 1;
            int level = flags == DIRECTION_LEFT_TO_RIGHT || flags == DIRECTION_RIGHT_TO_LEFT ? flags : paragraph(from, to, flags == DIRECTION_DEFAULT_RIGHT_TO_LEFT ? 1 : 0);
            if (!any) first = level;
            any = true;
            resolve(text, start, from, to, level, embeddings, embeddingStart);
            from = to;
        }
        base = first;
        if (first % 2 == 0) rightward = true;
        else leftward = true;
        leftward |= number && neutral;
        for (int i = 1; i < count; i++) if (Character.isLowSurrogate(text[start + i]) && Character.isHighSurrogate(text[start + i - 1])) levels[i] = levels[i - 1];
        calm();
    }

    /** A line of another one. */
    private Bidi(Bidi all, int start, int end) {
        kinds = Arrays.copyOfRange(all.kinds, start, end);
        levels = Arrays.copyOfRange(all.levels, start, end);
        base = all.base;
        trim(0, levels.length, base);
        leftward = all.leftward;
        rightward = all.rightward;
        if (leftward && rightward && levels.length > 0) leftward = rightward = false;
        for (byte level : leftward || rightward ? new byte[0] : levels) {
            leftward |= (level & 1) == 1;
            rightward |= (level & 1) == 0;
        }
        calm();
    }

    /** A text that goes only one way has one level everywhere. */
    private void calm() {
        if (leftward && rightward) return;
        base = leftward ? base | 1 : base + 1 & ~1;
        Arrays.fill(levels, (byte) base);
    }

    /** The direction of the first letter that has one, outside of isolated parts. */
    private int paragraph(int from, int to, int otherwise) {
        int deep = 0;
        for (int i = from; i < to; i++) {
            byte kind = kinds[i];
            if (kind == LRI || kind == RLI || kind == FSI) deep++;
            else if (kind == PDI && deep > 0) deep--;
            else if (deep == 0 && kind == L) return 0;
            else if (deep == 0 && (kind == R || kind == AL)) return 1;
        }
        return otherwise;
    }

    private int partner(int from, int to) {
        int deep = 1;
        for (int i = from + 1; i < to; i++) {
            if (isIsolate(kinds[i])) deep++;
            else if (kinds[i] == PDI && --deep == 0) return i;
        }
        return to;
    }

    private static boolean isIsolate(byte kind) { return kind == LRI || kind == RLI || kind == FSI; }
    private static boolean isGone(byte kind) { return kind == BN || kind == LRE || kind == RLE || kind == LRO || kind == RLO || kind == PDF; }

    private void resolve(char[] text, int start, int from, int to, int base, byte[] embeddings, int embeddingStart) {
        byte[] now = Arrays.copyOfRange(kinds, from, to);
        int count = to - from;
        if (embeddings != null) given(now, from, base, embeddings, embeddingStart);
        else explicit(now, from, to, base);
        for (int i = 0; i < count; i++) {
            byte kind = now[i];
            if (isGone(kinds[from + i])) continue;
            leftward |= (levels[from + i] & 1) == 1 || kind == R || kind == AL;
            rightward |= (levels[from + i] & 1) == 0 || kind == L || kind == EN || kind == AN;
            number |= kind == AN;
            neutral |= isNeutral(kind) || kind == ES || kind == ET || kind == CS;
        }
        // Parts of one level that belong together, over what is isolated between them.
        boolean[] done = new boolean[count];
        int[] part = new int[count];
        for (int first = 0; first < count; first++) {
            if (done[first] || isGone(kinds[from + first])) continue;
            int level = levels[from + first], n = 0, i = first, last = first;
            while (i < count) {
                if (isGone(kinds[from + i])) {
                    i++;
                    continue;
                }
                if (levels[from + i] != level || done[i]) break;
                done[i] = true;
                part[n++] = i;
                last = i;
                if (isIsolate(kinds[from + i])) {
                    int end = partner(from + i, to) - from;
                    if (end >= count) break;
                    i = end;
                } else {
                    i++;
                }
            }
            int before = first - 1, after = last + 1;
            while (before >= 0 && isGone(kinds[from + before])) before--;
            while (after < count && isGone(kinds[from + after])) after++;
            int left = before < 0 ? base : levels[from + before];
            int right = after >= count || isIsolate(kinds[from + last]) ? base : levels[from + after];
            sequence(text, start + from, now, part, n, level, (Math.max(left, level) & 1) == 0 ? L : R, (Math.max(right, level) & 1) == 0 ? L : R, from);
        }
        // What is not seen goes along with what is before it.
        for (int i = 0; i < count; i++) if (isGone(kinds[from + i])) levels[from + i] = i == 0 ? (byte) base : levels[from + i - 1];
        trim(from, to, base);
    }

    /** Levels that somebody has worked out already. Less than zero means that the letters count as that direction. */
    private void given(byte[] now, int from, int base, byte[] embeddings, int start) {
        for (int i = 0; i < now.length; i++) {
            int level = embeddings[start + from + i];
            if (level < 0) now[i] = (level & 1) == 0 ? L : R;
            level = Math.abs(level);
            levels[from + i] = (byte) (level == 0 ? base : level);
        }
    }

    /** Signs that say how deep something is inside of something else. */
    private void explicit(byte[] now, int from, int to, int base) {
        byte[] deep = new byte[DEEPEST + 3], forced = new byte[DEEPEST + 3];
        boolean[] isolated = new boolean[DEEPEST + 3];
        int top = 0, lostIsolates = 0, lost = 0, isolates = 0;
        deep[0] = (byte) base;
        forced[0] = ON;
        for (int i = from; i < to; i++) {
            byte kind = kinds[i];
            switch (kind) {
                case Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING: case Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING:
                case Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE: case Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE: {
                    levels[i] = deep[top];
                    int next = kind == RLE || kind == RLO ? deep[top] + 1 | 1 : deep[top] + 2 & ~1;
                    if (next <= DEEPEST && lostIsolates == 0 && lost == 0) {
                        top++;
                        deep[top] = (byte) next;
                        forced[top] = kind == RLO ? R : kind == LRO ? L : ON;
                        isolated[top] = false;
                    } else if (lostIsolates == 0) {
                        lost++;
                    }
                    break;
                }
                case Character.DIRECTIONALITY_RIGHT_TO_LEFT_ISOLATE: case Character.DIRECTIONALITY_LEFT_TO_RIGHT_ISOLATE: case Character.DIRECTIONALITY_FIRST_STRONG_ISOLATE: {
                    levels[i] = deep[top];
                    if (forced[top] != ON) now[i - from] = forced[top];
                    boolean right = kind == RLI || kind == FSI && paragraph(i + 1, partner(i, to), 0) == 1;
                    int next = right ? deep[top] + 1 | 1 : deep[top] + 2 & ~1;
                    if (next <= DEEPEST && lostIsolates == 0 && lost == 0) {
                        isolates++;
                        top++;
                        deep[top] = (byte) next;
                        forced[top] = ON;
                        isolated[top] = true;
                    } else {
                        lostIsolates++;
                    }
                    break;
                }
                case Character.DIRECTIONALITY_POP_DIRECTIONAL_ISOLATE:
                    if (lostIsolates > 0) {
                        lostIsolates--;
                    } else if (isolates > 0) {
                        lost = 0;
                        while (!isolated[top]) top--;
                        top--;
                        isolates--;
                    }
                    levels[i] = deep[top];
                    if (forced[top] != ON) now[i - from] = forced[top];
                    break;
                case Character.DIRECTIONALITY_POP_DIRECTIONAL_FORMAT:
                    if (lostIsolates == 0) {
                        if (lost > 0) lost--;
                        else if (!isolated[top] && top > 0) top--;
                    }
                    levels[i] = deep[top];
                    break;
                case Character.DIRECTIONALITY_PARAGRAPH_SEPARATOR: levels[i] = (byte) base; break;
                default:
                    levels[i] = deep[top];
                    if (forced[top] != ON && kind != BN) now[i - from] = forced[top];
            }
        }
    }

    private static boolean isNeutral(byte kind) { return kind == B || kind == SEG || kind == WS || kind == ON || isIsolate(kind) || kind == PDI; }

    private void sequence(char[] text, int start, byte[] now, int[] part, int n, int level, byte before, byte after, int from) {
        // Marks are like what they stand on, and numbers after Arabic letters are Arabic ones.
        byte last = before, strong = before;
        for (int k = 0; k < n; k++) {
            byte kind = now[part[k]];
            if (kind == NSM) now[part[k]] = kind = isIsolate(last) || last == PDI ? ON : last;
            last = kind;
        }
        for (int k = 0; k < n; k++) {
            byte kind = now[part[k]];
            if (kind == L || kind == R || kind == AL) strong = kind;
            else if (kind == EN && strong == AL) now[part[k]] = AN;
        }
        for (int k = 0; k < n; k++) if (now[part[k]] == AL) now[part[k]] = R;
        // Separators between two numbers belong to them, and so do signs next to one.
        for (int k = 1; k + 1 < n; k++) {
            byte kind = now[part[k]], left = now[part[k - 1]], right = now[part[k + 1]];
            if ((kind == ES || kind == CS) && left == EN && right == EN) now[part[k]] = EN;
            else if (kind == CS && left == AN && right == AN) now[part[k]] = AN;
        }
        for (int k = 0; k < n; k++) {
            if (now[part[k]] != ET) continue;
            int end = k;
            while (end < n && now[part[end]] == ET) end++;
            boolean number = k > 0 && now[part[k - 1]] == EN || end < n && now[part[end]] == EN;
            for (; k < end; k++) now[part[k]] = number ? EN : ON;
            k--;
        }
        strong = before;
        for (int k = 0; k < n; k++) {
            byte kind = now[part[k]];
            if (kind == ES || kind == CS) now[part[k]] = ON;
            else if (kind == L || kind == R) strong = kind;
            else if (kind == EN && strong == L) now[part[k]] = L;
        }
        brackets(text, start, now, part, n, (level & 1) == 0 ? L : R, before, from);
        // Everything else is like what is on both sides of it, or like the whole.
        for (int k = 0; k < n; k++) {
            if (!isNeutral(now[part[k]])) continue;
            int end = k;
            while (end < n && isNeutral(now[part[end]])) end++;
            byte left = k == 0 ? before : side(now[part[k - 1]]), right = end == n ? after : side(now[part[end]]);
            byte kind = left == right ? left : (level & 1) == 0 ? L : R;
            for (; k < end; k++) now[part[k]] = kind;
            k--;
        }
        for (int k = 0; k < n; k++) {
            byte kind = now[part[k]];
            int more = (level & 1) == 0 ? kind == R ? 1 : kind == AN || kind == EN ? 2 : 0 : kind == R ? 0 : 1;
            levels[from + part[k]] = (byte) (level + more);
        }
    }

    private static byte side(byte kind) { return kind == EN || kind == AN ? R : kind; }

    private void brackets(char[] text, int start, byte[] now, int[] part, int n, byte own, byte before, int from) {
        int[] opened = new int[63], ends = null;
        int top = 0;
        for (int k = 0; k < n; k++) {
            if (now[part[k]] != ON) continue;
            int at = BRACKETS.indexOf(same(text[start + part[k]]));
            if (at < 0) continue;
            if ((at & 1) == 0) {
                if (top == opened.length) break;
                opened[top++] = k;
                continue;
            }
            for (int i = top - 1; i >= 0; i--) {
                if (same(text[start + part[opened[i]]]) != BRACKETS.charAt(at - 1)) continue;
                if (ends == null) ends = new int[n];
                ends[opened[i]] = k;
                top = i;
                break;
            }
        }
        if (ends == null) return;
        byte strong = before;
        for (int k = 0; k < n; k++) {
            int end = ends[k];
            if (end > 0) {
                boolean same = false, other = false;
                for (int i = k + 1; i < end; i++) {
                    byte kind = side(now[part[i]]);
                    if (kind == own) same = true;
                    else if (kind == L || kind == R) other = true;
                }
                byte kind = same ? own : !other ? ON : strong != own ? strong : own;
                if (kind != ON) {
                    set(now, part, n, k, kind, from);
                    set(now, part, n, end, kind, from);
                }
            }
            byte kind = side(now[part[k]]);
            if (kind == L || kind == R) strong = kind;
        }
    }

    /** Marks on a bracket go along with it. */
    private void set(byte[] now, int[] part, int n, int at, byte kind, int from) {
        now[part[at]] = kind;
        for (int k = at + 1; k < n && kinds[from + part[k]] == NSM; k++) now[part[k]] = kind;
    }

    private static char same(char bracket) { return bracket == 0x2329 ? (char) 0x3008 : bracket == 0x232a ? (char) 0x3009 : bracket; }

    /** Room at the end of a line, and before a tab, is written as the whole is. */
    private void trim(int from, int to, int base) {
        boolean ends = true;
        for (int i = to - 1; i >= from; i--) {
            byte kind = kinds[i];
            if (kind == B || kind == SEG) ends = true;
            else if (kind != WS && !isIsolate(kind) && kind != PDI && !isGone(kind)) ends = false;
            if (ends) levels[i] = (byte) base;
        }
    }

    public Bidi createLineBidi(int start, int end) {
        if (start < 0 || end > levels.length || start > end) throw new IllegalArgumentException("Invalid substring (start: " + start + ", end: " + end + ")");
        return new Bidi(this, start, end);
    }

    /** Where each part of one level starts, and the end of all. */
    private int[] runs() {
        if (runs != null) return runs;
        int[] out = new int[levels.length + 1];
        int n = 0;
        for (int i = 0; i < levels.length; i++) if (i == 0 || levels[i] != levels[i - 1]) out[n++] = i;
        out[n] = levels.length;
        return runs = Arrays.copyOf(out, n + 1);
    }

    public boolean isMixed() { return leftward && rightward; }
    public boolean isLeftToRight() { return !leftward; }
    public boolean isRightToLeft() { return !rightward; }
    public int getLength() { return levels.length; }
    public boolean baseIsLeftToRight() { return (base & 1) == 0; }
    public int getBaseLevel() { return base; }
    public int getLevelAt(int at) { return at < 0 || at >= levels.length ? base : levels[at]; }
    public int getRunCount() { return runs().length - 1; }

    private int run(int number) {
        if (number < 0 || number >= getRunCount()) throw new IllegalArgumentException("Invalid run: " + number);
        return number;
    }

    public int getRunLevel(int number) { return levels[runs()[run(number)]]; }
    public int getRunStart(int number) { return runs()[run(number)]; }
    public int getRunLimit(int number) { return runs()[run(number) + 1]; }

    public static boolean requiresBidi(char[] text, int start, int end) {
        if (start < 0 || start > end || end > text.length) throw new IllegalArgumentException("Value start " + start + " is out of range 0 to " + end);
        for (int i = start; i < end; i++) {
            byte kind = Character.getDirectionality(Character.codePointAt(text, i, end));
            if (kind == R || kind == AL || kind == AN || kind == RLE || kind == RLO || kind == RLI) return true;
        }
        return false;
    }

    /** Puts parts into the order in which they are seen. */
    public static void reorderVisually(byte[] levels, int levelStart, Object[] things, int start, int count) {
        if (count < 0 || levelStart < 0 || count > levels.length - levelStart || start < 0 || count > things.length - start) throw new IllegalArgumentException("Invalid range");
        int highest = 0, lowest = DEEPEST + 2;
        byte[] now = Arrays.copyOfRange(levels, levelStart, levelStart + count);
        for (byte level : now) {
            highest = Math.max(highest, level);
            if ((level & 1) == 1) lowest = Math.min(lowest, level);
        }
        for (int level = highest; level >= lowest; level--) {
            for (int i = 0; i < count; i++) {
                if (levels[levelStart + i] < level) continue;
                int end = i;
                while (end < count && levels[levelStart + end] >= level) end++;
                for (int a = start + i, b = start + end - 1; a < b; a++, b--) {
                    Object one = things[a];
                    things[a] = things[b];
                    things[b] = one;
                }
                i = end;
            }
        }
    }

    public String toString() {
        StringBuilder out = new StringBuilder(getClass().getName()).append("[dir: ").append(base).append(" baselevel: ").append(base).append(" length: ").append(levels.length).append(" runs: ");
        int[] all = runs();
        out.append('[');
        for (int i = 0; i + 1 < all.length; i++) out.append(i == 0 ? "" : " ").append(levels[all[i]]).append('/').append(all[i + 1]);
        return out.append("]]").toString();
    }
}
