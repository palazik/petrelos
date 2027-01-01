// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;

/** Does one intent after the other in a thread of its own, and ends when there are no more. */
public abstract class IntentService extends Service {
    private final String name;
    private Looper looper;
    private Handler handler;
    private boolean again;

    public IntentService(String name) {
        this.name = name;
    }

    public void setIntentRedelivery(boolean on) { again = on; }

    public void onCreate() {
        super.onCreate();
        HandlerThread thread = new HandlerThread("IntentService[" + name + "]");
        thread.start();
        looper = thread.getLooper();
        handler = new Handler(looper) {
            public void handleMessage(Message message) {
                onHandleIntent((Intent) message.obj);
                stopSelf(message.arg1);
            }
        };
    }

    public void onStart(Intent intent, int id) { handler.obtainMessage(0, id, 0, intent).sendToTarget(); }

    public int onStartCommand(Intent intent, int flags, int id) {
        onStart(intent, id);
        return again ? START_REDELIVER_INTENT : START_NOT_STICKY;
    }

    public void onDestroy() { looper.quit(); }
    public IBinder onBind(Intent intent) { return null; }
    protected abstract void onHandleIntent(Intent intent);
}
