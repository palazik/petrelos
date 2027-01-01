// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.StateSet;
import android.util.TypedValue;
import android.view.InflateException;
import android.view.animation.AnimationUtils;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import petrel.PathData;

public class AnimatorInflater {
    private static final int FLOAT = 0, INT = 1, PATH = 2, COLOR = 3, OPEN = 4;
    private static final int[] SET = {android.R.attr.ordering};
    private static final int[] ONE = {android.R.attr.interpolator, android.R.attr.duration, android.R.attr.startOffset, android.R.attr.repeatCount,
        android.R.attr.repeatMode, android.R.attr.valueFrom, android.R.attr.valueTo, android.R.attr.valueType};
    private static final int[] WHAT = {android.R.attr.propertyName, android.R.attr.pathData, android.R.attr.propertyXName, android.R.attr.propertyYName};
    private static final int[] HOLDER = {android.R.attr.valueFrom, android.R.attr.valueTo, android.R.attr.valueType, android.R.attr.propertyName};
    private static final int[] FRAME = {android.R.attr.value, android.R.attr.interpolator, android.R.attr.valueType, android.R.attr.fraction};
    private static final int[] ITEM = {android.R.attr.animation};

    public static Animator loadAnimator(Context context, int id) throws Resources.NotFoundException { return loadAnimator(context.getResources(), context.getTheme(), id); }
    public static Animator loadAnimator(Resources res, Resources.Theme theme, int id) throws Resources.NotFoundException { return loadAnimator(res, theme, id, 1); }

    public static Animator loadAnimator(Resources res, Resources.Theme theme, int id, float pathErrorScale) throws Resources.NotFoundException {
        String own = petrel.Motions.own(res, id);
        if (own != null) {
            Object made = petrel.Motions.make(own, null);
            if (made instanceof Animator) return (Animator) made;
            throw fail(id, null);
        }
        try (XmlResourceParser parser = res.getAnimation(id)) {
            Animator out = read(res, theme, parser);
            if (out == null) throw new XmlPullParserException("no animator");
            return out;
        } catch (XmlPullParserException | IOException e) {
            throw fail(id, e);
        }
    }

    private static Resources.NotFoundException fail(int id, Exception e) {
        return new Resources.NotFoundException("Can't load animation resource ID #0x" + Integer.toHexString(id), e);
    }

    /** What stands under here: with the first tag of a file, or inside of an item. */
    private static Animator read(Resources res, Resources.Theme theme, XmlPullParser parser) throws XmlPullParserException, IOException {
        for (int type = parser.getEventType(); type != XmlPullParser.END_DOCUMENT; type = parser.next()) {
            if (type == XmlPullParser.START_TAG) return tag(res, theme, parser);
        }
        return null;
    }

    private static boolean inner(XmlPullParser parser, int depth) throws XmlPullParserException, IOException {
        for (int type; (type = parser.next()) != XmlPullParser.END_DOCUMENT; ) {
            if (type == XmlPullParser.END_TAG && parser.getDepth() < depth) return false;
            if (type == XmlPullParser.START_TAG && parser.getDepth() == depth) return true;
        }
        return false;
    }

    private static TypedArray look(Resources res, Resources.Theme theme, AttributeSet set, int[] wanted) {
        return theme == null ? res.obtainAttributes(set, wanted) : theme.obtainStyledAttributes(set, wanted, 0, 0);
    }

    private static Animator tag(Resources res, Resources.Theme theme, XmlPullParser parser) throws XmlPullParserException, IOException {
        AttributeSet set = (AttributeSet) parser;
        switch (parser.getName()) {
            case "objectAnimator": return one(new ObjectAnimator(), res, theme, parser, set);
            case "animator": return one(new ValueAnimator(), res, theme, parser, set);
            case "set": {
                TypedArray a = look(res, theme, set, SET);
                boolean after = a.getInt(0, 0) == 1;
                a.recycle();
                ArrayList<Animator> all = new ArrayList<>();
                for (int depth = parser.getDepth() + 1; inner(parser, depth); ) all.add(tag(res, theme, parser));
                AnimatorSet out = new AnimatorSet();
                Animator[] items = all.toArray(new Animator[0]);
                if (after) out.playSequentially(items);
                else out.playTogether(items);
                return out;
            }
            default: throw new RuntimeException("Unknown animator name: " + parser.getName());
        }
    }

    private static boolean color(TypedValue value) { return value != null && value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT; }

    private static int type(TypedArray a, int index, TypedValue from, TypedValue to) {
        int type = a.getInt(index, OPEN);
        return type != OPEN ? type : color(from) || color(to) ? COLOR : FLOAT;
    }

    private static float real(TypedArray a, int index, TypedValue value) {
        return value.type == TypedValue.TYPE_DIMENSION ? a.getDimension(index, 0) : value.type == TypedValue.TYPE_FLOAT ? a.getFloat(index, 0)
            : value.type == TypedValue.TYPE_STRING ? Float.parseFloat(a.getString(index)) : a.getInt(index, 0);
    }

    private static int whole(TypedArray a, int index, TypedValue value, boolean color) {
        return value.type == TypedValue.TYPE_DIMENSION ? (int) a.getDimension(index, 0) : color ? a.getColor(index, 0)
            : value.type == TypedValue.TYPE_FLOAT ? (int) a.getFloat(index, 0) : a.getInt(index, 0);
    }

    private static PropertyValuesHolder holder(TypedArray a, int fromAt, int toAt, int typeAt, String name) {
        TypedValue from = a.peekValue(fromAt), to = a.peekValue(toAt);
        if (from == null && to == null) return null;
        int type = type(a, typeAt, from, to);
        if (type == PATH) {
            String first = a.getString(fromAt), last = a.getString(toAt);
            PathData one = first == null ? null : PathData.parse(first), two = last == null ? null : PathData.parse(last);
            if (one != null && two != null && !one.fits(two)) throw new InflateException(" Can't morph from " + first + " to " + last);
            TypeEvaluator<PathData> between = (part, x, y) -> x.to(y, part);
            return one != null && two != null ? PropertyValuesHolder.ofObject(name, between, one, two) : PropertyValuesHolder.ofObject(name, between, one != null ? one : two);
        }
        if (type == FLOAT) {
            if (from == null) return PropertyValuesHolder.ofFloat(name, real(a, toAt, to));
            return to == null ? PropertyValuesHolder.ofFloat(name, real(a, fromAt, from)) : PropertyValuesHolder.ofFloat(name, real(a, fromAt, from), real(a, toAt, to));
        }
        boolean color = type == COLOR;
        PropertyValuesHolder out = from == null ? PropertyValuesHolder.ofInt(name, whole(a, toAt, to, color))
            : to == null ? PropertyValuesHolder.ofInt(name, whole(a, fromAt, from, color))
            : PropertyValuesHolder.ofInt(name, whole(a, fromAt, from, color), whole(a, toAt, to, color));
        if (color) out.setEvaluator(ArgbEvaluator.getInstance());
        return out;
    }

    private static Animator one(ValueAnimator out, Resources res, Resources.Theme theme, XmlPullParser parser, AttributeSet set) throws XmlPullParserException, IOException {
        boolean object = out instanceof ObjectAnimator;
        String name = "", path = null, x = null, y = null;
        if (object) {
            TypedArray a = look(res, theme, set, WHAT);
            name = a.getString(0);
            path = a.getString(1);
            x = a.getString(2);
            y = a.getString(3);
            a.recycle();
        }
        TypedArray a = look(res, theme, set, ONE);
        int pace = a.getResourceId(0, 0);
        out.setDuration(a.getInt(1, 300));
        out.setStartDelay(a.getInt(2, 0));
        out.setRepeatCount(a.getInt(3, 0));
        out.setRepeatMode(a.getInt(4, ValueAnimator.RESTART));
        if (path != null) {
            if (x == null && y == null) throw new InflateException(a.getPositionDescription() + " propertyXName or propertyYName is needed for PathData");
            Path along = Path.petrelParse(path);
            Class<?> type = a.getInt(7, OPEN) == INT ? int.class : float.class;
            PropertyValuesHolder left = x == null ? null : PropertyValuesHolder.along(x, null, type, 0, along);
            PropertyValuesHolder top = y == null ? null : PropertyValuesHolder.along(y, null, type, 1, along);
            out.setValues(left == null ? new PropertyValuesHolder[] {top} : top == null ? new PropertyValuesHolder[] {left} : new PropertyValuesHolder[] {left, top});
        } else {
            PropertyValuesHolder one = holder(a, 5, 6, 7, name == null ? "" : name);
            if (one != null) out.setValues(one);
        }
        a.recycle();
        if (pace != 0) out.setInterpolator(AnimationUtils.loadInterpolator(res, theme, pace));
        ArrayList<PropertyValuesHolder> more = new ArrayList<>();
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("propertyValuesHolder")) continue;
            a = look(res, theme, set, HOLDER);
            String called = a.getString(3);
            int type = a.getInt(2, OPEN);
            PropertyValuesHolder plain = holder(a, 0, 1, 2, called);
            a.recycle();
            PropertyValuesHolder framed = frames(res, theme, parser, set, called, type);
            if (framed != null || plain != null) more.add(framed != null ? framed : plain);
        }
        if (!more.isEmpty()) out.setValues(more.toArray(new PropertyValuesHolder[0]));
        return out;
    }

    private static PropertyValuesHolder frames(Resources res, Resources.Theme theme, XmlPullParser parser, AttributeSet set, String name, int type) throws XmlPullParserException, IOException {
        ArrayList<Keyframe> all = new ArrayList<>();
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("keyframe")) continue;
            TypedArray a = look(res, theme, set, FRAME);
            TypedValue value = a.peekValue(0);
            if (type == OPEN) type = type(a, 2, value, null);
            float at = a.getFloat(3, -1);
            Keyframe one = type == FLOAT ? value == null ? Keyframe.ofFloat(at) : Keyframe.ofFloat(at, real(a, 0, value))
                : value == null ? Keyframe.ofInt(at) : Keyframe.ofInt(at, whole(a, 0, value, type == COLOR));
            int pace = a.getResourceId(1, 0);
            a.recycle();
            if (pace != 0) one.setInterpolator(AnimationUtils.loadInterpolator(res, theme, pace));
            all.add(one);
        }
        int n = all.size();
        if (n == 0) return null;
        spread(all);
        Keyframe first = all.get(0), last = all.get(all.size() - 1);
        if (first.at > 0) all.add(0, empty(first, 0));
        if (last.at < 1) all.add(empty(last, 1));
        PropertyValuesHolder out = PropertyValuesHolder.ofKeyframe(name, all.toArray(new Keyframe[0]));
        if (type == COLOR) out.setEvaluator(ArgbEvaluator.getInstance());
        return out;
    }

    private static Keyframe empty(Keyframe like, float at) { return like.type == float.class ? Keyframe.ofFloat(at) : Keyframe.ofInt(at); }

    /** Those without a time stand evenly between the ones that have one. */
    private static void spread(ArrayList<Keyframe> all) {
        int n = all.size();
        if (all.get(0).at < 0) all.get(0).at = 0;
        if (all.get(n - 1).at < 0) all.get(n - 1).at = 1;
        for (int i = 1; i < n - 1; i++) {
            if (all.get(i).at >= 0) continue;
            int end = i;
            while (all.get(end).at < 0) end++;
            float from = all.get(i - 1).at, step = (all.get(end).at - from) / (end - i + 1);
            for (int k = i; k < end; k++) all.get(k).at = from + step * (k - i + 1);
        }
    }

    public static StateListAnimator loadStateListAnimator(Context context, int id) throws Resources.NotFoundException {
        Resources res = context.getResources();
        Resources.Theme theme = context.getTheme();
        try (XmlResourceParser parser = res.getAnimation(id)) {
            int type = parser.getEventType();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
            StateListAnimator out = new StateListAnimator();
            for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
                if (!parser.getName().equals("item")) continue;
                int n = 0, count = parser.getAttributeCount();
                int[] states = new int[count];
                for (int i = 0; i < count; i++) {
                    int name = parser.getAttributeNameResource(i);
                    if (name != 0 && name != android.R.attr.animation) states[n++] = parser.getAttributeBooleanValue(i, false) ? name : -name;
                }
                TypedArray a = look(res, theme, parser, ITEM);
                int inside = a.getResourceId(0, 0);
                a.recycle();
                Animator one = inside != 0 ? loadAnimator(context, inside) : null;
                if (one == null) {
                    for (int depth2 = parser.getDepth() + 1; inner(parser, depth2); ) one = tag(res, theme, parser);
                }
                if (one == null) throw new Resources.NotFoundException("animation state item must have a valid animation");
                out.addState(StateSet.trimStateSet(states, n), one);
            }
            return out;
        } catch (XmlPullParserException | IOException e) {
            throw fail(id, e);
        }
    }
}
