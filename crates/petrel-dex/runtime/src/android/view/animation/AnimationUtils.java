// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.InflateException;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import petrel.Motions;

public class AnimationUtils {
    private static long locked;

    /** Not for apps: all that is drawn in one picture has the same time. */
    public static void lockAnimationClock(long time) { locked = time; }
    public static void lockAnimationClock(long time, long shown) { locked = time; }
    public static void unlockAnimationClock() { locked = 0; }
    public static long currentAnimationTimeMillis() { return locked > 0 ? locked : SystemClock.uptimeMillis(); }

    private static Resources.NotFoundException fail(int id, Exception e) {
        return new Resources.NotFoundException("Can't load animation resource ID #0x" + Integer.toHexString(id), e);
    }

    private static boolean inner(XmlPullParser parser, int depth) throws XmlPullParserException, IOException {
        for (int type; (type = parser.next()) != XmlPullParser.END_DOCUMENT; ) {
            if (type == XmlPullParser.END_TAG && parser.getDepth() < depth) return false;
            if (type == XmlPullParser.START_TAG && parser.getDepth() == depth) return true;
        }
        return false;
    }

    private static void first(XmlPullParser parser) throws XmlPullParserException, IOException {
        int type = parser.getEventType();
        while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
        if (type != XmlPullParser.START_TAG) throw new XmlPullParserException("No start tag found");
    }

    public static Animation loadAnimation(Context context, int id) throws Resources.NotFoundException {
        String own = Motions.own(context.getResources(), id);
        if (own != null) {
            Object made = Motions.make(own, context);
            if (made instanceof Animation) return (Animation) made;
            throw fail(id, null);
        }
        try (XmlResourceParser parser = context.getResources().getAnimation(id)) {
            first(parser);
            return animation(context, parser);
        } catch (XmlPullParserException | IOException e) {
            throw fail(id, e);
        }
    }

    private static Animation animation(Context context, XmlPullParser parser) throws XmlPullParserException, IOException {
        AttributeSet set = (AttributeSet) parser;
        switch (parser.getName()) {
            case "set": {
                AnimationSet out = new AnimationSet(context, set);
                for (int depth = parser.getDepth() + 1; inner(parser, depth); ) out.addAnimation(animation(context, parser));
                return out;
            }
            case "alpha": return new AlphaAnimation(context, set);
            case "scale": return new ScaleAnimation(context, set);
            case "rotate": return new RotateAnimation(context, set);
            case "translate": return new TranslateAnimation(context, set);
            case "cliprect": return new ClipRectAnimation(context, set);
            default: throw new InflateException("Unknown animation name: " + parser.getName());
        }
    }

    public static LayoutAnimationController loadLayoutAnimation(Context context, int id) throws Resources.NotFoundException {
        try (XmlResourceParser parser = context.getResources().getAnimation(id)) {
            first(parser);
            String name = parser.getName();
            if (name.equals("layoutAnimation")) return new LayoutAnimationController(context, parser);
            if (name.equals("gridLayoutAnimation")) return new GridLayoutAnimationController(context, parser);
            throw new InflateException("Unknown layout animation name: " + name);
        } catch (XmlPullParserException | IOException e) {
            throw fail(id, e);
        }
    }

    private static Animation side(boolean in, float from, float to, boolean across) {
        AnimationSet out = new AnimationSet(true);
        out.addAnimation(new AlphaAnimation(in ? 0 : 1, in ? 1 : 0));
        int part = Animation.RELATIVE_TO_SELF;
        out.addAnimation(across ? new TranslateAnimation(part, from, part, to, part, 0, part, 0) : new TranslateAnimation(part, 0, part, 0, part, from, part, to));
        out.setInterpolator(in ? new DecelerateInterpolator() : new AccelerateInterpolator());
        out.setDuration(250);
        out.setStartTime(currentAnimationTimeMillis());
        return out;
    }

    public static Animation makeInAnimation(Context context, boolean fromLeft) { return side(true, fromLeft ? -0.5f : 0.5f, 0, true); }
    public static Animation makeOutAnimation(Context context, boolean toRight) { return side(false, 0, toRight ? 0.5f : -0.5f, true); }
    public static Animation makeInChildBottomAnimation(Context context) { return side(true, 1, 0, false); }
    public static Interpolator loadInterpolator(Context context, int id) throws Resources.NotFoundException { return load(context.getResources(), context.getTheme(), id, context); }
    public static Interpolator loadInterpolator(Resources res, Resources.Theme theme, int id) throws Resources.NotFoundException { return load(res, theme, id, null); }

    private static Interpolator load(Resources res, Resources.Theme theme, int id, Context context) {
        String own = Motions.own(res, id);
        if (own != null) return Motions.pace(own);
        try (XmlResourceParser parser = res.getAnimation(id)) {
            first(parser);
            return pace(res, theme, parser, parser.getName());
        } catch (XmlPullParserException | IOException e) {
            throw fail(id, e);
        }
    }

    private static final int[] PACE = {android.R.attr.factor, android.R.attr.tension, android.R.attr.extraTension, android.R.attr.cycles,
        android.R.attr.controlX1, android.R.attr.controlY1, android.R.attr.controlX2, android.R.attr.controlY2, android.R.attr.pathData};

    /** All from one list of values, as there may be no context here. */
    private static Interpolator pace(Resources res, Resources.Theme theme, AttributeSet set, String name) {
        TypedArray a = theme == null ? res.obtainAttributes(set, PACE) : theme.obtainStyledAttributes(set, PACE, 0, 0);
        try {
            switch (name) {
                case "linearInterpolator": return new LinearInterpolator();
                case "accelerateInterpolator": return new AccelerateInterpolator(a.getFloat(0, 1));
                case "decelerateInterpolator": return new DecelerateInterpolator(a.getFloat(0, 1));
                case "accelerateDecelerateInterpolator": return new AccelerateDecelerateInterpolator();
                case "cycleInterpolator": return new CycleInterpolator(a.getFloat(3, 1));
                case "anticipateInterpolator": return new AnticipateInterpolator(a.getFloat(1, 2));
                case "overshootInterpolator": return new OvershootInterpolator(a.getFloat(1, 2));
                case "anticipateOvershootInterpolator": return new AnticipateOvershootInterpolator(a.getFloat(1, 2), a.getFloat(2, 1.5f));
                case "bounceInterpolator": return new BounceInterpolator();
                case "pathInterpolator": {
                    String path = a.getString(8);
                    if (path != null) return new PathInterpolator(android.graphics.Path.petrelParse(path));
                    if (!a.hasValue(4) || !a.hasValue(5)) throw new InflateException("pathInterpolator requires the controlX1 and controlY1 attributes");
                    return a.hasValue(6) ? new PathInterpolator(a.getFloat(4, 0), a.getFloat(5, 0), a.getFloat(6, 0), a.getFloat(7, 0))
                        : new PathInterpolator(a.getFloat(4, 0), a.getFloat(5, 0));
                }
                default: throw new InflateException("Unknown interpolator name: " + name);
            }
        } finally {
            a.recycle();
        }
    }
}
