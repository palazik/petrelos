// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

/** They go through things one after the other, and only copy some of them out to be split. */
public final class Spliterators {
    private Spliterators() {}

    public static abstract class AbstractSpliterator<T> implements Spliterator<T> {
        private final long size;
        private final int traits;

        protected AbstractSpliterator(long size, int traits) {
            this.size = size;
            this.traits = traits;
        }

        public Spliterator<T> trySplit() { return null; }
        public long estimateSize() { return size; }
        public int characteristics() { return traits; }
    }

    private static class Walk<T> extends AbstractSpliterator<T> {
        final Iterator<? extends T> all;
        long left;

        Walk(Iterator<? extends T> all, long size, int traits) {
            super(size, traits);
            this.all = all;
            left = size;
        }

        public boolean tryAdvance(Consumer<? super T> action) {
            if (!all.hasNext()) return false;
            if (left != Long.MAX_VALUE) left--;
            action.accept(all.next());
            return true;
        }

        public long estimateSize() { return Math.max(0, left); }
        public Comparator<? super T> getComparator() { if (hasCharacteristics(SORTED)) return null; throw new IllegalStateException(); }
    }

    public static <T> Spliterator<T> emptySpliterator() { return new Walk<T>(Collections.<T>emptyIterator(), 0, Spliterator.SIZED | Spliterator.SUBSIZED); }
    public static <T> Spliterator<T> spliterator(Iterator<? extends T> all, long size, int traits) { return new Walk<T>(all, size, traits | Spliterator.SIZED | Spliterator.SUBSIZED); }
    public static <T> Spliterator<T> spliterator(Collection<? extends T> all, int traits) { return new Walk<T>(all.iterator(), all.size(), traits | Spliterator.SIZED | Spliterator.SUBSIZED); }
    public static <T> Spliterator<T> spliterator(Object[] all, int traits) { return spliterator((Collection<T>) Arrays.asList(all), traits); }
    public static <T> Spliterator<T> spliterator(Object[] all, int from, int to, int traits) { return spliterator((Collection<T>) Arrays.asList(all).subList(from, to), traits); }
    public static <T> Spliterator<T> spliteratorUnknownSize(Iterator<? extends T> all, int traits) { return new Walk<T>(all, Long.MAX_VALUE, traits & ~(Spliterator.SIZED | Spliterator.SUBSIZED)); }

    public static <T> Iterator<T> iterator(Spliterator<? extends T> all) {
        return new Iterator<T>() {
            private T next;
            private boolean ready;

            public boolean hasNext() {
                if (!ready) ready = all.tryAdvance(item -> next = item);
                return ready;
            }

            public T next() {
                if (!hasNext()) throw new NoSuchElementException();
                ready = false;
                return next;
            }
        };
    }

    public static Spliterator.OfInt spliteratorUnknownSize(PrimitiveIterator.OfInt all, int traits) {
        return new Spliterator.OfInt() {
            public Spliterator.OfInt trySplit() { return null; }
            public long estimateSize() { return Long.MAX_VALUE; }
            public int characteristics() { return traits & ~(SIZED | SUBSIZED); }

            public boolean tryAdvance(IntConsumer action) {
                if (!all.hasNext()) return false;
                action.accept(all.nextInt());
                return true;
            }
        };
    }

    public static Spliterator.OfLong spliteratorUnknownSize(PrimitiveIterator.OfLong all, int traits) {
        return new Spliterator.OfLong() {
            public Spliterator.OfLong trySplit() { return null; }
            public long estimateSize() { return Long.MAX_VALUE; }
            public int characteristics() { return traits & ~(SIZED | SUBSIZED); }

            public boolean tryAdvance(LongConsumer action) {
                if (!all.hasNext()) return false;
                action.accept(all.nextLong());
                return true;
            }
        };
    }

    public static Spliterator.OfDouble spliteratorUnknownSize(PrimitiveIterator.OfDouble all, int traits) {
        return new Spliterator.OfDouble() {
            public Spliterator.OfDouble trySplit() { return null; }
            public long estimateSize() { return Long.MAX_VALUE; }
            public int characteristics() { return traits & ~(SIZED | SUBSIZED); }

            public boolean tryAdvance(DoubleConsumer action) {
                if (!all.hasNext()) return false;
                action.accept(all.nextDouble());
                return true;
            }
        };
    }
}
