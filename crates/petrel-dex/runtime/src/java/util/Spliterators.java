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
    public static Spliterator.OfInt emptyIntSpliterator() { return spliterator(new int[0], 0); }
    public static Spliterator.OfLong emptyLongSpliterator() { return spliterator(new long[0], 0); }
    public static Spliterator.OfDouble emptyDoubleSpliterator() { return spliterator(new double[0], 0); }
    public static Spliterator.OfInt spliterator(int[] all, int traits) { return spliterator(all, 0, all.length, traits); }
    public static Spliterator.OfLong spliterator(long[] all, int traits) { return spliterator(all, 0, all.length, traits); }
    public static Spliterator.OfDouble spliterator(double[] all, int traits) { return spliterator(all, 0, all.length, traits); }

    public static Spliterator.OfInt spliterator(int[] all, int from, int to, int traits) {
        check(all.length, from, to);
        return new Spliterator.OfInt() {
            private int at = from;
            public Spliterator.OfInt trySplit() { int start = at, middle = at + to >>> 1; if (start >= middle) return null; at = middle; return spliterator(all, start, middle, traits); }
            public long estimateSize() { return to - at; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(IntConsumer action) { if (at >= to) return false; action.accept(all[at++]); return true; }
            public Comparator<? super Integer> getComparator() { if (hasCharacteristics(SORTED)) return null; throw new IllegalStateException(); }
        };
    }

    public static Spliterator.OfLong spliterator(long[] all, int from, int to, int traits) {
        check(all.length, from, to);
        return new Spliterator.OfLong() {
            private int at = from;
            public Spliterator.OfLong trySplit() { int start = at, middle = at + to >>> 1; if (start >= middle) return null; at = middle; return spliterator(all, start, middle, traits); }
            public long estimateSize() { return to - at; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(LongConsumer action) { if (at >= to) return false; action.accept(all[at++]); return true; }
            public Comparator<? super Long> getComparator() { if (hasCharacteristics(SORTED)) return null; throw new IllegalStateException(); }
        };
    }

    public static Spliterator.OfDouble spliterator(double[] all, int from, int to, int traits) {
        check(all.length, from, to);
        return new Spliterator.OfDouble() {
            private int at = from;
            public Spliterator.OfDouble trySplit() { int start = at, middle = at + to >>> 1; if (start >= middle) return null; at = middle; return spliterator(all, start, middle, traits); }
            public long estimateSize() { return to - at; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(DoubleConsumer action) { if (at >= to) return false; action.accept(all[at++]); return true; }
            public Comparator<? super Double> getComparator() { if (hasCharacteristics(SORTED)) return null; throw new IllegalStateException(); }
        };
    }

    private static Spliterator.OfInt petrelSized(Spliterator.OfInt all, long size, int traits) {
        return new Spliterator.OfInt() {
            private long left = size;
            public Spliterator.OfInt trySplit() { return null; }
            public long estimateSize() { return left; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(IntConsumer action) { if (!all.tryAdvance(action)) return false; left--; return true; }
        };
    }

    public static Spliterator.OfInt spliterator(PrimitiveIterator.OfInt all, long size, int traits) { return petrelSized(spliteratorUnknownSize(all, traits), size, traits); }

    public static Spliterator.OfLong spliterator(PrimitiveIterator.OfLong each, long size, int traits) {
        Spliterator.OfLong all = spliteratorUnknownSize(each, traits);
        return new Spliterator.OfLong() {
            private long left = size;
            public Spliterator.OfLong trySplit() { return null; }
            public long estimateSize() { return left; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(LongConsumer action) { if (!all.tryAdvance(action)) return false; left--; return true; }
        };
    }

    public static Spliterator.OfDouble spliterator(PrimitiveIterator.OfDouble each, long size, int traits) {
        Spliterator.OfDouble all = spliteratorUnknownSize(each, traits);
        return new Spliterator.OfDouble() {
            private long left = size;
            public Spliterator.OfDouble trySplit() { return null; }
            public long estimateSize() { return left; }
            public int characteristics() { return traits | SIZED | SUBSIZED; }
            public boolean tryAdvance(DoubleConsumer action) { if (!all.tryAdvance(action)) return false; left--; return true; }
        };
    }

    public static PrimitiveIterator.OfInt iterator(Spliterator.OfInt all) {
        return new PrimitiveIterator.OfInt() {
            private int next;
            private boolean ready;
            public boolean hasNext() { return ready = ready || all.tryAdvance((IntConsumer) item -> next = item); }
            public int nextInt() { if (!hasNext()) throw new NoSuchElementException(); ready = false; return next; }
        };
    }

    public static PrimitiveIterator.OfLong iterator(Spliterator.OfLong all) {
        return new PrimitiveIterator.OfLong() {
            private long next;
            private boolean ready;
            public boolean hasNext() { return ready = ready || all.tryAdvance((LongConsumer) item -> next = item); }
            public long nextLong() { if (!hasNext()) throw new NoSuchElementException(); ready = false; return next; }
        };
    }

    public static PrimitiveIterator.OfDouble iterator(Spliterator.OfDouble all) {
        return new PrimitiveIterator.OfDouble() {
            private double next;
            private boolean ready;
            public boolean hasNext() { return ready = ready || all.tryAdvance((DoubleConsumer) item -> next = item); }
            public double nextDouble() { if (!hasNext()) throw new NoSuchElementException(); ready = false; return next; }
        };
    }

    private static void check(int length, int from, int to) {
        if (from > to) throw new ArrayIndexOutOfBoundsException("origin(" + from + ") > fence(" + to + ")");
        if (from < 0) throw new ArrayIndexOutOfBoundsException(from);
        if (to > length) throw new ArrayIndexOutOfBoundsException(to);
    }
}
