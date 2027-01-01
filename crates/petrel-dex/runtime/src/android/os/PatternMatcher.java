// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class PatternMatcher implements Parcelable {
    public static final int PATTERN_LITERAL = 0, PATTERN_PREFIX = 1, PATTERN_SIMPLE_GLOB = 2, PATTERN_ADVANCED_GLOB = 3,
        PATTERN_SUFFIX = 4;
    public static final Parcelable.Creator<PatternMatcher> CREATOR = new Parcelable.Creator<PatternMatcher>() {
        public PatternMatcher createFromParcel(Parcel in) { return new PatternMatcher(in); }
        public PatternMatcher[] newArray(int size) { return new PatternMatcher[size]; }
    };
    private final String pattern;
    private final int type;

    public PatternMatcher(String pattern, int type) { this.pattern = pattern; this.type = type; }
    public PatternMatcher(Parcel in) { pattern = in.readString(); type = in.readInt(); }
    public final String getPath() { return pattern; }
    public final int getType() { return type; }

    public boolean match(String text) {
        if (text == null) return false;
        switch (type) {
            case PATTERN_LITERAL: return pattern.equals(text);
            case PATTERN_PREFIX: return text.startsWith(pattern);
            case PATTERN_SUFFIX: return text.endsWith(pattern);
            case PATTERN_ADVANCED_GLOB: return text.matches(pattern);
        }
        return glob(pattern, 0, text, 0);
    }

    /** A star repeats the sign before it, and a dot is any sign. */
    private static boolean glob(String p, int i, String t, int k) {
        while (i < p.length()) {
            char c = p.charAt(i++);
            boolean any = c == '.';
            if (c == '\\' && i < p.length()) c = p.charAt(i++);
            if (i < p.length() && p.charAt(i) == '*') {
                i++;
                for (;;) {
                    if (glob(p, i, t, k)) return true;
                    if (k >= t.length() || !any && t.charAt(k) != c) return false;
                    k++;
                }
            }
            if (k >= t.length() || !any && t.charAt(k) != c) return false;
            k++;
        }
        return k == t.length();
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(pattern); out.writeInt(type); }
}
