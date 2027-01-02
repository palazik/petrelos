// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public final class Flow {
    private Flow() {}
    public static int defaultBufferSize() { return 256; }
    public interface Publisher<T> { void subscribe(Subscriber<? super T> who); }
    public interface Subscriber<T> { void onSubscribe(Subscription to); void onNext(T item); void onError(Throwable e); void onComplete(); }
    public interface Subscription { void request(long count); void cancel(); }
    public interface Processor<T, R> extends Subscriber<T>, Publisher<R> {}
}
