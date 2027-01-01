// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public abstract class BidirectionalTypeConverter<T, V> extends TypeConverter<T, V> {
    private BidirectionalTypeConverter<V, T> back;

    public BidirectionalTypeConverter(Class<T> fromClass, Class<V> toClass) {
        super(fromClass, toClass);
    }

    public abstract T convertBack(V value);

    public BidirectionalTypeConverter<V, T> invert() {
        if (back == null) {
            BidirectionalTypeConverter<T, V> first = this;
            back = new BidirectionalTypeConverter<V, T>(getTargetType(), getSourceType()) {
                public V convertBack(T value) { return first.convert(value); }
                public T convert(V value) { return first.convertBack(value); }
            };
        }
        return back;
    }
}
