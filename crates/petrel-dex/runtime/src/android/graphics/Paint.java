// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import java.util.Locale;
import petrel.Draw;

public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1, FILTER_BITMAP_FLAG = 2, DITHER_FLAG = 4, UNDERLINE_TEXT_FLAG = 8,
        STRIKE_THRU_TEXT_FLAG = 16, FAKE_BOLD_TEXT_FLAG = 32, LINEAR_TEXT_FLAG = 64, SUBPIXEL_TEXT_FLAG = 128,
        EMBEDDED_BITMAP_TEXT_FLAG = 1024, HINTING_OFF = 0, HINTING_ON = 1, CURSOR_AFTER = 0, CURSOR_AT_OR_AFTER = 1, CURSOR_BEFORE = 2,
        CURSOR_AT_OR_BEFORE = 3, CURSOR_AT = 4, DIRECTION_LTR = 0, DIRECTION_RTL = 1, START_HYPHEN_EDIT_NO_EDIT = 0, END_HYPHEN_EDIT_NO_EDIT = 0;

    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Cap { BUTT, ROUND, SQUARE }
    public enum Join { MITER, ROUND, BEVEL }
    public enum Align { LEFT, CENTER, RIGHT }

    public static class FontMetrics {
        public float top, ascent, descent, bottom, leading;
    }

    public static class FontMetricsInt {
        public int top, ascent, descent, bottom, leading;

        public String toString() { return "FontMetricsInt: top=" + top + " ascent=" + ascent + " descent=" + descent + " bottom=" + bottom + " leading=" + leading; }
    }

    /** Where the numbers for the machine are, and the bits of its flags. */
    private static final int COLOR = 0, STYLE = 1, WIDTH = 2, CAP = 3, JOIN = 4, MITER = 5, SIZE = 6, FLAGS = 7, ALIGN = 8,
        BLEND = 9, TINTED = 10, TINT = 11, TINT_MODE = 12, STRETCH = 13, SPACING = 14;
    private static final int BOLD = 1, UNDERLINE = 2, STRIKE = 4, ITALIC = 8, SMOOTH = 32, EDGES = 64;

    /** How high letters are, as parts of their size. */
    private static final float ASCENT = -0.9277f, DESCENT = 0.2441f, TOP = -1.056f, BOTTOM = 0.271f;

    /** Not for apps: what the machine gets. */
    public int[] petrel;
    public Object[] petrelMore;

    private int flags;
    private Shader shader;
    private ColorFilter filter;
    private Xfermode xfermode;
    private BlendMode blend;
    private Typeface typeface;
    private PathEffect effect;
    private MaskFilter mask;
    private float skew;
    private float shadowX, shadowY, shadowRadius;
    private int shadow;
    private Locale locale = Locale.getDefault();
    private String features;

    public Paint() {
        this(0);
    }

    public Paint(int flags) {
        reset();
        setFlags(flags);
    }

    public Paint(Paint other) {
        set(other);
    }

    public void reset() {
        petrel = new int[] {0xff000000, 0, 0, 0, 0, bits(4), bits(12), 0, 0, 3, 0, 0, 0, bits(1), 0};
        petrelMore = null;
        shader = null;
        filter = null;
        xfermode = null;
        typeface = null;
        effect = null;
        mask = null;
        skew = 0;
        shadow = 0;
        setFlags(0);
    }

    public void set(Paint other) {
        if (other == this) return;
        petrel = other.petrel.clone();
        petrelMore = other.petrelMore == null ? null : other.petrelMore.clone();
        flags = other.flags;
        shader = other.shader;
        filter = other.filter;
        xfermode = other.xfermode;
        blend = other.blend;
        typeface = other.typeface;
        effect = other.effect;
        mask = other.mask;
        skew = other.skew;
        shadow = other.shadow;
        shadowX = other.shadowX;
        shadowY = other.shadowY;
        shadowRadius = other.shadowRadius;
        locale = other.locale;
        features = other.features;
    }

    private static int bits(float value) { return Float.floatToRawIntBits(value); }
    private float number(int at) { return Float.intBitsToFloat(petrel[at]); }

    private void flag(int bit, boolean on) {
        if (on) petrel[FLAGS] |= bit;
        else petrel[FLAGS] &= ~bit;
    }

    public int getFlags() { return flags; }

    public void setFlags(int flags) {
        this.flags = flags;
        flag(EDGES, (flags & ANTI_ALIAS_FLAG) != 0);
        flag(SMOOTH, (flags & FILTER_BITMAP_FLAG) != 0);
        flag(UNDERLINE, (flags & UNDERLINE_TEXT_FLAG) != 0);
        flag(STRIKE, (flags & STRIKE_THRU_TEXT_FLAG) != 0);
        bold();
    }

    private void bold() {
        flag(BOLD, (flags & FAKE_BOLD_TEXT_FLAG) != 0 || typeface != null && typeface.isBold());
        flag(ITALIC, skew != 0 || typeface != null && typeface.isItalic());
    }

    private void change(int flag, boolean on) { setFlags(on ? flags | flag : flags & ~flag); }
    public final boolean isAntiAlias() { return (flags & ANTI_ALIAS_FLAG) != 0; }
    public void setAntiAlias(boolean on) { change(ANTI_ALIAS_FLAG, on); }
    public final boolean isDither() { return (flags & DITHER_FLAG) != 0; }
    public void setDither(boolean on) { change(DITHER_FLAG, on); }
    public final boolean isLinearText() { return (flags & LINEAR_TEXT_FLAG) != 0; }
    public void setLinearText(boolean on) { change(LINEAR_TEXT_FLAG, on); }
    public final boolean isSubpixelText() { return (flags & SUBPIXEL_TEXT_FLAG) != 0; }
    public void setSubpixelText(boolean on) { change(SUBPIXEL_TEXT_FLAG, on); }
    public final boolean isUnderlineText() { return (flags & UNDERLINE_TEXT_FLAG) != 0; }
    public void setUnderlineText(boolean on) { change(UNDERLINE_TEXT_FLAG, on); }
    public final boolean isStrikeThruText() { return (flags & STRIKE_THRU_TEXT_FLAG) != 0; }
    public void setStrikeThruText(boolean on) { change(STRIKE_THRU_TEXT_FLAG, on); }
    public final boolean isFakeBoldText() { return (flags & FAKE_BOLD_TEXT_FLAG) != 0; }
    public void setFakeBoldText(boolean on) { change(FAKE_BOLD_TEXT_FLAG, on); }
    public final boolean isFilterBitmap() { return (flags & FILTER_BITMAP_FLAG) != 0; }
    public void setFilterBitmap(boolean on) { change(FILTER_BITMAP_FLAG, on); }

    public Style getStyle() { return Style.values()[petrel[STYLE]]; }
    public void setStyle(Style style) { petrel[STYLE] = style.ordinal(); }
    public int getColor() { return petrel[COLOR]; }
    public long getColorLong() { return Color.pack(getColor()); }
    public void setColor(long color) { setColor(Color.toArgb(color)); }
    public void setColor(int color) { petrel[COLOR] = color; }
    public int getAlpha() { return petrel[COLOR] >>> 24; }
    public void setAlpha(int alpha) { petrel[COLOR] = petrel[COLOR] & 0xffffff | alpha << 24; }
    public void setARGB(int a, int r, int g, int b) { setColor(Color.argb(a, r, g, b)); }
    public float getStrokeWidth() { return number(WIDTH); }
    public void setStrokeWidth(float width) { petrel[WIDTH] = bits(Math.max(0, width)); }
    public float getStrokeMiter() { return number(MITER); }
    public void setStrokeMiter(float miter) { petrel[MITER] = bits(miter); }
    public Cap getStrokeCap() { return Cap.values()[petrel[CAP]]; }
    public void setStrokeCap(Cap cap) { petrel[CAP] = cap.ordinal(); }
    public Join getStrokeJoin() { return Join.values()[petrel[JOIN]]; }
    public void setStrokeJoin(Join join) { petrel[JOIN] = join.ordinal(); }

    private void more() {
        float[] matrix = filter instanceof ColorMatrixColorFilter ? ((ColorMatrixColorFilter) filter).values : null;
        petrelMore = shader == null && matrix == null ? null
            : new Object[] {shader == null ? null : shader.spec(), shader == null ? null : shader.picture(), matrix};
    }

    /** Not for apps: a shader may have changed since it was set. */
    public Object[] petrelMore() {
        if (shader != null && petrelMore[0] != shader.spec()) more();
        return petrelMore;
    }

    public Shader getShader() { return shader; }
    public ColorFilter getColorFilter() { return filter; }
    public Xfermode getXfermode() { return xfermode; }
    public BlendMode getBlendMode() { return blend; }
    public PathEffect getPathEffect() { return effect; }
    public MaskFilter getMaskFilter() { return mask; }

    public Shader setShader(Shader shader) {
        this.shader = shader;
        more();
        return shader;
    }

    public ColorFilter setColorFilter(ColorFilter filter) {
        this.filter = filter;
        boolean tinted = filter instanceof PorterDuffColorFilter;
        petrel[TINTED] = tinted ? 1 : 0;
        if (tinted) {
            petrel[TINT] = ((PorterDuffColorFilter) filter).color;
            petrel[TINT_MODE] = ((PorterDuffColorFilter) filter).mode.petrel;
        }
        more();
        return filter;
    }

    public Xfermode setXfermode(Xfermode mode) {
        xfermode = mode;
        petrel[BLEND] = mode == null ? 3 : mode.mode.petrel;
        return mode;
    }

    public void setBlendMode(BlendMode mode) {
        blend = mode;
        petrel[BLEND] = mode == null ? 3 : mode.mode().petrel;
    }

    public PathEffect setPathEffect(PathEffect effect) {
        this.effect = effect;
        return effect;
    }

    public MaskFilter setMaskFilter(MaskFilter mask) {
        this.mask = mask;
        return mask;
    }

    public void setShadowLayer(float radius, float x, float y, int color) {
        shadowRadius = radius;
        shadowX = x;
        shadowY = y;
        shadow = radius > 0 ? color : 0;
    }

    public void clearShadowLayer() { shadow = 0; }
    public boolean hasShadowLayer() { return shadow != 0; }
    public float getShadowLayerRadius() { return shadowRadius; }
    public float getShadowLayerDx() { return shadowX; }
    public float getShadowLayerDy() { return shadowY; }
    public int getShadowLayerColor() { return shadow; }
    /** The colour of the shadow, which is as faint as the paint if it says nothing of its own. */
    int shadow() { return shadow >>> 24 == 255 ? getAlpha() << 24 | shadow & 0xffffff : shadow; }
    BlurMaskFilter blur() { return mask instanceof BlurMaskFilter ? (BlurMaskFilter) mask : null; }
    float shadowX() { return shadowX; }
    float shadowY() { return shadowY; }

    public Typeface getTypeface() { return typeface; }

    public Typeface setTypeface(Typeface typeface) {
        this.typeface = typeface;
        bold();
        return typeface;
    }

    public Align getTextAlign() { return Align.values()[petrel[ALIGN]]; }
    public void setTextAlign(Align align) { petrel[ALIGN] = align.ordinal(); }
    public float getTextSize() { return number(SIZE); }
    public void setTextSize(float size) { if (size >= 0) petrel[SIZE] = bits(size); }
    public float getTextScaleX() { return number(STRETCH); }
    public void setTextScaleX(float scale) { petrel[STRETCH] = bits(scale); }
    public float getTextSkewX() { return skew; }
    public void setTextSkewX(float skew) { this.skew = skew; bold(); }
    public float getLetterSpacing() { return number(SPACING); }
    public void setLetterSpacing(float spacing) { petrel[SPACING] = bits(spacing); }
    public Locale getTextLocale() { return locale; }
    public void setTextLocale(Locale locale) { this.locale = locale; }
    public void setTextLocales(android.os.LocaleList list) { locale = list.get(0); }
    public android.os.LocaleList getTextLocales() { return new android.os.LocaleList(locale); }
    public float getWordSpacing() { return 0; }
    public void setWordSpacing(float spacing) {}
    public int getStartHyphenEdit() { return 0; }
    public int getEndHyphenEdit() { return 0; }
    public void setStartHyphenEdit(int edit) {}
    public void setEndHyphenEdit(int edit) {}
    public Rasterizer getRasterizer() { return null; }
    public Rasterizer setRasterizer(Rasterizer rasterizer) { return rasterizer; }
    public String getFontFeatureSettings() { return features; }
    public void setFontFeatureSettings(String settings) { features = settings; }
    public String getFontVariationSettings() { return null; }
    public boolean setFontVariationSettings(String settings) { return false; }
    public boolean isElegantTextHeight() { return false; }
    public void setElegantTextHeight(boolean on) {}
    public int getHinting() { return HINTING_ON; }
    public void setHinting(int mode) {}
    public boolean hasGlyph(String text) { return true; }

    public float ascent() { return ASCENT * getTextSize(); }
    public float descent() { return DESCENT * getTextSize(); }
    public float getFontSpacing() { return descent() - ascent(); }
    public float getUnderlinePosition() { return getTextSize() * 0.1f; }
    public float getUnderlineThickness() { return getTextSize() * 0.05f; }
    public float getStrikeThruPosition() { return getTextSize() * -0.28f; }
    public float getStrikeThruThickness() { return getTextSize() * 0.05f; }

    public FontMetrics getFontMetrics() {
        FontMetrics out = new FontMetrics();
        getFontMetrics(out);
        return out;
    }

    public float getFontMetrics(FontMetrics out) {
        float size = getTextSize();
        if (out != null) {
            out.top = TOP * size;
            out.ascent = ASCENT * size;
            out.descent = DESCENT * size;
            out.bottom = BOTTOM * size;
        }
        return getFontSpacing();
    }

    public FontMetricsInt getFontMetricsInt() {
        FontMetricsInt out = new FontMetricsInt();
        getFontMetricsInt(out);
        return out;
    }

    public int getFontMetricsInt(FontMetricsInt out) {
        float size = getTextSize();
        int up = Math.round(ASCENT * size), down = Math.round(DESCENT * size);
        if (out != null) {
            out.top = (int) Math.floor(TOP * size);
            out.ascent = up;
            out.descent = down;
            out.bottom = (int) Math.ceil(BOTTOM * size);
        }
        return down - up;
    }

    public float measureText(String text) { return measure(text, 0, text.length()); }
    public float measureText(String text, int start, int end) { return measure(text, start, end); }
    public float measureText(char[] text, int start, int count) { return measure(text, start, start + count); }
    public float measureText(CharSequence text, int start, int end) { return measure(plain(text, start, end), 0, end - start); }

    private float measure(Object text, int start, int end) { return Draw.textWidth(text, start, end, petrel); }

    static String plain(CharSequence text, int start, int end) {
        return text instanceof String && start == 0 && end == text.length() ? (String) text : android.text.TextUtils.substring(text, start, end);
    }

    public float getRunAdvance(CharSequence text, int start, int end, int from, int to, boolean rtl, int offset) { return measureText(text, start, offset); }
    public float getRunAdvance(char[] text, int start, int end, int from, int to, boolean rtl, int offset) { return measureText(text, start, offset - start); }
    public int getOffsetForAdvance(char[] text, int start, int end, int from, int to, boolean rtl, float advance) { return start + breakText(text, start, end - start, advance, null); }

    /** The place between two letters that is nearest to a width. */
    public int getOffsetForAdvance(CharSequence text, int start, int end, int from, int to, boolean rtl, float advance) {
        int at = start + breakText(text, start, end, true, advance, null);
        if (at >= end) return end;
        int next = at + Character.charCount(Character.codePointAt(text, at));
        return advance - measureText(text, start, at) > measureText(text, start, next) - advance ? next : at;
    }

    public float getTextRunAdvances(char[] text, int start, int count, int from, int all, boolean rtl, float[] out, int at) {
        if (out != null) {
            float[] widths = new float[count];
            getTextWidths(text, start, count, widths);
            System.arraycopy(widths, 0, out, at, count);
        }
        return measureText(text, start, count);
    }

    public int getTextRunCursor(char[] text, int start, int count, boolean rtl, int offset, int where) {
        return start + getTextRunCursor(new String(text, start, count), 0, count, rtl, offset - start, where);
    }

    /** The next or the last place where a cursor may be, or whether it may be here. */
    public int getTextRunCursor(CharSequence text, int start, int end, boolean rtl, int offset, int where) {
        boolean here = offset == start || offset == end || android.text.Clusters.borders(text, offset);
        if (where == CURSOR_AT) return here ? offset : -1;
        if (here && (where == CURSOR_AT_OR_AFTER || where == CURSOR_AT_OR_BEFORE)) return offset;
        return where < CURSOR_BEFORE ? Math.min(end, android.text.Clusters.after(text, offset)) : Math.max(start, android.text.Clusters.before(text, offset));
    }

    public int getTextRunCursor(String text, int start, int end, boolean rtl, int offset, int where) { return getTextRunCursor((CharSequence) text, start, end, rtl, offset, where); }

    public int getTextWidths(String text, float[] out) { return getTextWidths(text, 0, text.length(), out); }
    public int getTextWidths(char[] text, int start, int count, float[] out) { return getTextWidths(new String(text, start, count), out); }
    public int getTextWidths(CharSequence text, int start, int end, float[] out) { return getTextWidths(plain(text, start, end), out); }

    public int getTextWidths(String text, int start, int end, float[] out) {
        for (int i = start; i < end; i++) {
            boolean low = Character.isLowSurrogate(text.charAt(i));
            int after = i + 1 < end && Character.isHighSurrogate(text.charAt(i)) ? i + 2 : i + 1;
            out[i - start] = low ? 0 : measure(text, i, after);
        }
        return end - start;
    }

    public int breakText(String text, boolean forward, float most, float[] out) { return breakText(text, 0, text.length(), forward, most, out); }
    public int breakText(char[] text, int start, int count, float most, float[] out) {
        return breakText(new String(text, start, Math.abs(count)), count > 0, most, out);
    }

    /** How many letters fit. */
    public int breakText(CharSequence text, int start, int end, boolean forward, float most, float[] out) {
        String all = plain(text, start, end);
        int low = 0, high = all.length();
        while (low < high) {
            int middle = low + high + 1 >> 1;
            float width = forward ? measure(all, 0, middle) : measure(all, all.length() - middle, all.length());
            if (width <= most) low = middle;
            else high = middle - 1;
        }
        if (out != null) out[0] = forward ? measure(all, 0, low) : measure(all, all.length() - low, all.length());
        return low;
    }

    public void getTextBounds(CharSequence text, int start, int end, Rect out) { getTextBounds(plain(text, start, end), 0, end - start, out); }
    public void getTextBounds(char[] text, int start, int count, Rect out) { getTextBounds(new String(text, start, count), 0, count, out); }

    public void getTextBounds(String text, int start, int end, Rect out) {
        float[] box = new float[4];
        Draw.boundsPath(Draw.textPath(text, start, end, 0, 0, left()), box);
        if (box[2] <= box[0]) {
            // Whoever draws the letters does not say what they look like.
            String part = text.substring(start, end).trim();
            box = new float[] {0, part.isEmpty() ? 0 : -0.72f * getTextSize(), measure(text, start, end), 0};
        }
        out.set((int) Math.floor(box[0]), (int) Math.floor(box[1]), (int) Math.ceil(box[2]), (int) Math.ceil(box[3]));
    }

    private int[] left() {
        if (petrel[ALIGN] == 0) return petrel;
        int[] out = petrel.clone();
        out[ALIGN] = 0;
        return out;
    }

    public void getTextPath(String text, int start, int end, float x, float y, Path out) {
        out.take(Draw.textPath(text, start, end, x, y, petrel));
    }

    public void getTextPath(char[] text, int start, int count, float x, float y, Path out) {
        out.take(Draw.textPath(text, start, start + count, x, y, petrel));
    }

    public boolean getFillPath(Path in, Path out) {
        out.set(effect == null ? in : effect.change(in));
        return getStyle() != Style.STROKE;
    }
}
