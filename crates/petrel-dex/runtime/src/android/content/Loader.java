// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.database.ContentObserver;
import android.os.Handler;
import java.io.FileDescriptor;
import java.io.PrintWriter;

public class Loader<D> {
    public final class ForceLoadContentObserver extends ContentObserver {
        public ForceLoadContentObserver() {
            super(new Handler());
        }

        public boolean deliverSelfNotifications() { return true; }
        public void onChange(boolean self) { onContentChanged(); }
    }

    public interface OnLoadCompleteListener<D> {
        void onLoadComplete(Loader<D> loader, D data);
    }

    public interface OnLoadCanceledListener<D> {
        void onLoadCanceled(Loader<D> loader);
    }

    private final Context context;
    private int id;
    private OnLoadCompleteListener<D> listener;
    private OnLoadCanceledListener<D> canceled;
    private boolean started, abandoned, reset = true, changed, processing;

    public Loader(Context context) {
        this.context = context.getApplicationContext();
    }

    public void deliverResult(D data) { if (listener != null) listener.onLoadComplete(this, data); }
    public void deliverCancellation() { if (canceled != null) canceled.onLoadCanceled(this); }
    public Context getContext() { return context; }
    public int getId() { return id; }

    public void registerListener(int id, OnLoadCompleteListener<D> listener) {
        if (this.listener != null) throw new IllegalStateException("There is already a listener registered");
        this.listener = listener;
        this.id = id;
    }

    public void unregisterListener(OnLoadCompleteListener<D> listener) {
        if (this.listener == null) throw new IllegalStateException("No listener register");
        if (this.listener != listener) throw new IllegalArgumentException("Attempting to unregister the wrong listener");
        this.listener = null;
    }

    public void registerOnLoadCanceledListener(OnLoadCanceledListener<D> listener) {
        if (canceled != null) throw new IllegalStateException("There is already a listener registered");
        canceled = listener;
    }

    public void unregisterOnLoadCanceledListener(OnLoadCanceledListener<D> listener) {
        if (canceled == null) throw new IllegalStateException("No listener register");
        if (canceled != listener) throw new IllegalArgumentException("Attempting to unregister the wrong listener");
        canceled = null;
    }

    public boolean isStarted() { return started; }
    public boolean isAbandoned() { return abandoned; }
    public boolean isReset() { return reset; }

    public final void startLoading() {
        started = true;
        reset = abandoned = false;
        onStartLoading();
    }

    protected void onStartLoading() {}
    public boolean cancelLoad() { return onCancelLoad(); }
    protected boolean onCancelLoad() { return false; }
    public void forceLoad() { onForceLoad(); }
    protected void onForceLoad() {}

    public void stopLoading() {
        started = false;
        onStopLoading();
    }

    protected void onStopLoading() {}

    public void abandon() {
        abandoned = true;
        onAbandon();
    }

    protected void onAbandon() {}

    public void reset() {
        onReset();
        reset = true;
        started = abandoned = changed = processing = false;
    }

    protected void onReset() {}

    public boolean takeContentChanged() {
        boolean was = changed;
        changed = false;
        processing |= was;
        return was;
    }

    public void commitContentChanged() { processing = false; }
    public void rollbackContentChanged() { if (processing) onContentChanged(); }

    public void onContentChanged() {
        if (started) forceLoad();
        else changed = true;
    }

    public String dataToString(D data) { return String.valueOf(data); }
    public String toString() { return getClass().getSimpleName() + "{id=" + id + "}"; }
    public void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) { out.println(prefix + this + " mStarted=" + started); }
}
