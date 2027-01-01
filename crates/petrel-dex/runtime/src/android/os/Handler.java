// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class Handler {
    public interface Callback {
        boolean handleMessage(Message message);
    }

    private final Looper looper;
    private final Callback callback;

    public Handler() {
        this((Callback) null);
    }

    public Handler(Callback callback) {
        this(Looper.myLooper(), callback);
    }

    public Handler(Looper looper) {
        this(looper, null);
    }

    public Handler(Looper looper, Callback callback) {
        if (looper == null) {
            throw new RuntimeException("Can't create handler inside thread " + Thread.currentThread() + " that has not called Looper.prepare()");
        }
        this.looper = looper;
        this.callback = callback;
    }

    public Handler(Looper looper, Callback callback, boolean async) {
        this(looper, callback);
    }

    public static Handler createAsync(Looper looper) { return new Handler(looper); }
    public static Handler createAsync(Looper looper, Callback callback) { return new Handler(looper, callback); }

    public void handleMessage(Message message) {}

    public void dispatchMessage(Message message) {
        if (message.callback != null) message.callback.run();
        else if (callback == null || !callback.handleMessage(message)) handleMessage(message);
    }

    public final Looper getLooper() { return looper; }
    public final Message obtainMessage() { return Message.obtain(this); }
    public final Message obtainMessage(int what) { return Message.obtain(this, what); }
    public final Message obtainMessage(int what, Object obj) { return Message.obtain(this, what, obj); }
    public final Message obtainMessage(int what, int arg1, int arg2) { return Message.obtain(this, what, arg1, arg2); }
    public final Message obtainMessage(int what, int arg1, int arg2, Object obj) { return Message.obtain(this, what, arg1, arg2, obj); }

    public final boolean post(Runnable task) { return postDelayed(task, 0); }
    public final boolean postAtTime(Runnable task, long when) { return sendMessageAtTime(Message.obtain(this, task), when); }
    public final boolean postAtTime(Runnable task, Object token, long when) { return sendMessageAtTime(tagged(task, token), when); }
    public final boolean postDelayed(Runnable task, long delay) { return sendMessageDelayed(Message.obtain(this, task), delay); }
    public final boolean postDelayed(Runnable task, Object token, long delay) { return sendMessageDelayed(tagged(task, token), delay); }
    public final boolean postAtFrontOfQueue(Runnable task) { return sendMessageAtFrontOfQueue(Message.obtain(this, task)); }

    private Message tagged(Runnable task, Object token) {
        Message message = Message.obtain(this, task);
        message.obj = token;
        return message;
    }

    public final boolean sendMessage(Message message) { return sendMessageDelayed(message, 0); }
    public final boolean sendEmptyMessage(int what) { return sendEmptyMessageDelayed(what, 0); }
    public final boolean sendEmptyMessageDelayed(int what, long delay) { return sendMessageDelayed(obtainMessage(what), delay); }
    public final boolean sendEmptyMessageAtTime(int what, long when) { return sendMessageAtTime(obtainMessage(what), when); }
    public final boolean sendMessageDelayed(Message message, long delay) { return sendMessageAtTime(message, SystemClock.uptimeMillis() + Math.max(0, delay)); }
    public final boolean sendMessageAtFrontOfQueue(Message message) { return sendMessageAtTime(message, 0); }

    public boolean sendMessageAtTime(Message message, long when) {
        message.target = this;
        return looper.queue.add(message, when);
    }

    public final void removeCallbacks(Runnable task) { removeCallbacks(task, null); }

    public final void removeCallbacks(Runnable task, Object token) {
        if (task == null) return;
        looper.queue.remove(one -> one.target == this && one.callback == task && (token == null || one.obj == token));
    }

    public final void removeMessages(int what) { removeMessages(what, null); }

    public final void removeMessages(int what, Object obj) {
        looper.queue.remove(one -> one.target == this && one.callback == null && one.what == what && (obj == null || one.obj == obj));
    }

    public final void removeCallbacksAndMessages(Object token) {
        looper.queue.remove(one -> one.target == this && (token == null || one.obj == token));
    }

    public final boolean hasMessages(int what) { return hasMessages(what, null); }

    public final boolean hasMessages(int what, Object obj) {
        return looper.queue.has(one -> one.target == this && one.callback == null && one.what == what && (obj == null || one.obj == obj));
    }

    public final boolean hasCallbacks(Runnable task) { return looper.queue.has(one -> one.target == this && one.callback == task); }
    public String getMessageName(Message message) { return "0x" + Integer.toHexString(message.what); }
    public String toString() { return "Handler (" + getClass().getName() + ") {" + Integer.toHexString(System.identityHashCode(this)) + "}"; }
}
