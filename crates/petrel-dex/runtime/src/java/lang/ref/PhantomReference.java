// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.ref;

public class PhantomReference<T> extends Reference<T> {
    public PhantomReference(T referent, ReferenceQueue<? super T> queue) {
        super(null, queue);
    }
}
