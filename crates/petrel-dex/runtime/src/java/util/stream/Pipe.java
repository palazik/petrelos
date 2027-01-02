// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.PrimitiveIterator;

/** A stream: a walk that is taken once, and what has to be done when it is closed. */
abstract class Pipe<T, W extends Iterator<T>> {
    private final W all;
    private final BaseStream<?, ?> from;
    private ArrayList<Runnable> ends;
    private boolean used;

    Pipe(BaseStream<?, ?> from, W all) {
        this.from = from;
        this.all = all;
    }

    public W iterator() {
        use();
        return all;
    }

    private void use() {
        if (used) throw new IllegalStateException("stream has already been operated upon or closed");
        used = true;
    }

    final void later(Runnable action) {
        if (used) use();
        if (ends == null) ends = new ArrayList<>();
        ends.add(java.util.Objects.requireNonNull(action));
    }

    public void close() {
        used = true;
        Throwable error = null;
        try {
            if (from != null) from.close();
        } catch (Throwable e) {
            error = e;
        }
        ArrayList<Runnable> some = ends;
        ends = null;
        if (some != null) {
            for (Runnable one : some) {
                try {
                    one.run();
                } catch (Throwable e) {
                    if (error == null) error = e;
                    else if (error != e) error.addSuppressed(e);
                }
            }
        }
        if (error instanceof Error) throw (Error) error;
        if (error != null) throw (RuntimeException) error;
    }

    static final class Things<T> extends Pipe<T, Iterator<T>> implements Stream<T> {
        Things(BaseStream<?, ?> from, Iterator<T> all) { super(from, all); }
        public Stream<T> onClose(Runnable action) { later(action); return this; }
    }

    static final class Ints extends Pipe<Integer, PrimitiveIterator.OfInt> implements IntStream {
        Ints(BaseStream<?, ?> from, PrimitiveIterator.OfInt all) { super(from, all); }
        public IntStream onClose(Runnable action) { later(action); return this; }
    }

    static final class Longs extends Pipe<Long, PrimitiveIterator.OfLong> implements LongStream {
        Longs(BaseStream<?, ?> from, PrimitiveIterator.OfLong all) { super(from, all); }
        public LongStream onClose(Runnable action) { later(action); return this; }
    }

    static final class Doubles extends Pipe<Double, PrimitiveIterator.OfDouble> implements DoubleStream {
        Doubles(BaseStream<?, ?> from, PrimitiveIterator.OfDouble all) { super(from, all); }
        public DoubleStream onClose(Runnable action) { later(action); return this; }
    }
}
