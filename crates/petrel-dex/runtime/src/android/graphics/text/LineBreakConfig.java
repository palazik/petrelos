// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.text;

/** Wishes for where lines end. They are kept, but not followed. */
public final class LineBreakConfig implements android.os.Parcelable {
    public static final int HYPHENATION_UNSPECIFIED = -1, HYPHENATION_DISABLED = 0, HYPHENATION_ENABLED = 1, LINE_BREAK_STYLE_UNSPECIFIED = -1,
        LINE_BREAK_STYLE_NONE = 0, LINE_BREAK_STYLE_LOOSE = 1, LINE_BREAK_STYLE_NORMAL = 2, LINE_BREAK_STYLE_STRICT = 3, LINE_BREAK_STYLE_NO_BREAK = 4,
        LINE_BREAK_STYLE_AUTO = 5, LINE_BREAK_WORD_STYLE_UNSPECIFIED = -1, LINE_BREAK_WORD_STYLE_NONE = 0, LINE_BREAK_WORD_STYLE_PHRASE = 1,
        LINE_BREAK_WORD_STYLE_AUTO = 2;
    public static final LineBreakConfig NONE = new LineBreakConfig(0, 0, -1);
    public static final Creator<LineBreakConfig> CREATOR = new Creator<LineBreakConfig>() {
        public LineBreakConfig createFromParcel(android.os.Parcel in) { return new LineBreakConfig(in.readInt(), in.readInt(), in.readInt()); }
        public LineBreakConfig[] newArray(int size) { return new LineBreakConfig[size]; }
    };

    private final int style, words, hyphens;

    private LineBreakConfig(int style, int words, int hyphens) {
        this.style = style;
        this.words = words;
        this.hyphens = hyphens;
    }

    public static LineBreakConfig getLineBreakConfig(int style, int words) { return new LineBreakConfig(style, words, -1); }
    public int getLineBreakStyle() { return style; }
    public int getLineBreakWordStyle() { return words; }
    public int getHyphenation() { return hyphens; }
    public LineBreakConfig merge(LineBreakConfig other) { return new Builder().merge(this).merge(other).build(); }
    public int describeContents() { return 0; }

    public void writeToParcel(android.os.Parcel out, int flags) {
        out.writeInt(style);
        out.writeInt(words);
        out.writeInt(hyphens);
    }

    public boolean equals(Object other) {
        if (!(other instanceof LineBreakConfig)) return false;
        LineBreakConfig one = (LineBreakConfig) other;
        return one.style == style && one.words == words && one.hyphens == hyphens;
    }

    public int hashCode() { return (style * 31 + words) * 31 + hyphens; }

    public static final class Builder {
        private int style = -1, words = -1, hyphens = -1;

        public Builder merge(LineBreakConfig other) {
            if (other.style != -1) style = other.style;
            if (other.words != -1) words = other.words;
            if (other.hyphens != -1) hyphens = other.hyphens;
            return this;
        }

        public Builder setLineBreakStyle(int style) {
            this.style = style;
            return this;
        }

        public Builder setLineBreakWordStyle(int style) {
            words = style;
            return this;
        }

        public Builder setHyphenation(int hyphenation) {
            hyphens = hyphenation;
            return this;
        }

        public LineBreakConfig build() { return new LineBreakConfig(style, words, hyphens); }
    }
}
