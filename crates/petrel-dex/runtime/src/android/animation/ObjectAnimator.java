// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.graphics.Path;
import android.graphics.PointF;
import android.util.Property;

public final class ObjectAnimator extends ValueAnimator {
    private Object target;
    private String name;
    private Property property;
    private boolean alone;

    public ObjectAnimator() {}

    private static ObjectAnimator of(Object target, PropertyValuesHolder... values) {
        ObjectAnimator out = new ObjectAnimator();
        out.target = target;
        out.setValues(values);
        return out;
    }

    public void setPropertyName(String name) {
        if (values != null && values.length > 0) values[0].setPropertyName(name);
        this.name = name;
        unprepare();
    }

    public void setProperty(Property property) {
        if (values != null && values.length > 0) values[0].setProperty(property);
        this.property = property;
        if (name == null) name = property.getName();
        unprepare();
    }

    public String getPropertyName() {
        if (name != null) return name;
        if (property != null) return property.getName();
        if (values == null) return null;
        StringBuilder out = new StringBuilder();
        for (PropertyValuesHolder one : values) out.append(out.length() > 0 ? "," : "").append(one.getPropertyName());
        return out.length() == 0 ? null : out.toString();
    }

    public static ObjectAnimator ofInt(Object target, String name, int... values) { return of(target, PropertyValuesHolder.ofInt(name, values)); }

    public static ObjectAnimator ofInt(Object target, String xName, String yName, Path path) {
        return of(target, PropertyValuesHolder.along(xName, null, int.class, 0, path), PropertyValuesHolder.along(yName, null, int.class, 1, path));
    }

    public static <T> ObjectAnimator ofInt(T target, Property<T, Integer> property, int... values) { return of(target, PropertyValuesHolder.ofInt(property, values)); }

    public static <T> ObjectAnimator ofInt(T target, Property<T, Integer> x, Property<T, Integer> y, Path path) {
        return of(target, PropertyValuesHolder.along(null, x, int.class, 0, path), PropertyValuesHolder.along(null, y, int.class, 1, path));
    }

    public static ObjectAnimator ofMultiInt(Object target, String name, int[][] values) { return of(target, PropertyValuesHolder.ofMultiInt(name, values)); }
    public static ObjectAnimator ofMultiInt(Object target, String name, Path path) { return of(target, PropertyValuesHolder.ofMultiInt(name, path)); }

    @SafeVarargs
    public static <T> ObjectAnimator ofMultiInt(Object target, String name, TypeConverter<T, int[]> converter, TypeEvaluator<T> evaluator, T... values) {
        return of(target, PropertyValuesHolder.ofMultiInt(name, converter, evaluator, values));
    }

    public static ObjectAnimator ofArgb(Object target, String name, int... values) {
        ObjectAnimator out = ofInt(target, name, values);
        out.setEvaluator(ArgbEvaluator.getInstance());
        return out;
    }

    public static <T> ObjectAnimator ofArgb(T target, Property<T, Integer> property, int... values) {
        ObjectAnimator out = ofInt(target, property, values);
        out.setEvaluator(ArgbEvaluator.getInstance());
        return out;
    }

    public static ObjectAnimator ofFloat(Object target, String name, float... values) { return of(target, PropertyValuesHolder.ofFloat(name, values)); }

    public static ObjectAnimator ofFloat(Object target, String xName, String yName, Path path) {
        return of(target, PropertyValuesHolder.along(xName, null, float.class, 0, path), PropertyValuesHolder.along(yName, null, float.class, 1, path));
    }

    public static <T> ObjectAnimator ofFloat(T target, Property<T, Float> property, float... values) { return of(target, PropertyValuesHolder.ofFloat(property, values)); }

    public static <T> ObjectAnimator ofFloat(T target, Property<T, Float> x, Property<T, Float> y, Path path) {
        return of(target, PropertyValuesHolder.along(null, x, float.class, 0, path), PropertyValuesHolder.along(null, y, float.class, 1, path));
    }

    public static ObjectAnimator ofMultiFloat(Object target, String name, float[][] values) { return of(target, PropertyValuesHolder.ofMultiFloat(name, values)); }
    public static ObjectAnimator ofMultiFloat(Object target, String name, Path path) { return of(target, PropertyValuesHolder.ofMultiFloat(name, path)); }

    @SafeVarargs
    public static <T> ObjectAnimator ofMultiFloat(Object target, String name, TypeConverter<T, float[]> converter, TypeEvaluator<T> evaluator, T... values) {
        return of(target, PropertyValuesHolder.ofMultiFloat(name, converter, evaluator, values));
    }

    public static ObjectAnimator ofObject(Object target, String name, TypeEvaluator evaluator, Object... values) {
        return of(target, PropertyValuesHolder.ofObject(name, evaluator, values));
    }

    public static ObjectAnimator ofObject(Object target, String name, TypeConverter<PointF, ?> converter, Path path) {
        return of(target, PropertyValuesHolder.ofObject(name, converter, path));
    }

    @SafeVarargs
    public static <T, V> ObjectAnimator ofObject(T target, Property<T, V> property, TypeEvaluator<V> evaluator, V... values) {
        return of(target, PropertyValuesHolder.ofObject(property, evaluator, values));
    }

    @SafeVarargs
    public static <T, V, P> ObjectAnimator ofObject(T target, Property<T, P> property, TypeConverter<V, P> converter, TypeEvaluator<V> evaluator, V... values) {
        return of(target, PropertyValuesHolder.ofObject(property, converter, evaluator, values));
    }

    public static <T, V> ObjectAnimator ofObject(T target, Property<T, V> property, TypeConverter<PointF, V> converter, Path path) {
        return of(target, PropertyValuesHolder.ofObject(property, converter, path));
    }

    public static ObjectAnimator ofPropertyValuesHolder(Object target, PropertyValuesHolder... values) { return of(target, values); }

    private PropertyValuesHolder first(PropertyValuesHolder one) {
        if (property != null) one.setProperty(property);
        return one;
    }

    private String called() { return name == null ? "" : name; }

    public void setIntValues(int... values) {
        if (this.values == null || this.values.length == 0) setValues(first(PropertyValuesHolder.ofInt(called(), values)));
        else super.setIntValues(values);
    }

    public void setFloatValues(float... values) {
        if (this.values == null || this.values.length == 0) setValues(first(PropertyValuesHolder.ofFloat(called(), values)));
        else super.setFloatValues(values);
    }

    public void setObjectValues(Object... values) {
        if (this.values == null || this.values.length == 0) setValues(first(PropertyValuesHolder.ofObject(called(), null, values)));
        else super.setObjectValues(values);
    }

    public void setAutoCancel(boolean on) { alone = on; }

    private boolean same(ObjectAnimator other) {
        if (!other.alone || other.target != target || values == null || other.values == null || values.length != other.values.length) return false;
        for (int i = 0; i < values.length; i++) if (!java.util.Objects.equals(values[i].getPropertyName(), other.values[i].getPropertyName())) return false;
        return true;
    }

    public void start() {
        if (alone) {
            for (Object one : Clock.get().moving.toArray()) {
                if (one != this && one instanceof ObjectAnimator && same((ObjectAnimator) one)) ((ObjectAnimator) one).cancel();
            }
        }
        super.start();
    }

    void prepare() {
        if (prepared()) return;
        if (target != null && values != null) for (PropertyValuesHolder one : values) one.setup(target);
        super.prepare();
    }

    public ObjectAnimator setDuration(long duration) {
        super.setDuration(duration);
        return this;
    }

    public Object getTarget() { return target; }

    public void setTarget(Object target) {
        if (this.target == target) return;
        if (isStarted()) cancel();
        this.target = target;
        unprepare();
    }

    public void setupStartValues() {
        prepare();
        if (target != null && values != null) for (PropertyValuesHolder one : values) one.read(target, 0);
    }

    public void setupEndValues() {
        prepare();
        if (target != null && values != null) for (PropertyValuesHolder one : values) one.read(target, -1);
    }

    void animateValue(float fraction) {
        super.animateValue(fraction);
        if (target == null || values == null) return;
        for (int i = 0; i < values.length; i++) values[i].put(target);
    }

    public ObjectAnimator clone() { return (ObjectAnimator) super.clone(); }

    public String toString() {
        StringBuilder out = new StringBuilder("ObjectAnimator@").append(Integer.toHexString(hashCode())).append(", target ").append(target);
        if (values != null) for (PropertyValuesHolder one : values) out.append("\n    ").append(one);
        return out.toString();
    }
}
