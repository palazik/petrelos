// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

/** A value at some part of the time. */
public abstract class Keyframe implements Cloneable {
    /** What it holds, all in one class: a whole number, a number, or anything else. */
    static final class Held extends Keyframe {
        float real;
        int whole;
        Object thing;

        Held(Class<?> type, float at, boolean known) {
            super(type, at, known);
        }

        public Object getValue() { return !known ? null : type == int.class ? (Object) whole : type == float.class ? (Object) real : thing; }

        public void setValue(Object value) {
            if (type == int.class) {
                if (!(value instanceof Integer)) return;
                whole = (Integer) value;
            } else if (type == float.class) {
                if (!(value instanceof Float)) return;
                real = (Float) value;
            } else {
                thing = value;
            }
            known = value != null;
        }

        public Keyframe clone() {
            Held out = new Held(type, at, known);
            out.real = real;
            out.whole = whole;
            out.thing = thing;
            out.pace = pace;
            return out;
        }
    }

    Class<?> type = Object.class;
    float at;
    boolean known;
    TimeInterpolator pace;

    public Keyframe() {}

    Keyframe(Class<?> type, float at, boolean known) {
        this.type = type;
        this.at = at;
        this.known = known;
    }

    public static Keyframe ofInt(float fraction, int value) {
        Held out = new Held(int.class, fraction, true);
        out.whole = value;
        return out;
    }

    public static Keyframe ofFloat(float fraction, float value) {
        Held out = new Held(float.class, fraction, true);
        out.real = value;
        return out;
    }

    public static Keyframe ofObject(float fraction, Object value) {
        Held out = new Held(value == null ? Object.class : value.getClass(), fraction, value != null);
        out.thing = value;
        return out;
    }

    public static Keyframe ofInt(float fraction) { return new Held(int.class, fraction, false); }
    public static Keyframe ofFloat(float fraction) { return new Held(float.class, fraction, false); }
    public static Keyframe ofObject(float fraction) { return new Held(Object.class, fraction, false); }
    public boolean hasValue() { return known; }
    public abstract Object getValue();
    public abstract void setValue(Object value);
    public float getFraction() { return at; }
    public void setFraction(float fraction) { at = fraction; }
    public TimeInterpolator getInterpolator() { return pace; }
    public void setInterpolator(TimeInterpolator pace) { this.pace = pace; }
    public Class getType() { return type; }
    public abstract Keyframe clone();
}
