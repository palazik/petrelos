// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public abstract class JobService extends Service {
    public static final String PERMISSION_BIND = "android.permission.BIND_JOB_SERVICE";
    public static final int JOB_END_NOTIFICATION_POLICY_DETACH = 0, JOB_END_NOTIFICATION_POLICY_REMOVE = 1;
    private JobServiceEngine engine;

    public final IBinder onBind(Intent intent) {
        if (engine == null) {
            engine = new JobServiceEngine(this) {
                public boolean onStartJob(JobParameters job) { return JobService.this.onStartJob(job); }
                public boolean onStopJob(JobParameters job) { return JobService.this.onStopJob(job); }
            };
        }
        return engine.getBinder();
    }

    public abstract boolean onStartJob(JobParameters job);
    public abstract boolean onStopJob(JobParameters job);
    public final void jobFinished(JobParameters job, boolean again) { engine.jobFinished(job, again); }
    public void onNetworkChanged(JobParameters job) {}
    public void setNotification(JobParameters job, int id, android.app.Notification notification, int policy) { getSystemService(android.app.NotificationManager.class).notify(id, notification); }
}
