// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/** Jobs of this app, for as long as it runs. */
public class JobScheduler {
    public static final int RESULT_FAILURE = 0, RESULT_SUCCESS = 1;
    private static final ArrayList<Runs> ALL = new ArrayList<>();
    private final Context context;

    JobScheduler(Context context) {
        this.context = context;
    }

    static void remove(Runs one) {
        one.cancel();
        synchronized (ALL) {
            ALL.remove(one);
        }
    }

    private static Runs find(int id) {
        synchronized (ALL) {
            for (Runs one : ALL) if (one.info.getId() == id) return one;
        }
        return null;
    }

    private void check(JobInfo job) {
        try {
            context.getPackageManager().getServiceInfo(job.getService(), 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalArgumentException("No such service " + job.getService());
        }
    }

    public int schedule(JobInfo job) {
        check(job);
        cancel(job.getId());
        Runs made = new Runs(context.getApplicationContext(), job);
        synchronized (ALL) {
            ALL.add(made);
        }
        return RESULT_SUCCESS;
    }

    public int enqueue(JobInfo job, JobWorkItem work) {
        if (job.isPersisted()) throw new IllegalArgumentException("Can't enqueue work for persisted jobs");
        Runs old = find(job.getId());
        if (old != null) {
            old.add(work);
            return RESULT_SUCCESS;
        }
        check(job);
        Runs made = new Runs(context.getApplicationContext(), job);
        made.add(work);
        synchronized (ALL) {
            ALL.add(made);
        }
        return RESULT_SUCCESS;
    }

    public void cancel(int id) {
        Runs one = find(id);
        if (one != null) remove(one);
    }

    public void cancelAll() { for (JobInfo one : getAllPendingJobs()) cancel(one.getId()); }

    public List<JobInfo> getAllPendingJobs() {
        List<JobInfo> out = new ArrayList<>();
        synchronized (ALL) {
            for (Runs one : ALL) out.add(one.info);
        }
        return out;
    }

    public JobInfo getPendingJob(int id) {
        Runs one = find(id);
        return one == null ? null : one.info;
    }

    public JobScheduler forNamespace(String name) { return this; }
    public String getNamespace() { return null; }
    public boolean canRunUserInitiatedJobs() { return true; }
}
