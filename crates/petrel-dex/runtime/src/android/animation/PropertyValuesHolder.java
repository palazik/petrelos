// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PointF;
import android.util.FloatProperty;
import android.util.IntProperty;
import android.util.Log;
import android.util.Property;
import android.view.View;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import petrel.Tunable;

/** One value of something, and how it goes over time. */
public class PropertyValuesHolder implements Cloneable {
    private static final HashMap<String, Method> METHODS = new HashMap<>();
    private static HashMap<String, Property> views;

    private String name;
    protected Property mProperty;
    /** int, float, or anything else. */
    private Class<?> type;
    private Keyframe[] frames = new Keyframe[0];
    private TypeEvaluator evaluator;
    private TypeConverter converter;
    /** The setter takes all numbers of an array one by one. */
    private boolean many;
    /** Goes along this path: its left, its top, or both. */
    private PathMeasure along;
    private int side;

    private int whole;
    private float real;
    private Object thing;

    private Object known;
    private Property quick;
    private Method setter;

    private PropertyValuesHolder(String name, Property property, Class<?> type) {
        this.name = name;
        mProperty = property;
        this.type = type;
        if (property != null) this.name = property.getName();
    }

    public static PropertyValuesHolder ofInt(String name, int... values) {
        PropertyValuesHolder out = new PropertyValuesHolder(name, null, int.class);
        out.setIntValues(values);
        return out;
    }

    public static PropertyValuesHolder ofInt(Property<?, Integer> property, int... values) {
        PropertyValuesHolder out = new PropertyValuesHolder(null, property, int.class);
        out.setIntValues(values);
        return out;
    }

    public static PropertyValuesHolder ofFloat(String name, float... values) {
        PropertyValuesHolder out = new PropertyValuesHolder(name, null, float.class);
        out.setFloatValues(values);
        return out;
    }

    public static PropertyValuesHolder ofFloat(Property<?, Float> property, float... values) {
        PropertyValuesHolder out = new PropertyValuesHolder(null, property, float.class);
        out.setFloatValues(values);
        return out;
    }

    private static PropertyValuesHolder things(String name, Property property, TypeConverter converter, TypeEvaluator evaluator, Object[] values) {
        PropertyValuesHolder out = new PropertyValuesHolder(name, property, Object.class);
        out.setObjectValues(values);
        out.converter = converter;
        out.evaluator = evaluator;
        return out;
    }

    private static PropertyValuesHolder many(PropertyValuesHolder out) {
        out.many = true;
        return out;
    }

    public static PropertyValuesHolder ofMultiInt(String name, int[][] values) {
        if (values.length < 2) throw new IllegalArgumentException("At least 2 values must be supplied");
        return many(things(name, null, null, new IntArrayEvaluator(), values));
    }

    public static PropertyValuesHolder ofMultiFloat(String name, float[][] values) {
        if (values.length < 2) throw new IllegalArgumentException("At least 2 values must be supplied");
        return many(things(name, null, null, new FloatArrayEvaluator(), values));
    }

    private static final TypeConverter<PointF, int[]> WHOLES = new TypeConverter<PointF, int[]>(PointF.class, int[].class) {
        public int[] convert(PointF p) { return new int[] {Math.round(p.x), Math.round(p.y)}; }
    };
    private static final TypeConverter<PointF, float[]> REALS = new TypeConverter<PointF, float[]>(PointF.class, float[].class) {
        public float[] convert(PointF p) { return new float[] {p.x, p.y}; }
    };

    static PropertyValuesHolder along(String name, Property property, Class<?> type, int side, Path path) {
        PropertyValuesHolder out = new PropertyValuesHolder(name, property, type);
        out.along = new PathMeasure(path, false);
        out.side = side;
        return out;
    }

    private static PropertyValuesHolder points(String name, Property property, TypeConverter converter, Path path) {
        PropertyValuesHolder out = along(name, property, Object.class, 2, path);
        out.converter = converter;
        return out;
    }

    public static PropertyValuesHolder ofMultiInt(String name, Path path) { return many(points(name, null, WHOLES, path)); }
    public static PropertyValuesHolder ofMultiFloat(String name, Path path) { return many(points(name, null, REALS, path)); }

    @SafeVarargs
    public static <V> PropertyValuesHolder ofMultiInt(String name, TypeConverter<V, int[]> converter, TypeEvaluator<V> evaluator, V... values) {
        return many(things(name, null, converter, evaluator, values));
    }

    @SafeVarargs
    public static <V> PropertyValuesHolder ofMultiFloat(String name, TypeConverter<V, float[]> converter, TypeEvaluator<V> evaluator, V... values) {
        return many(things(name, null, converter, evaluator, values));
    }

    private static PropertyValuesHolder frames(String name, Property property, TypeConverter converter, TypeEvaluator evaluator, Keyframe... frames) {
        PropertyValuesHolder out = new PropertyValuesHolder(name, property, Object.class);
        out.setKeyframes(frames);
        out.converter = converter;
        out.evaluator = evaluator;
        return out;
    }

    public static <T> PropertyValuesHolder ofMultiInt(String name, TypeConverter<T, int[]> converter, TypeEvaluator<T> evaluator, Keyframe... values) {
        return many(frames(name, null, converter, evaluator, values));
    }

    public static <T> PropertyValuesHolder ofMultiFloat(String name, TypeConverter<T, float[]> converter, TypeEvaluator<T> evaluator, Keyframe... values) {
        return many(frames(name, null, converter, evaluator, values));
    }

    public static PropertyValuesHolder ofObject(String name, TypeEvaluator evaluator, Object... values) { return things(name, null, null, evaluator, values); }
    public static PropertyValuesHolder ofObject(String name, TypeConverter<PointF, ?> converter, Path path) { return points(name, null, converter, path); }

    @SafeVarargs
    public static <V> PropertyValuesHolder ofObject(Property property, TypeEvaluator<V> evaluator, V... values) { return things(null, property, null, evaluator, values); }

    @SafeVarargs
    public static <T, V> PropertyValuesHolder ofObject(Property<?, V> property, TypeConverter<T, V> converter, TypeEvaluator<T> evaluator, T... values) {
        return things(null, property, converter, evaluator, values);
    }

    public static <V> PropertyValuesHolder ofObject(Property<?, V> property, TypeConverter<PointF, V> converter, Path path) { return points(null, property, converter, path); }
    public static PropertyValuesHolder ofKeyframe(String name, Keyframe... values) { return frames(name, null, null, null, values); }
    public static PropertyValuesHolder ofKeyframe(Property property, Keyframe... values) { return frames(null, property, null, null, values); }

    private static float at(int i, int n) { return n == 1 ? 1 : (float) i / (n - 1); }

    /** A single value is where it goes; where it comes from is then asked for. */
    public void setIntValues(int... values) {
        type = int.class;
        along = null;
        int n = values.length, first = n == 1 ? 1 : 0;
        frames = new Keyframe[n + first];
        if (first == 1) frames[0] = Keyframe.ofInt(0);
        for (int i = 0; i < n; i++) frames[i + first] = Keyframe.ofInt(at(i, n), values[i]);
    }

    public void setFloatValues(float... values) {
        type = float.class;
        along = null;
        int n = values.length, first = n == 1 ? 1 : 0;
        frames = new Keyframe[n + first];
        if (first == 1) frames[0] = Keyframe.ofFloat(0);
        for (int i = 0; i < n; i++) frames[i + first] = Keyframe.ofFloat(at(i, n), values[i]);
    }

    public void setObjectValues(Object... values) {
        type = values.length == 0 || values[0] == null ? Object.class : values[0].getClass();
        along = null;
        int n = values.length, first = n == 1 ? 1 : 0;
        frames = new Keyframe[n + first];
        if (first == 1) frames[0] = Keyframe.ofObject(0);
        for (int i = 0; i < n; i++) frames[i + first] = Keyframe.ofObject(at(i, n), values[i]);
        if (evaluator == null) usual();
    }

    public void setKeyframes(Keyframe... values) {
        frames = values.clone();
        along = null;
        if (values.length == 0) return;
        type = values[0].type;
        for (Keyframe one : values) if (one.type != type && (type == int.class || type == float.class)) type = Object.class;
        if (type != int.class && type != float.class) for (Keyframe one : values) if (one.known) type = one.getValue().getClass();
    }

    private void usual() {
        if (type == Integer.class) evaluator = new IntEvaluator();
        else if (type == Float.class) evaluator = new FloatEvaluator();
    }

    public void setConverter(TypeConverter converter) { this.converter = converter; }
    public void setEvaluator(TypeEvaluator evaluator) { this.evaluator = evaluator; }

    public void setPropertyName(String name) {
        this.name = name;
        known = null;
    }

    public void setProperty(Property property) {
        mProperty = property;
        if (name == null || name.isEmpty()) name = property.getName();
        known = null;
    }

    public String getPropertyName() { return name; }
    public Class getValueType() { return converter != null ? converter.getTargetType() : type; }

    void init() {
        if (evaluator == null && type != int.class && type != float.class) usual();
    }

    /** What is not known yet is asked from the target. */
    void setup(Object target) {
        init();
        find(target);
        for (int i = 0; i < frames.length; i++) if (!frames[i].known) read(target, i);
    }

    /** Takes what the target has now as the value of one of the frames; -1 is the last one. */
    void read(Object target, int index) {
        if (frames.length == 0) return;
        Keyframe frame = frames[index < 0 ? frames.length - 1 : index];
        Object value = ask(target);
        if (value == null) {
            if (type == int.class) value = 0;
            else if (type == float.class) value = 0f;
            else return;
        }
        if (converter != null) {
            if (!(converter instanceof BidirectionalTypeConverter)) {
                throw new IllegalArgumentException("Converter " + converter.getClass().getName() + " must be a BidirectionalTypeConverter");
            }
            value = ((BidirectionalTypeConverter) converter).convertBack(value);
        }
        if (type == float.class && value instanceof Number) value = ((Number) value).floatValue();
        if (type == int.class && value instanceof Number) value = ((Number) value).intValue();
        frame.setValue(value);
    }

    private static String method(String first, String name) {
        return name == null || name.isEmpty() ? first : first + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private Object ask(Object target) {
        Property property = mProperty != null ? mProperty : quick;
        if (property != null) return property.get(target);
        if (target instanceof Tunable) return ((Tunable) target).petrelTuned(name);
        for (Class<?> from = target.getClass(); from != null; from = from.getSuperclass()) {
            try {
                Method getter = from.getDeclaredMethod(method("get", name));
                getter.setAccessible(true);
                return getter.invoke(target);
            } catch (NoSuchMethodException e) {
                // Maybe above.
            } catch (ReflectiveOperationException e) {
                break;
            }
        }
        Log.w("PropertyValuesHolder", "Method " + method("get", name) + "() not found on target class " + target.getClass());
        return null;
    }

    private static Property ofView(String name) {
        if (views == null) {
            views = new HashMap<>();
            for (Property one : new Property[] {View.ALPHA, View.TRANSLATION_X, View.TRANSLATION_Y, View.TRANSLATION_Z, View.X, View.Y, View.Z, View.ROTATION,
                View.ROTATION_X, View.ROTATION_Y, View.SCALE_X, View.SCALE_Y}) views.put(one.getName(), one);
        }
        return views.get(name);
    }

    /** How the value gets into this target. */
    private void find(Object target) {
        if (known == target) return;
        known = target;
        setter = null;
        quick = null;
        if (mProperty != null || target instanceof Tunable) return;
        if (!many && type == float.class && target instanceof View && (quick = ofView(name)) != null) return;
        String key = target.getClass().getName() + "@" + System.identityHashCode(target.getClass()) + "." + name + (many ? "[]" : "") + getValueType().getName();
        synchronized (METHODS) {
            setter = METHODS.get(key);
            if (setter == null && !METHODS.containsKey(key)) METHODS.put(key, setter = search(target.getClass()));
        }
        if (setter == null) Log.w("PropertyValuesHolder", "Method " + method("set", name) + "() with type " + getValueType() + " not found on target class " + target.getClass());
    }

    private Method search(Class<?> of) {
        String called = method("set", name);
        Class<?> wanted = getValueType();
        Class<?>[] tries = wanted == float.class || wanted == Float.class ? new Class<?>[] {float.class, Float.class, double.class, int.class, Double.class, Integer.class}
            : wanted == int.class || wanted == Integer.class ? new Class<?>[] {int.class, Integer.class, float.class, double.class, Float.class, Double.class}
            : new Class<?>[] {wanted};
        if (many) {
            Object first = along != null ? new float[2] : frames[0].getValue();
            if (along == null && converter != null) first = converter.convert(first);
            tries = new Class<?>[java.lang.reflect.Array.getLength(first)];
            Arrays.fill(tries, wanted == int[].class || first instanceof int[] ? int.class : float.class);
        }
        for (Class<?> from = of; from != null; from = from.getSuperclass()) {
            if (many) {
                Method one = one(from, called, tries);
                if (one != null) return one;
                continue;
            }
            for (Class<?> type : tries) {
                Method one = one(from, called, type);
                if (one != null) return one;
            }
        }
        if (many || wanted.isPrimitive()) return null;
        // Something that takes a more general thing.
        for (Method one : of.getMethods()) {
            if (one.getName().equals(called) && one.getParameterTypes().length == 1 && one.getParameterTypes()[0].isAssignableFrom(wanted)) return one;
        }
        return null;
    }

    private static Method one(Class<?> of, String name, Class<?>... types) {
        try {
            Method out = of.getDeclaredMethod(name, types);
            out.setAccessible(true);
            return out;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** Works out the value at a part of the time. */
    void go(float part) {
        if (along != null) {
            float[] point = new float[2];
            along.getPosTan(along.getLength() * part, point, null);
            if (side < 2) {
                real = point[side];
                whole = Math.round(real);
            } else {
                thing = new PointF(point[0], point[1]);
                if (converter != null) thing = converter.convert(thing);
            }
            return;
        }
        int n = frames.length;
        if (n == 0) return;
        int i = 1;
        if (n > 2) while (i < n - 1 && part >= frames[i].at) i++;
        Keyframe a = frames[Math.min(i, n - 1) - (n > 1 ? 1 : 0)], b = frames[Math.min(i, n - 1)];
        float from = a.at, to = b.at, p = to == from ? 1 : (part - from) / (to - from);
        if (b.pace != null) p = b.pace.getInterpolation(p);
        if (type == float.class && evaluator == null && a instanceof Keyframe.Held) {
            float x = ((Keyframe.Held) a).real, y = ((Keyframe.Held) b).real;
            real = x + p * (y - x);
        } else if (type == int.class && a instanceof Keyframe.Held && (evaluator == null || evaluator instanceof ArgbEvaluator)) {
            int x = ((Keyframe.Held) a).whole, y = ((Keyframe.Held) b).whole;
            whole = evaluator == null ? x + (int) (p * (y - x)) : ArgbEvaluator.mix(p, x, y);
        } else {
            Object x = a.getValue(), y = b.getValue(), out = evaluator == null ? p < 1 ? x : y : evaluator.evaluate(p, x, y);
            if (type == float.class) real = ((Number) out).floatValue();
            else if (type == int.class) whole = ((Number) out).intValue();
            else thing = converter == null ? out : converter.convert(out);
        }
    }

    Object value() { return type == float.class ? (Object) real : type == int.class ? (Object) whole : thing; }

    /** Gives the value to the target. */
    void put(Object target) {
        find(target);
        Property property = mProperty != null ? mProperty : quick;
        if (property != null) {
            if (type == float.class && property instanceof FloatProperty) ((FloatProperty) property).setValue(target, real);
            else if (type == int.class && property instanceof IntProperty) ((IntProperty) property).setValue(target, whole);
            else property.set(target, value());
        } else if (target instanceof Tunable) {
            if (type == float.class) ((Tunable) target).petrelTune(name, real);
            else if (type == int.class) ((Tunable) target).petrelTune(name, whole);
            else if (thing instanceof Float) ((Tunable) target).petrelTune(name, (float) (Float) thing);
            else ((Tunable) target).petrelTune(name, thing);
        } else if (setter != null) {
            call(target);
        }
    }

    private void call(Object target) {
        try {
            Object value = value();
            if (many) {
                Object[] all = new Object[java.lang.reflect.Array.getLength(value)];
                for (int i = 0; i < all.length; i++) all[i] = java.lang.reflect.Array.get(value, i);
                setter.invoke(target, all);
                return;
            }
            Class<?> takes = setter.getParameterTypes()[0];
            if (value instanceof Number && takes != value.getClass()) {
                Number number = (Number) value;
                if (takes == float.class || takes == Float.class) value = number.floatValue();
                else if (takes == int.class || takes == Integer.class) value = number.intValue();
                else if (takes == double.class || takes == Double.class) value = number.doubleValue();
            }
            setter.invoke(target, value);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Log.e("PropertyValuesHolder", e.toString(), e.getCause());
        } catch (IllegalAccessException e) {
            Log.e("PropertyValuesHolder", e.toString());
        }
    }

    public PropertyValuesHolder clone() {
        try {
            PropertyValuesHolder out = (PropertyValuesHolder) super.clone();
            out.frames = new Keyframe[frames.length];
            for (int i = 0; i < frames.length; i++) out.frames[i] = frames[i].clone();
            out.known = null;
            return out;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public String toString() {
        StringBuilder out = new StringBuilder().append(name).append(": ");
        for (Keyframe one : frames) out.append(' ').append(one.getValue());
        return out.toString();
    }
}
