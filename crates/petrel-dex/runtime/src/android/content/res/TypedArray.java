// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import java.util.Arrays;

/** Values of several attributes, or of a list. */
public class TypedArray implements AutoCloseable {
    /** Kind, data, resource and density of each one. */
    private static final int WIDTH = 4;

    private final Resources resources;
    private Resources.Theme theme;
    private AttributeSet xml;
    private int[] data = {};
    private String[] texts = {};
    private final TypedValue value = new TypedValue();

    protected TypedArray(Resources resources) {
        this.resources = resources;
    }

    TypedArray(Resources resources, Resources.Theme theme, AttributeSet xml, int[] data, String[] texts) {
        this.resources = resources;
        this.theme = theme;
        this.xml = xml;
        this.data = data;
        this.texts = texts;
    }

    private int kind(int index) {
        int kind = data[index * WIDTH];
        return kind < 0 ? TypedValue.TYPE_NULL : kind;
    }

    /** Also if it was set to `@empty`, which is counted but is no value. */
    private boolean known(int index) {
        int kind = data[index * WIDTH];
        return kind > 0 || kind == 0 && data[index * WIDTH + 1] == 1;
    }

    private static boolean whole(int kind) { return kind >= TypedValue.TYPE_FIRST_INT && kind <= TypedValue.TYPE_LAST_INT; }

    public int length() { return texts.length; }
    public Resources getResources() { return resources; }

    public int getIndexCount() {
        int count = 0;
        for (int i = 0; i < texts.length; i++) if (known(i)) count++;
        return count;
    }

    public int getIndex(int at) {
        for (int i = 0; i < texts.length; i++) if (known(i) && at-- == 0) return i;
        throw new ArrayIndexOutOfBoundsException("" + at);
    }

    public CharSequence getText(int index) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return null;
        if (kind != TypedValue.TYPE_STRING) return TypedValue.coerceToString(kind, data[index * WIDTH + 1]);
        int resource = data[index * WIDTH + 2];
        return resource == 0 || resource >>> 24 == 1 ? texts[index] : petrel.StyledTexts.of(data[index * WIDTH + 1], texts[index]);
    }

    public String getString(int index) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return null;
        return kind == TypedValue.TYPE_STRING ? texts[index] : TypedValue.coerceToString(kind, data[index * WIDTH + 1]);
    }

    public String getNonResourceString(int index) {
        return kind(index) == TypedValue.TYPE_STRING && data[index * WIDTH + 2] == 0 ? texts[index] : null;
    }

    public String getNonConfigurationString(int index, int changes) { return getString(index); }

    public boolean getBoolean(int index, boolean or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (whole(kind)) return data[index * WIDTH + 1] != 0;
        String text = getString(index);
        return text == null ? or : text.equals("1") || text.equalsIgnoreCase("true");
    }

    public int getInt(int index, int or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (whole(kind)) return data[index * WIDTH + 1];
        try {
            return Long.decode(getString(index)).intValue();
        } catch (NumberFormatException | NullPointerException e) {
            return or;
        }
    }

    public float getFloat(int index, float or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (kind == TypedValue.TYPE_FLOAT) return Float.intBitsToFloat(data[index * WIDTH + 1]);
        if (whole(kind)) return data[index * WIDTH + 1];
        String text = getString(index);
        return text == null ? or : Float.parseFloat(text);
    }

    private TypedValue value(int index) {
        value.type = kind(index);
        value.data = data[index * WIDTH + 1];
        value.resourceId = data[index * WIDTH + 2];
        value.density = data[index * WIDTH + 3];
        value.string = texts[index];
        return value;
    }

    private RuntimeException wrong(int index, String wanted) {
        TypedValue value = value(index);
        if (value.type == TypedValue.TYPE_ATTRIBUTE) return new UnsupportedOperationException("Failed to resolve attribute at index " + index + ": " + value);
        return new UnsupportedOperationException("Can't convert value at index " + index + " to " + wanted + ": type=0x" + Integer.toHexString(value.type)
            + (value.string == null ? "" : " " + value.string));
    }

    public int getColor(int index, int or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (whole(kind)) return data[index * WIDTH + 1];
        if (kind == TypedValue.TYPE_STRING) return resources.petrelColors(value(index), theme).getDefaultColor();
        throw wrong(index, "color");
    }

    public ColorStateList getColorStateList(int index) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return null;
        if (kind == TypedValue.TYPE_ATTRIBUTE) throw wrong(index, "color");
        return resources.petrelColors(value(index), theme);
    }

    public int getInteger(int index, int or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (whole(kind)) return data[index * WIDTH + 1];
        throw wrong(index, "integer");
    }

    private DisplayMetrics metrics() { return resources.getDisplayMetrics(); }

    public float getDimension(int index, float or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (kind == TypedValue.TYPE_DIMENSION) return TypedValue.complexToDimension(data[index * WIDTH + 1], metrics());
        throw wrong(index, "dimension");
    }

    public int getDimensionPixelOffset(int index, int or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (kind == TypedValue.TYPE_DIMENSION) return TypedValue.complexToDimensionPixelOffset(data[index * WIDTH + 1], metrics());
        throw wrong(index, "dimension");
    }

    public int getDimensionPixelSize(int index, int or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (kind == TypedValue.TYPE_DIMENSION) return TypedValue.complexToDimensionPixelSize(data[index * WIDTH + 1], metrics());
        throw wrong(index, "dimension");
    }

    public int getLayoutDimension(int index, String name) {
        int kind = kind(index);
        if (whole(kind)) return data[index * WIDTH + 1];
        if (kind == TypedValue.TYPE_DIMENSION) return TypedValue.complexToDimensionPixelSize(data[index * WIDTH + 1], metrics());
        if (kind == TypedValue.TYPE_ATTRIBUTE) throw wrong(index, "dimension");
        throw new UnsupportedOperationException(getPositionDescription() + ": You must supply a " + name + " attribute.");
    }

    public int getLayoutDimension(int index, int or) {
        int kind = kind(index);
        if (whole(kind)) return data[index * WIDTH + 1];
        return kind == TypedValue.TYPE_DIMENSION ? TypedValue.complexToDimensionPixelSize(data[index * WIDTH + 1], metrics()) : or;
    }

    public float getFraction(int index, int base, int parent, float or) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return or;
        if (kind == TypedValue.TYPE_FRACTION) return TypedValue.complexToFraction(data[index * WIDTH + 1], base, parent);
        throw wrong(index, "fraction");
    }

    public int getResourceId(int index, int or) {
        int resource = kind(index) == TypedValue.TYPE_NULL ? 0 : data[index * WIDTH + 2];
        return resource != 0 ? resource : or;
    }

    public int getThemeAttributeId(int index, int or) { return kind(index) == TypedValue.TYPE_ATTRIBUTE ? data[index * WIDTH + 1] : or; }
    public int getSourceResourceId(int index, int or) { return or; }

    public Drawable getDrawable(int index) {
        int kind = kind(index);
        if (kind == TypedValue.TYPE_NULL) return null;
        if (kind == TypedValue.TYPE_ATTRIBUTE) throw wrong(index, "drawable");
        return resources.petrelDrawable(value(index), theme);
    }

    public Drawable getDrawableForDensity(int index, int density) { return getDrawable(index); }

    public Typeface getFont(int index) {
        int kind = kind(index);
        return kind == TypedValue.TYPE_NULL ? null : resources.petrelFont(value(index));
    }

    public CharSequence[] getTextArray(int index) {
        int resource = getResourceId(index, 0);
        return resource == 0 ? null : resources.getTextArray(resource);
    }

    public boolean getValue(int index, TypedValue out) {
        if (kind(index) == TypedValue.TYPE_NULL) return false;
        out.setTo(value(index));
        if (out.type == TypedValue.TYPE_STRING) out.string = getText(index);
        return true;
    }

    public int getType(int index) { return kind(index); }
    public boolean hasValue(int index) { return kind(index) != TypedValue.TYPE_NULL; }
    public boolean hasValueOrEmpty(int index) { return known(index); }

    public TypedValue peekValue(int index) {
        TypedValue out = new TypedValue();
        return getValue(index, out) ? out : null;
    }

    public String getPositionDescription() { return xml == null ? "<internal>" : xml.getPositionDescription(); }
    public int getChangingConfigurations() { return 0; }

    public void recycle() {
        xml = null;
        theme = null;
    }

    public void close() { recycle(); }
    public String toString() { return Arrays.toString(data); }
}
