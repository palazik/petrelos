// SPDX-License-Identifier: GPL-3.0-or-later
package android.app.job;

import android.app.Service;
import android.os.Binder;
import android.os.IBinder;

public abstract class JobServiceEngine {
    static final class Door extends Binder {
        final JobServiceEngine engine;

        Door(JobServiceEngine engine) {
            this.engine = engine;
        }
    }

    private final Door door = new Door(this);

    public JobServiceEngine(Service service) {}

    public final IBinder getBinder() { return door; }
    public abstract boolean onStartJob(JobParameters job);
    public abstract boolean onStopJob(JobParameters job);
    public void jobFinished(JobParameters job, boolean again) { job.run.finished(job, again); }
}
