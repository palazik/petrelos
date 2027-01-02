// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import android.graphics.Bitmap;
import android.graphics.Movie;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.util.TypedValue;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import org.xmlpull.v1.XmlPullParserException;
import petrel.BlockParser;
import petrel.Host;
import petrel.Peer;

/**
 * What an app brings along by number. Which of several versions of a resource fits is chosen once by the
 * machine, for this screen and for the brightness that it has when the app starts.
 */
public class Resources {
    public static final int ID_NULL = 0;
    private static final int WIDTH = 4;
    private static Resources system;
    /** Pictures that are in use, by their path. */
    private static final HashMap<String, WeakReference<Drawable.ConstantState>> PICTURES = new HashMap<>();

    public static class NotFoundException extends RuntimeException {
        public NotFoundException() {}

        public NotFoundException(String text) {
            super(text);
        }

        public NotFoundException(String text, Exception cause) {
            super(text, cause);
        }
    }

    /** Values of attributes, which come from styles that were laid on each other. */
    public final class Theme {
        private final Peer peer = Host.newTheme();
        private final SparseArray<Drawable.ConstantState> pictures = new SparseArray<>();
        private final SparseArray<ColorStateList> colors = new SparseArray<>();
        private final int[] found = new int[WIDTH];

        private Theme() {}

        private void changed() {
            pictures.clear();
            colors.clear();
        }

        public void applyStyle(int style, boolean force) {
            Host.applyStyle(peer, style, force);
            changed();
        }

        public void setTo(Theme other) {
            Host.copyTheme(peer, other.peer);
            changed();
        }

        public TypedArray obtainStyledAttributes(int[] wanted) { return obtainStyledAttributes(null, wanted, 0, 0); }
        public TypedArray obtainStyledAttributes(int style, int[] wanted) { return styled(this, null, wanted, style, 0, 0); }

        public TypedArray obtainStyledAttributes(AttributeSet set, int[] wanted, int attribute, int otherwise) {
            int style = set instanceof BlockParser ? ((BlockParser) set).petrelStyle(this) : 0;
            return styled(this, set, wanted, style, attribute, otherwise);
        }

        public TypedArray resolveAttributes(int[] values, int[] attributes) { return obtainStyledAttributes(attributes); }

        public boolean resolveAttribute(int attribute, TypedValue out, boolean resolve) {
            String text = Host.themeValue(peer, attribute, resolve, found);
            if (found[0] < 0) return false;
            fill(out, found, text);
            out.sourceResourceId = 0;
            return true;
        }

        public Resources getResources() { return Resources.this; }
        public Drawable getDrawable(int id) { return Resources.this.getDrawable(id, this); }
        public int getChangingConfigurations() { return 0; }
        public void rebase() {}
        public void dump(int priority, String tag, String prefix) {}
        public int getExplicitStyle(AttributeSet set) { return set instanceof BlockParser ? ((BlockParser) set).petrelStyle(this) : 0; }
        public int[] getAttributeResolutionStack(int attribute, int style, int explicit) { return new int[] {explicit, attribute, style}; }
    }

    private final AssetManager assets;
    private final DisplayMetrics metrics = new DisplayMetrics();
    private final Configuration configuration;
    private final int[] found = new int[WIDTH];

    public Resources(AssetManager assets, DisplayMetrics metrics, Configuration configuration) {
        this.assets = assets == null ? new AssetManager() : assets;
        this.configuration = Configuration.petrelNow();
        this.metrics.setToDefaults();
        updateConfiguration(configuration, metrics);
    }

    public static Resources getSystem() {
        synchronized (PICTURES) {
            if (system == null) system = new Resources(null, null, null);
            return system;
        }
    }

    public static int petrelDensity() { return Math.round(Host.density() * 160); }

    private static String hex(int id) { return "#0x" + Integer.toHexString(id); }

    private static void fill(TypedValue out, int[] found, String text) {
        out.type = found[0] == TypedValue.TYPE_REFERENCE && found[1] == 0 ? TypedValue.TYPE_NULL : found[0];
        out.data = found[1];
        out.resourceId = found[2];
        out.density = found[3];
        out.string = text;
        out.assetCookie = text == null ? 0 : 1;
        out.changingConfigurations = 0;
    }

    /** One value, as the machine gives it. The numbers are only good until the next call. */
    private synchronized TypedValue value(int id, TypedValue out, String wanted) {
        String text = Host.resource(id, found);
        if (found[0] < 0) throw new NotFoundException(wanted + " resource ID " + hex(id));
        fill(out, found, text);
        return out;
    }

    private TypedValue value(int id, String wanted) { return value(id, new TypedValue(), wanted); }

    private NotFoundException wrong(int id, TypedValue value) {
        return new NotFoundException("Resource ID " + hex(id) + " type #0x" + Integer.toHexString(value.type) + " is not valid");
    }

    public void getValue(int id, TypedValue out, boolean resolve) { value(id, out, "").string = styled(out); }
    public void getValueForDensity(int id, int density, TypedValue out, boolean resolve) { getValue(id, out, resolve); }

    public void getValue(String name, TypedValue out, boolean resolve) {
        int id = getIdentifier(name, "string", null);
        if (id == 0) throw new NotFoundException("String resource name " + name);
        getValue(id, out, resolve);
    }

    /** The text of a value, with its tags if it has some. */
    private static CharSequence styled(TypedValue value) {
        if (value.type != TypedValue.TYPE_STRING || value.resourceId == 0 || value.resourceId >>> 24 == 1) return value.string;
        return petrel.StyledTexts.of(value.data, (String) value.string);
    }

    public CharSequence getText(int id) {
        TypedValue value = value(id, "String");
        if (value.type == TypedValue.TYPE_STRING) return styled(value);
        CharSequence text = value.coerceToString();
        if (text == null) throw new NotFoundException("String resource ID " + hex(id));
        return text;
    }

    public CharSequence getText(int id, CharSequence or) {
        try {
            return id == 0 ? or : getText(id);
        } catch (NotFoundException e) {
            return or;
        }
    }

    public String getString(int id) {
        TypedValue value = value(id, "String");
        CharSequence text = value.coerceToString();
        if (text == null) throw new NotFoundException("String resource ID " + hex(id));
        return text.toString();
    }

    public String getString(int id, Object... args) { return String.format(configuration.getLocales().get(0), getString(id), args); }

    /** The items of a list: key, kind, data and resource of each one, and their texts. */
    private static Object[] bag(int id, String wanted) {
        Object[] bag = Host.bag(id);
        if (bag == null) throw new NotFoundException(wanted + " resource ID " + hex(id));
        return bag;
    }

    public CharSequence getQuantityText(int id, int quantity) {
        Object[] bag = bag(id, "Plural");
        int[] numbers = (int[]) bag[0];
        String[] texts = (String[]) bag[1];
        // The numbers of "one" and "other". English has no more forms than that.
        int other = -1;
        for (int i = 0; i < texts.length; i++) {
            int key = numbers[1 + 4 * i];
            if (key == 0x01000006 && quantity == 1) return text(numbers, texts, i);
            if (key == 0x01000004) other = i;
        }
        if (other < 0) throw new NotFoundException("Plural resource ID " + hex(id) + " quantity=" + quantity + " item=other");
        return text(numbers, texts, other);
    }

    private static CharSequence text(int[] numbers, String[] texts, int i) {
        int kind = numbers[2 + 4 * i], resource = numbers[4 + 4 * i];
        if (kind != TypedValue.TYPE_STRING) return TypedValue.coerceToString(kind, numbers[3 + 4 * i]);
        return resource >>> 24 == 1 ? texts[i] : petrel.StyledTexts.of(numbers[3 + 4 * i], texts[i]);
    }

    public String getQuantityString(int id, int quantity) { return getQuantityText(id, quantity).toString(); }
    public String getQuantityString(int id, int quantity, Object... args) { return String.format(configuration.getLocales().get(0), getQuantityString(id, quantity), args); }

    public CharSequence[] getTextArray(int id) {
        Object[] bag = bag(id, "Text array");
        String[] texts = (String[]) bag[1];
        CharSequence[] out = new CharSequence[texts.length];
        for (int i = 0; i < out.length; i++) out[i] = text((int[]) bag[0], texts, i);
        return out;
    }

    public String[] getStringArray(int id) {
        Object[] bag = bag(id, "String array");
        int[] numbers = (int[]) bag[0];
        String[] texts = ((String[]) bag[1]).clone();
        for (int i = 0; i < texts.length; i++) if (numbers[2 + 4 * i] != TypedValue.TYPE_STRING) texts[i] = TypedValue.coerceToString(numbers[2 + 4 * i], numbers[3 + 4 * i]);
        return texts;
    }

    public int[] getIntArray(int id) {
        Object[] bag = bag(id, "Int array");
        int[] numbers = (int[]) bag[0], out = new int[((String[]) bag[1]).length];
        for (int i = 0; i < out.length; i++) out[i] = numbers[3 + 4 * i];
        return out;
    }

    public TypedArray obtainTypedArray(int id) {
        Object[] bag = bag(id, "Array");
        int[] numbers = (int[]) bag[0];
        String[] texts = (String[]) bag[1];
        int[] data = new int[texts.length * WIDTH];
        for (int i = 0; i < texts.length; i++) {
            boolean nothing = numbers[2 + 4 * i] == TypedValue.TYPE_REFERENCE && numbers[3 + 4 * i] == 0;
            data[WIDTH * i] = nothing ? TypedValue.TYPE_NULL : numbers[2 + 4 * i];
            data[WIDTH * i + 1] = numbers[3 + 4 * i];
            data[WIDTH * i + 2] = numbers[4 + 4 * i];
        }
        return new TypedArray(this, null, null, data, texts);
    }

    private int dimension(int id) {
        TypedValue value = value(id, "Dimension");
        if (value.type != TypedValue.TYPE_DIMENSION) throw wrong(id, value);
        return value.data;
    }

    public float getDimension(int id) { return TypedValue.complexToDimension(dimension(id), metrics); }
    public int getDimensionPixelOffset(int id) { return TypedValue.complexToDimensionPixelOffset(dimension(id), metrics); }
    public int getDimensionPixelSize(int id) { return TypedValue.complexToDimensionPixelSize(dimension(id), metrics); }

    public float getFraction(int id, int base, int parent) {
        TypedValue value = value(id, "Fraction");
        if (value.type != TypedValue.TYPE_FRACTION) throw wrong(id, value);
        return TypedValue.complexToFraction(value.data, base, parent);
    }

    private static boolean whole(TypedValue value) { return value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT; }

    public boolean getBoolean(int id) {
        TypedValue value = value(id, "Boolean");
        if (!whole(value)) throw wrong(id, value);
        return value.data != 0;
    }

    public int getInteger(int id) {
        TypedValue value = value(id, "Integer");
        if (!whole(value)) throw wrong(id, value);
        return value.data;
    }

    public float getFloat(int id) {
        TypedValue value = value(id, "Float");
        if (value.type != TypedValue.TYPE_FLOAT) throw wrong(id, value);
        return value.getFloat();
    }

    public int getColor(int id) { return getColor(id, null); }

    public int getColor(int id, Theme theme) {
        TypedValue value = value(id, "Color");
        if (whole(value)) return value.data;
        if (value.type != TypedValue.TYPE_STRING) throw wrong(id, value);
        return petrelColors(value, theme).getDefaultColor();
    }

    public ColorStateList getColorStateList(int id) { return getColorStateList(id, null); }
    public ColorStateList getColorStateList(int id, Theme theme) { return petrelColors(value(id, "Color"), theme); }

    /** The colours that a value stands for: one, or a file with several. */
    ColorStateList petrelColors(TypedValue value, Theme theme) {
        if (whole(value)) return ColorStateList.valueOf(value.data);
        String path = value.type == TypedValue.TYPE_STRING ? value.string.toString() : "";
        int id = value.resourceId;
        if (path.startsWith("#")) return ColorStateList.valueOf(android.graphics.Color.parseColor(path));
        if (!path.endsWith(".xml")) throw new NotFoundException("Can't find ColorStateList from " + path + " for resource ID " + hex(id));
        ColorStateList known = theme == null || id == 0 ? null : theme.colors.get(id);
        if (known != null) return known;
        try (XmlResourceParser parser = BlockParser.open(path)) {
            ColorStateList made = ColorStateList.createFromXml(this, parser, theme);
            if (theme != null && id != 0) theme.colors.put(id, made);
            return made;
        } catch (XmlPullParserException | IOException e) {
            throw new NotFoundException("File " + path + " from color state list resource ID " + hex(id), e);
        }
    }

    public Drawable getDrawable(int id) { return getDrawable(id, null); }
    public Drawable getDrawable(int id, Theme theme) { return petrelDrawable(value(id, "Drawable"), theme); }
    public Drawable getDrawableForDensity(int id, int density) { return getDrawable(id, null); }
    public Drawable getDrawableForDensity(int id, int density, Theme theme) { return getDrawable(id, theme); }

    /** The picture that a value stands for: a colour, one of our own, an XML file, or pixels. */
    Drawable petrelDrawable(TypedValue value, Theme theme) {
        if (whole(value)) return new ColorDrawable(value.data);
        int id = value.resourceId;
        if (value.type != TypedValue.TYPE_STRING) throw new NotFoundException("Resource \"" + value.string + "\" (" + hex(id) + ") is not a Drawable: " + value);
        String path = value.string.toString();
        if (path.startsWith("@petrel/")) return petrel.Pictures.make(path, this, theme);
        if (path.startsWith("#")) return new ColorDrawable(android.graphics.Color.parseColor(path));
        if (!path.endsWith(".xml")) return picture(id, path);
        Drawable.ConstantState known = theme == null || id == 0 ? null : theme.pictures.get(id);
        if (known != null) return known.newDrawable(this, theme);
        try (XmlResourceParser parser = BlockParser.open(path).petrelFrom(id)) {
            Drawable made = Drawable.createFromXml(this, parser, theme);
            Drawable.ConstantState state = made == null ? null : made.getConstantState();
            if (theme != null && id != 0 && state != null) theme.pictures.put(id, state);
            return made;
        } catch (Exception e) {
            throw new NotFoundException("Drawable " + name(id) + " with resource ID " + hex(id) + " from " + path, e);
        }
    }

    private Drawable picture(int id, String path) {
        synchronized (PICTURES) {
            WeakReference<Drawable.ConstantState> held = PICTURES.get(path);
            Drawable.ConstantState known = held == null ? null : held.get();
            if (known != null) return known.newDrawable(this);
            if (id != 0 && (path.endsWith(".gif") || path.endsWith(".webp"))) {
                byte[] bytes = Host.packed(path);
                int[] about = new int[3];
                if (bytes != null && petrel.Draw.aboutPicture(bytes, 0, bytes.length, about) != null && about[2] != 0) {
                    try {
                        return android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(this, id));
                    } catch (java.io.IOException e) {
                        // Then it is shown as a still one below, if it can be read at all.
                    }
                }
            }
            Peer pixels = petrel.Draw.readPicture(path);
            if (pixels == null) throw new NotFoundException("File " + path + " from drawable resource ID " + hex(id));
            int density = 0, target = metrics.densityDpi;
            if (id != 0) {
                int[] found = new int[WIDTH];
                Host.resource(id, found);
                density = found[3];
            }
            density = density == 0 ? 160 : density >= 0xfffe ? target : density;
            Drawable made;
            byte[] chunk = path.endsWith(".9.png") ? android.graphics.NinePatch.petrelChunk(Host.packed(path)) : null;
            if (android.graphics.NinePatch.isNinePatchChunk(chunk)) {
                // This one keeps its pixels. The drawable makes the parts larger that are not stretched.
                Bitmap bitmap = Bitmap.petrelOf(pixels, false, density);
                made = new android.graphics.drawable.NinePatchDrawable(this, new android.graphics.NinePatch(bitmap, chunk, path));
            } else {
                Bitmap bitmap = Bitmap.petrelOf(pixels, false, target);
                int width = Math.max(1, (bitmap.getWidth() * target + density / 2) / density), height = Math.max(1, (bitmap.getHeight() * target + density / 2) / density);
                if (width != bitmap.getWidth() || height != bitmap.getHeight()) {
                    bitmap = Bitmap.createScaledBitmap(bitmap, width, height, true);
                    bitmap.setDensity(target);
                }
                made = new BitmapDrawable(this, bitmap);
            }
            Drawable.ConstantState state = made.getConstantState();
            if (state != null) PICTURES.put(path, new WeakReference<>(state));
            return made;
        }
    }

    public Movie getMovie(int id) { return Movie.decodeStream(openRawResource(id)); }
    public Typeface getFont(int id) { return petrelFont(value(id, "Font")); }

    /** There is one family of letters here, so only the weight can be seen. */
    Typeface petrelFont(TypedValue value) {
        if (value.type != TypedValue.TYPE_STRING) return null;
        String path = value.string.toString();
        String name = name(value.resourceId);
        boolean bold = (name == null ? path : name).toLowerCase().matches(".*(bold|black|heavy|medium).*");
        return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    private XmlResourceParser xml(int id, String wanted) {
        TypedValue value = value(id, wanted);
        if (value.type != TypedValue.TYPE_STRING || value.string.toString().startsWith("@petrel/")) throw wrong(id, value);
        return BlockParser.open(value.string.toString()).petrelFrom(id);
    }

    public XmlResourceParser getLayout(int id) { return xml(id, "Layout"); }
    public XmlResourceParser getAnimation(int id) { return xml(id, "Animation"); }
    public XmlResourceParser getXml(int id) { return xml(id, "Xml"); }

    public InputStream openRawResource(int id) { return openRawResource(id, new TypedValue()); }

    public InputStream openRawResource(int id, TypedValue out) {
        value(id, out, "File");
        try {
            return assets.openNonAsset(String.valueOf(out.string));
        } catch (IOException e) {
            throw new NotFoundException("File " + out.string + " from resource ID " + hex(id), e);
        }
    }

    public AssetFileDescriptor openRawResourceFd(int id) {
        TypedValue value = value(id, "File");
        try {
            return assets.openNonAssetFd(String.valueOf(value.string));
        } catch (IOException e) {
            throw new NotFoundException("File " + value.string + " from resource ID " + hex(id), e);
        }
    }

    public final Theme newTheme() { return new Theme(); }
    public TypedArray obtainAttributes(AttributeSet set, int[] wanted) { return styled(null, set, wanted, 0, 0, 0); }

    /** The values of attributes, with a theme or without one. */
    public static TypedArray obtainAttributes(Resources resources, Theme theme, AttributeSet set, int[] wanted) {
        return theme == null ? resources.obtainAttributes(set, wanted) : theme.obtainStyledAttributes(set, wanted, 0, 0);
    }

    private TypedArray styled(Theme theme, AttributeSet set, int[] wanted, int style, int attribute, int otherwise) {
        BlockParser parser = set instanceof BlockParser ? (BlockParser) set : null;
        int[] data = new int[wanted.length * WIDTH];
        String[] texts = Host.styled(theme == null ? null : theme.peer, parser == null ? null : parser.petrelOwn(),
            parser == null ? null : parser.petrelWords(), style, attribute, otherwise, wanted, data);
        return new TypedArray(this, theme, set, data, texts);
    }

    public void updateConfiguration(Configuration configuration, DisplayMetrics metrics) {
        if (configuration != null) this.configuration.updateFrom(configuration);
        if (metrics != null) this.metrics.setTo(metrics);
        if (this.configuration.fontScale > 0) this.metrics.scaledDensity = this.metrics.density * this.configuration.fontScale;
    }

    /** The screen has turned: what was made for the other way is forgotten. */
    public void petrelTurned() {
        synchronized (PICTURES) {
            PICTURES.clear();
        }
        metrics.setToDefaults();
        updateConfiguration(Configuration.petrelNow(), null);
    }

    public DisplayMetrics getDisplayMetrics() { return metrics; }
    public Configuration getConfiguration() { return configuration; }
    public final AssetManager getAssets() { return assets; }

    public int getIdentifier(String name, String type, String pack) {
        if (name == null) throw new NullPointerException("name is null");
        try {
            return Integer.parseInt(name);
        } catch (NumberFormatException e) {
            // It is a name, as it should be.
        }
        int colon = name.indexOf(':');
        if (colon >= 0) {
            pack = name.substring(0, colon);
            name = name.substring(colon + 1);
        }
        if (name.indexOf('/') < 0) name = type + "/" + name;
        return "android".equals(pack) ? 0 : Host.resourceId(name);
    }

    /** Kind and name, or null. */
    private static String name(int id) { return Host.resourceName(id); }

    private static String known(int id) {
        String name = name(id);
        if (name == null) throw new NotFoundException("Unable to find resource ID " + hex(id));
        return name;
    }

    public String getResourceName(int id) { return getResourcePackageName(id) + ":" + known(id); }
    public String getResourceTypeName(int id) { return known(id).substring(0, known(id).indexOf('/')); }
    public String getResourceEntryName(int id) { return known(id).substring(known(id).indexOf('/') + 1); }

    public String getResourcePackageName(int id) {
        if (id >>> 24 == 1) return "android";
        known(id);
        return Host.info(Host.PACKAGE);
    }

    public void parseBundleExtras(XmlResourceParser parser, Bundle out) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        for (int type = parser.next(); type != XmlResourceParser.END_DOCUMENT && (type != XmlResourceParser.END_TAG || parser.getDepth() > depth); type = parser.next()) {
            if (type == XmlResourceParser.START_TAG && parser.getName().equals("extra")) parseBundleExtra("extra", parser, out);
        }
    }

    private static final int[] EXTRA = {android.R.attr.name, android.R.attr.value};

    public void parseBundleExtra(String tag, AttributeSet set, Bundle out) throws XmlPullParserException {
        TypedArray look = obtainAttributes(set, EXTRA);
        String name = look.getString(0);
        TypedValue value = look.peekValue(1);
        look.recycle();
        if (name == null) throw new XmlPullParserException("<" + tag + "> requires an android:name attribute at " + set.getPositionDescription());
        if (value == null) throw new XmlPullParserException("<" + tag + "> requires an android:value or android:resource attribute at " + set.getPositionDescription());
        if (value.type == TypedValue.TYPE_STRING) out.putCharSequence(name, value.string);
        else if (value.type == TypedValue.TYPE_INT_BOOLEAN) out.putBoolean(name, value.data != 0);
        else if (whole(value)) out.putInt(name, value.data);
        else if (value.type == TypedValue.TYPE_FLOAT) out.putFloat(name, value.getFloat());
        else throw new XmlPullParserException("<" + tag + "> only supports string, integer, float, color, and boolean at " + set.getPositionDescription());
    }

    public final void flushLayoutCache() {}
    public final void finishPreloading() {}
}
