// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.database.ContentObserver;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.LinkedHashSet;

/** One job from the day it is asked for until it is done. */
final class Runs implements ServiceConnection, Runnable {
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final long LOOK_AGAIN = 20000;

    final JobInfo info;
    private final Context context;
    private final ArrayList<JobWorkItem> waiting = new ArrayList<>(), taken = new ArrayList<>();
    private final LinkedHashSet<Uri> changed = new LinkedHashSet<>();
    private final ContentObserver observer;
    private final long asked = SystemClock.elapsedRealtime();
    private long from;
    private int failures;
    private boolean bound, gone;
    private JobServiceEngine engine;
    private JobParameters now;

    Runs(Context context, JobInfo info) {
        this.context = context;
        this.info = info;
        observer = info.getTriggerContentUris() == null ? null : new ContentObserver(HANDLER) {
            public void onChange(boolean self, Uri uri) {
                changed.add(uri);
                wake(Math.max(500, info.getTriggerContentUpdateDelay()));
            }
        };
        if (observer != null) {
            for (JobInfo.TriggerContentUri one : info.getTriggerContentUris()) context.getContentResolver().registerContentObserver(one.getUri(), one.getFlags() != 0, observer);
        } else {
            wake(info.getMinLatencyMillis());
        }
    }

    boolean running() { return now != null || bound; }

    private void wake(long delay) {
        from = SystemClock.elapsedRealtime() + delay;
        HANDLER.removeCallbacks(this);
        HANDLER.postDelayed(this, delay);
    }

    private boolean expired() { return info.late() && SystemClock.elapsedRealtime() >= asked + info.getMaxExecutionDelayMillis(); }

    /** What is not known here, such as the battery, counts as not given. */
    private boolean ready() {
        if (info.isRequireCharging() || info.isRequireDeviceIdle()) return false;
        if (info.getNetworkType() == JobInfo.NETWORK_TYPE_NONE) return true;
        ConnectivityManager net = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo active = net == null ? null : net.getActiveNetworkInfo();
        if (active == null || !active.isConnected()) return false;
        return info.getNetworkType() == JobInfo.NETWORK_TYPE_ANY || info.getNetworkType() == JobInfo.NETWORK_TYPE_NOT_ROAMING || !net.isActiveNetworkMetered();
    }

    public void run() {
        if (gone || running()) return;
        if (!ready() && !expired()) {
            long next = LOOK_AGAIN;
            if (info.late()) next = Math.min(next, Math.max(1, asked + info.getMaxExecutionDelayMillis() - SystemClock.elapsedRealtime()));
            HANDLER.postDelayed(this, next);
            return;
        }
        bound = true;
        if (!context.bindService(new Intent().setComponent(info.getService()), this, Context.BIND_AUTO_CREATE)) {
            bound = false;
            JobScheduler.remove(this);
        }
    }

    public void onServiceConnected(ComponentName name, IBinder door) {
        if (gone || !(door instanceof JobServiceEngine.Door)) {
            unbind();
            JobScheduler.remove(this);
            return;
        }
        engine = ((JobServiceEngine.Door) door).engine;
        Uri[] uris = observer == null ? null : changed.toArray(new Uri[0]);
        changed.clear();
        JobParameters job = now = new JobParameters(info, this, expired(), uris);
        if (!engine.onStartJob(job)) finished(job, false);
    }

    public void onServiceDisconnected(ComponentName name) {
        bound = false;
        now = null;
    }

    private void unbind() {
        if (bound) context.unbindService(this);
        bound = false;
        engine = null;
    }

    /** Comes from any thread. */
    void finished(JobParameters job, boolean wanted) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            HANDLER.post(() -> finished(job, wanted));
            return;
        }
        if (now != job) return;
        now = null;
        unbind();
        if (gone) return;
        boolean again = wanted;
        synchronized (this) {
            // Work that was taken and never completed comes again.
            waiting.addAll(0, taken);
            taken.clear();
            again |= !waiting.isEmpty();
        }
        if (again) {
            failures++;
            long wait = info.getBackoffPolicy() == JobInfo.BACKOFF_POLICY_LINEAR ? info.getInitialBackoffMillis() * failures : info.getInitialBackoffMillis() << Math.min(failures - 1, 20);
            wake(Math.min(wait, JobInfo.MAX_BACKOFF_DELAY_MILLIS));
        } else if (info.isPeriodic()) {
            failures = 0;
            wake(info.getIntervalMillis());
        } else {
            JobScheduler.remove(this);
        }
    }

    /** It is no longer wanted. */
    void cancel() {
        gone = true;
        HANDLER.removeCallbacks(this);
        if (observer != null) context.getContentResolver().unregisterContentObserver(observer);
        JobParameters job = now;
        if (job == null) return;
        HANDLER.post(() -> {
            if (now != job || engine == null) return;
            job.stop = JobParameters.STOP_REASON_CANCELLED_BY_APP;
            engine.onStopJob(job);
            now = null;
            unbind();
        });
    }

    synchronized void add(JobWorkItem work) { waiting.add(work); }
    synchronized void takeFrom(Runs old) { synchronized (old) { waiting.addAll(old.taken); waiting.addAll(old.waiting); } }

    JobWorkItem take() {
        JobWorkItem out;
        boolean last;
        synchronized (this) {
            out = waiting.isEmpty() ? null : waiting.remove(0);
            last = out == null && taken.isEmpty();
            if (out != null) {
                out.deliveries++;
                taken.add(out);
            }
        }
        // Nothing left to do: that is the end of the job as well.
        JobParameters job = now;
        if (last && job != null) finished(job, false);
        return out;
    }

    void done(JobWorkItem work) {
        synchronized (this) {
            if (!taken.remove(work)) throw new IllegalArgumentException("Given work is not active: " + work);
        }
    }
}
