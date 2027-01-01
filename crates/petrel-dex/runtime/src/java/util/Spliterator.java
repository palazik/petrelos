// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Only good for going through things one after the other. */
public class Spliterator<T> {
    public static final int ORDERED = 16;

    final Iterator<? extends T> all;

    public Spliterator(Iterator<? extends T> all) {
        this.all = all;
    }

    public boolean tryAdvance(java.util.function.Consumer<? super T> action) {
        if (!all.hasNext()) return false;
        action.accept(all.next());
        return true;
    }

    public void forEachRemaining(java.util.function.Consumer<? super T> action) {
        while (all.hasNext()) action.accept(all.next());
    }
}
