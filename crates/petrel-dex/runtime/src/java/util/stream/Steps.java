// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.function.Predicate;

/** What all kinds of streams are made of: a walk, and walks on top of it. */
final class Steps {
    private Steps() {}

    static <T> Iterator<T> filter(final Iterator<T> all, final Predicate<? super T> test) {
        return new Iterator<T>() {
            private T next;
            private boolean ready;

            public boolean hasNext() {
                while (!ready && all.hasNext()) {
                    next = all.next();
                    ready = test.test(next);
                }
                return ready;
            }

            public T next() {
                if (!hasNext()) throw new NoSuchElementException();
                ready = false;
                return next;
            }
        };
    }

    static <T, R> Iterator<R> map(final Iterator<T> all, final Function<? super T, ? extends R> change) {
        return new Iterator<R>() {
            public boolean hasNext() { return all.hasNext(); }
            public R next() { return change.apply(all.next()); }
        };
    }

    static <T, R> Iterator<R> flat(final Iterator<T> all, final Function<? super T, Iterator<R>> open) {
        return new Iterator<R>() {
            private Iterator<R> part;

            public boolean hasNext() {
                while ((part == null || !part.hasNext()) && all.hasNext()) part = open.apply(all.next());
                return part != null && part.hasNext();
            }

            public R next() {
                if (!hasNext()) throw new NoSuchElementException();
                return part.next();
            }
        };
    }

    static <T> Iterator<T> limit(final Iterator<T> all, final long count) {
        return new Iterator<T>() {
            private long left = count;

            public boolean hasNext() { return left > 0 && all.hasNext(); }

            public T next() {
                if (left-- <= 0) throw new NoSuchElementException();
                return all.next();
            }
        };
    }

    static <T> Iterator<T> skip(final Iterator<T> all, final long count) {
        return new Iterator<T>() {
            private long left = count;

            public boolean hasNext() {
                for (; left > 0 && all.hasNext(); left--) all.next();
                return all.hasNext();
            }

            public T next() {
                hasNext();
                return all.next();
            }
        };
    }

    static <T> Iterator<T> join(final Iterator<? extends T> a, final Iterator<? extends T> b) {
        return new Iterator<T>() {
            public boolean hasNext() { return a.hasNext() || b.hasNext(); }
            public T next() { return a.hasNext() ? a.next() : b.next(); }
        };
    }
}
