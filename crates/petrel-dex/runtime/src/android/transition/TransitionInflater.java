// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.util.Xml;
import android.view.Gravity;
import android.view.InflateException;
import android.view.ViewGroup;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class TransitionInflater {
    private static final int[] TARGET = {android.R.attr.targetId, android.R.attr.excludeId, android.R.attr.targetName, android.R.attr.excludeName,
        android.R.attr.targetClass, android.R.attr.excludeClass};
    private static final int[] BETWEEN = {android.R.attr.fromScene, android.R.attr.toScene, android.R.attr.transition};

    private final Context context;

    private TransitionInflater(Context context) {
        this.context = context;
    }

    public static TransitionInflater from(Context context) { return new TransitionInflater(context); }

    /** Those that every phone has. */
    private static Transition own(int id) {
        switch (id) {
            case android.R.transition.no_transition: return new TransitionSet();
            case android.R.transition.move:
                return new TransitionSet().addTransition(new ChangeBounds()).addTransition(new ChangeTransform()).addTransition(new ChangeClipBounds()).addTransition(new ChangeImageTransform());
            case android.R.transition.fade: return new Fade();
            case android.R.transition.explode: return new Explode();
            case android.R.transition.slide_bottom: return new Slide(Gravity.BOTTOM);
            case android.R.transition.slide_top: return new Slide(Gravity.TOP);
            case android.R.transition.slide_right: return new Slide(Gravity.RIGHT);
            case android.R.transition.slide_left: return new Slide(Gravity.LEFT);
            default: return null;
        }
    }

    public Transition inflateTransition(int resource) {
        Transition own = own(resource);
        if (own != null) return own;
        XmlResourceParser in = context.getResources().getXml(resource);
        try {
            return read(in, Xml.asAttributeSet(in), null);
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException(in.getPositionDescription() + ": " + e.getMessage(), e);
        } finally {
            in.close();
        }
    }

    public TransitionManager inflateTransitionManager(int resource, ViewGroup root) {
        XmlResourceParser in = context.getResources().getXml(resource);
        try {
            AttributeSet attrs = Xml.asAttributeSet(in);
            TransitionManager out = null;
            int depth = in.getDepth(), type;
            while (((type = in.next()) != XmlPullParser.END_TAG || in.getDepth() > depth) && type != XmlPullParser.END_DOCUMENT) {
                if (type != XmlPullParser.START_TAG) continue;
                if (in.getName().equals("transitionManager")) {
                    out = new TransitionManager();
                } else if (in.getName().equals("transition") && out != null) {
                    TypedArray a = context.obtainStyledAttributes(attrs, BETWEEN);
                    int from = a.getResourceId(0, -1), to = a.getResourceId(1, -1), id = a.getResourceId(2, -1);
                    a.recycle();
                    Transition one = id >= 0 ? inflateTransition(id) : null;
                    if (one == null) continue;
                    if (to < 0) throw new RuntimeException("No toScene for transition ID " + id);
                    Scene scene = Scene.getSceneForLayout(root, to, context);
                    if (from < 0) out.setTransition(scene, one);
                    else out.setTransition(Scene.getSceneForLayout(root, from, context), scene, one);
                } else {
                    throw new RuntimeException("Unknown scene name: " + in.getName());
                }
            }
            return out;
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException(in.getPositionDescription() + ": " + e.getMessage(), e);
        } finally {
            in.close();
        }
    }

    private Transition read(XmlPullParser in, AttributeSet attrs, Transition parent) throws XmlPullParserException, IOException {
        Transition out = null;
        TransitionSet set = parent instanceof TransitionSet ? (TransitionSet) parent : null;
        int depth = in.getDepth(), type;
        while (((type = in.next()) != XmlPullParser.END_TAG || in.getDepth() > depth) && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) continue;
            Transition one = null;
            switch (in.getName()) {
                case "fade": one = new Fade(context, attrs); break;
                case "changeBounds": one = new ChangeBounds(context, attrs); break;
                case "slide": one = new Slide(context, attrs); break;
                case "explode": one = new Explode(context, attrs); break;
                case "changeImageTransform": one = new ChangeImageTransform(context, attrs); break;
                case "changeTransform": one = new ChangeTransform(context, attrs); break;
                case "changeClipBounds": one = new ChangeClipBounds(context, attrs); break;
                case "autoTransition": one = new AutoTransition(context, attrs); break;
                case "recolor": one = new TransitionSet(context, attrs); break;
                case "changeScroll": one = new ChangeScroll(context, attrs); break;
                case "transitionSet": one = new TransitionSet(context, attrs); break;
                case "transition": one = (Transition) custom(attrs, Transition.class, "transition"); break;
                case "targets": targets(in, attrs, parent); break;
                case "arcMotion": motion(parent, new ArcMotion(context, attrs)); break;
                case "pathMotion": motion(parent, (PathMotion) custom(attrs, PathMotion.class, "pathMotion")); break;
                case "patternPathMotion": motion(parent, new PatternPathMotion(context, attrs)); break;
                default: throw new RuntimeException("Unknown scene name: " + in.getName());
            }
            if (one == null) continue;
            if (!in.isEmptyElementTag()) read(in, attrs, one);
            if (set != null) set.addTransition(one);
            else if (out != null || parent != null) throw new InflateException("Could not add transition to another transition.");
            out = one;
        }
        return out;
    }

    private static void motion(Transition on, PathMotion motion) {
        if (on == null) throw new RuntimeException("Invalid use of arcMotion element");
        on.setPathMotion(motion);
    }

    private Object custom(AttributeSet attrs, Class<?> expected, String tag) {
        String name = attrs.getAttributeValue(null, "class");
        if (name == null) throw new InflateException(tag + " tag must have a 'class' attribute");
        try {
            return context.getClassLoader().loadClass(name).asSubclass(expected).getConstructor(Context.class, AttributeSet.class).newInstance(context, attrs);
        } catch (ReflectiveOperationException e) {
            throw new InflateException("Could not instantiate " + expected + " class " + name, e);
        }
    }

    private void targets(XmlPullParser in, AttributeSet attrs, Transition on) throws XmlPullParserException, IOException {
        int depth = in.getDepth(), type;
        while (((type = in.next()) != XmlPullParser.END_TAG || in.getDepth() > depth) && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) continue;
            if (!in.getName().equals("target")) throw new RuntimeException("Unknown scene name: " + in.getName());
            TypedArray a = context.obtainStyledAttributes(attrs, TARGET);
            int id = a.getResourceId(0, 0), not = a.getResourceId(1, 0);
            String name = a.getString(2), notName = a.getString(3), type1 = a.getString(4), notType = a.getString(5);
            a.recycle();
            try {
                if (id != 0) on.addTarget(id);
                else if (not != 0) on.excludeTarget(not, true);
                else if (name != null) on.addTarget(name);
                else if (notName != null) on.excludeTarget(notName, true);
                else if (notType != null) on.excludeTarget(Class.forName(notType, false, context.getClassLoader()), true);
                else if (type1 != null) on.addTarget(Class.forName(type1, false, context.getClassLoader()));
            } catch (ClassNotFoundException e) {
                throw new RuntimeException("Could not create " + (type1 != null ? type1 : notType), e);
            }
        }
    }
}
