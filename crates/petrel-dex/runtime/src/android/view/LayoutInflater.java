// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.util.Xml;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public abstract class LayoutInflater {
    public interface Factory { View onCreateView(String name, Context context, AttributeSet attrs); }
    public interface Factory2 extends Factory { View onCreateView(View parent, String name, Context context, AttributeSet attrs); }
    public interface Filter { boolean onLoadClass(Class made); }

    private static final Class<?>[] SHAPE = {Context.class, AttributeSet.class};
    private static final int[] THEME = {attr.theme}, INCLUDE = {attr.id, attr.visibility, attr.layout_width, attr.layout_height};
    private static final HashMap<String, Constructor<? extends View>> KNOWN = new HashMap<>();

    protected final Context mContext;
    private Factory factory;
    private Factory2 factory2, privateFactory;
    private boolean set;
    private Filter filter;
    private final Object[] arguments = new Object[2];

    protected LayoutInflater(Context context) { mContext = context; }

    protected LayoutInflater(LayoutInflater other, Context context) {
        mContext = context;
        factory = other.factory;
        factory2 = other.factory2;
        privateFactory = other.privateFactory;
        filter = other.filter;
    }

    public static LayoutInflater from(Context context) {
        LayoutInflater out = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        if (out == null) throw new AssertionError("LayoutInflater not found.");
        return out;
    }

    public abstract LayoutInflater cloneInContext(Context context);
    public Context getContext() { return mContext; }
    public final Factory getFactory() { return factory; }
    public final Factory2 getFactory2() { return factory2; }

    public void setFactory(Factory one) {
        if (set) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (one == null) throw new NullPointerException("Given factory can not be null");
        set = true;
        Factory old = factory;
        factory = old == null ? one : (name, context, attrs) -> {
            View view = one.onCreateView(name, context, attrs);
            return view == null ? old.onCreateView(name, context, attrs) : view;
        };
    }

    public void setFactory2(Factory2 one) {
        if (set) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (one == null) throw new NullPointerException("Given factory can not be null");
        set = true;
        factory = factory2 = one;
    }

    /** The activity, which makes fragments out of their tags. */
    public void petrelFactory(Factory2 one) { privateFactory = one; }
    public void setPrivateFactory(Factory2 one) { privateFactory = one; }
    public Filter getFilter() { return filter; }
    public void setFilter(Filter one) { filter = one; }

    public View inflate(int id, ViewGroup root) { return inflate(id, root, root != null); }
    public View inflate(XmlPullParser parser, ViewGroup root) { return inflate(parser, root, root != null); }

    public View inflate(int id, ViewGroup root, boolean attach) {
        String own = petrel.Host.resource(id, new int[4]);
        if (own != null && own.startsWith("@petrel/")) {
            View made = petrel.Layouts.make(own, mContext, root);
            if (made == null) throw new InflateException(own + " is not there");
            if (root == null) return made;
            if (!attach) return made;
            root.addView(made);
            return root;
        }
        XmlResourceParser parser = mContext.getResources().getLayout(id);
        try {
            return inflate(parser, root, attach);
        } catch (InflateException e) {
            String name = petrel.Host.resourceName(id);
            throw name == null || e.getMessage() != null && e.getMessage().contains(" in ") ? e : new InflateException(e.getMessage() + " in " + name, e.getCause());
        } finally {
            parser.close();
        }
    }

    public View inflate(XmlPullParser parser, ViewGroup root, boolean attach) {
        Context context = mContext;
        AttributeSet attrs = Xml.asAttributeSet(parser);
        try {
            int type = parser.getEventType();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
            if (type != XmlPullParser.START_TAG) throw new InflateException(parser.getPositionDescription() + ": No start tag found!");
            String name = parser.getName();
            if (name.equals("merge")) {
                if (root == null || !attach) throw new InflateException("<merge /> can be used only with a valid ViewGroup root and attachToRoot=true");
                fill(parser, root, context, attrs, false);
                return root;
            }
            View made = create(root, name, context, attrs, false);
            ViewGroup.LayoutParams params = root == null ? null : root.generateLayoutParams(attrs);
            if (params != null && !attach) made.setLayoutParams(params);
            fill(parser, made, made.getContext(), attrs, true);
            if (root != null && attach) root.addView(made, params);
            return root == null || !attach ? made : root;
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException(e.getMessage(), e);
        }
    }

    private void fill(XmlPullParser parser, View parent, Context context, AttributeSet attrs, boolean finish) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        for (int type = parser.next(); type != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || parser.getDepth() > depth); type = parser.next()) {
            if (type != XmlPullParser.START_TAG) continue;
            String name = parser.getName();
            if (name.equals("requestFocus")) {
                skip(parser);
                focus = parent;
            } else if (name.equals("tag")) {
                TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.id, attr.value});
                parent.setTag(a.getResourceId(0, 0), a.getText(1));
                a.recycle();
                skip(parser);
            } else if (name.equals("include")) {
                include(parser, context, parent, attrs);
            } else if (name.equals("merge")) {
                throw new InflateException("<merge /> must be the root element");
            } else {
                ViewGroup group = (ViewGroup) parent;
                View view = create(parent, name, context, attrs, false);
                ViewGroup.LayoutParams params = group.generateLayoutParams(attrs);
                fill(parser, view, view.getContext(), attrs, true);
                group.addView(view, params);
            }
        }
        if (finish) parent.onFinishInflate();
        if (focus == parent) {
            parent.requestFocus();
            focus = null;
        }
    }

    private View focus;

    private static void skip(XmlPullParser parser) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        for (int type = parser.next(); type != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || parser.getDepth() > depth); ) type = parser.next();
    }

    private void include(XmlPullParser parser, Context context, View parent, AttributeSet attrs) throws XmlPullParserException, IOException {
        if (!(parent instanceof ViewGroup)) throw new InflateException("<include /> can only be used inside of a ViewGroup");
        TypedArray t = context.obtainStyledAttributes(attrs, THEME);
        int theme = t.getResourceId(0, 0);
        t.recycle();
        if (theme != 0) context = new ContextThemeWrapper(context, theme);
        int layout = attrs.getAttributeResourceValue(null, "layout", 0);
        if (layout == 0) {
            // It may come from the theme: "?attr/…".
            String value = attrs.getAttributeValue(null, "layout");
            android.util.TypedValue out = new android.util.TypedValue();
            if (value != null && value.startsWith("?") && context.getTheme().resolveAttribute(Integer.parseInt(value.substring(1)), out, true)) layout = out.resourceId;
        }
        if (layout == 0) throw new InflateException("You must specify a layout in the include tag: <include layout=\"@layout/layoutID\" />");
        ViewGroup group = (ViewGroup) parent;
        XmlResourceParser inner = context.getResources().getLayout(layout);
        try {
            AttributeSet own = Xml.asAttributeSet(inner);
            int type = inner.next();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = inner.next();
            if (type != XmlPullParser.START_TAG) throw new InflateException(inner.getPositionDescription() + ": No start tag found!");
            if (inner.getName().equals("merge")) {
                fill(inner, parent, context, own, false);
            } else {
                View view = create(parent, inner.getName(), context, own, theme != 0);
                TypedArray a = context.obtainStyledAttributes(attrs, INCLUDE);
                int id = a.getResourceId(0, View.NO_ID), seen = a.getInt(1, -1);
                // The place of the include counts if it says how large it is.
                boolean placed = a.hasValue(2) && a.hasValue(3);
                a.recycle();
                ViewGroup.LayoutParams params = group.generateLayoutParams(placed ? attrs : own);
                view.setLayoutParams(params);
                fill(inner, view, view.getContext(), own, true);
                if (id != View.NO_ID) view.setId(id);
                if (seen >= 0) view.setVisibility(seen == 0 ? View.VISIBLE : seen == 1 ? View.INVISIBLE : View.GONE);
                group.addView(view);
            }
        } finally {
            inner.close();
        }
        skip(parser);
    }

    private View create(View parent, String name, Context context, AttributeSet attrs, boolean themed) {
        if (name.equals("view")) name = attrs.getAttributeValue(null, "class");
        if (!themed) {
            TypedArray a = context.obtainStyledAttributes(attrs, THEME);
            int theme = a.getResourceId(0, 0);
            a.recycle();
            if (theme != 0) context = new ContextThemeWrapper(context, theme);
        }
        try {
            View view = tryCreateView(parent, name, context, attrs);
            if (view == null) view = name.indexOf('.') < 0 ? onCreateView(context, parent, name, attrs) : createView(context, name, null, attrs);
            return view;
        } catch (InflateException e) {
            throw e;
        } catch (ClassNotFoundException e) {
            throw new InflateException(attrs.getPositionDescription() + ": Error inflating class " + name, e);
        }
    }

    public final View tryCreateView(View parent, String name, Context context, AttributeSet attrs) {
        if (name.equals("blink")) return new android.widget.FrameLayout(context, attrs);
        View view = factory2 != null ? factory2.onCreateView(parent, name, context, attrs) : factory != null ? factory.onCreateView(name, context, attrs) : null;
        return view == null && privateFactory != null ? privateFactory.onCreateView(parent, name, context, attrs) : view;
    }

    public final View createView(String name, String prefix, AttributeSet attrs) throws ClassNotFoundException, InflateException { return createView(mContext, name, prefix, attrs); }

    public final View createView(Context context, String name, String prefix, AttributeSet attrs) throws ClassNotFoundException, InflateException {
        String full = prefix == null ? name : prefix + name;
        Constructor<? extends View> one = KNOWN.get(full);
        try {
            if (one == null) {
                Class<? extends View> made = Class.forName(full, false, mContext.getClassLoader()).asSubclass(View.class);
                if (filter != null && !filter.onLoadClass(made)) throw new InflateException(attrs.getPositionDescription() + ": Class not allowed to be inflated " + full);
                one = made.getConstructor(SHAPE);
                one.setAccessible(true);
                KNOWN.put(full, one);
            }
            arguments[0] = context;
            arguments[1] = attrs;
            View view = one.newInstance(arguments);
            if (view instanceof ViewStub) ((ViewStub) view).setLayoutInflater(cloneInContext(context));
            return view;
        } catch (NoSuchMethodException | ClassCastException e) {
            throw new InflateException(attrs.getPositionDescription() + ": Error inflating class " + full, e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new InflateException(attrs.getPositionDescription() + ": Error inflating class " + full, e.getCause());
        } catch (IllegalAccessException | InstantiationException e) {
            throw new InflateException(attrs.getPositionDescription() + ": Error inflating class " + full, e);
        } finally {
            arguments[0] = arguments[1] = null;
        }
    }

    protected View onCreateView(String name, AttributeSet attrs) throws ClassNotFoundException { return createView(name, "android.view.", attrs); }
    protected View onCreateView(View parent, String name, AttributeSet attrs) throws ClassNotFoundException { return onCreateView(name, attrs); }
    public View onCreateView(Context context, View parent, String name, AttributeSet attrs) throws ClassNotFoundException {
        String prefix = petrel.Inflater.prefix(name);
        return prefix != null ? createView(context, name, prefix, attrs) : onCreateView(parent, name, attrs);
    }
}
