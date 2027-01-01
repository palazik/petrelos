// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;

/** Looks for things in another thread and hands them over in the thread that made this. */
public abstract class Filter {
    public interface FilterListener {
        void onFilterComplete(int count);
    }

    /** How long to wait before a search begins. */
    public interface Delayer {
        long getPostingDelay(CharSequence constraint);
    }

    protected static class FilterResults {
        public Object values;
        public int count;

        public FilterResults() {}
    }

    private static final class Task {
        CharSequence text;
        FilterListener listener;
        FilterResults results;
    }

    private static final int SEARCH = 1, LEAVE = 2, DONE = 3;
    private static final int IDLE = 3000;

    private final Handler here;
    private final Object lock = new Object();
    private Handler worker;
    private Delayer delayer;

    public Filter() {
        Looper looper = Looper.myLooper();
        here = new Handler(looper == null ? Looper.getMainLooper() : looper) {
            @Override public void handleMessage(Message message) {
                Task task = (Task) message.obj;
                publishResults(task.text, task.results);
                if (task.listener != null) task.listener.onFilterComplete(task.results == null ? -1 : task.results.count);
            }
        };
    }

    public void setDelayer(Delayer delayer) {
        synchronized (lock) {
            this.delayer = delayer;
        }
    }

    public final void filter(CharSequence constraint) { filter(constraint, null); }

    public final void filter(CharSequence constraint, FilterListener listener) {
        synchronized (lock) {
            if (worker == null) worker = work();
            Task task = new Task();
            // The caller may go on to change its text.
            task.text = constraint == null ? null : constraint.toString();
            task.listener = listener;
            worker.removeMessages(SEARCH);
            worker.removeMessages(LEAVE);
            long wait = delayer == null ? 0 : delayer.getPostingDelay(constraint);
            worker.sendMessageDelayed(worker.obtainMessage(SEARCH, task), wait);
        }
    }

    private Handler work() {
        HandlerThread thread = new HandlerThread("Filter", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        return new Handler(thread.getLooper()) {
            @Override public void handleMessage(Message message) {
                if (message.what == LEAVE) {
                    synchronized (lock) {
                        if (worker != this || hasMessages(SEARCH)) return;
                        worker = null;
                    }
                    getLooper().quit();
                    return;
                }
                Task task = (Task) message.obj;
                try {
                    task.results = performFiltering(task.text);
                } catch (Exception e) {
                    // As in Android: a search that failed found nothing.
                    task.results = new FilterResults();
                    android.util.Log.w("Filter", "An exception occurred during performFiltering()!", e);
                }
                here.sendMessage(here.obtainMessage(DONE, task));
                synchronized (lock) {
                    sendEmptyMessageDelayed(LEAVE, IDLE);
                }
            }
        };
    }

    protected abstract FilterResults performFiltering(CharSequence constraint);
    protected abstract void publishResults(CharSequence constraint, FilterResults results);

    public CharSequence convertResultToString(Object resultValue) { return resultValue == null ? "" : resultValue.toString(); }
}
