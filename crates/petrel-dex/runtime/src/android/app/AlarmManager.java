// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;

/** Alarms that come as long as the app runs. */
public class AlarmManager {
    public static final int RTC_WAKEUP = 0, RTC = 1, ELAPSED_REALTIME_WAKEUP = 2, ELAPSED_REALTIME = 3;
    public static final long INTERVAL_FIFTEEN_MINUTES = 900000, INTERVAL_HALF_HOUR = 1800000, INTERVAL_HOUR = 3600000, INTERVAL_HALF_DAY = 43200000, INTERVAL_DAY = 86400000;
    public static final String ACTION_NEXT_ALARM_CLOCK_CHANGED = "android.app.action.NEXT_ALARM_CLOCK_CHANGED",
        ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";

    public interface OnAlarmListener {
        void onAlarm();
    }

    public static final class AlarmClockInfo {
        private final long time;
        private final PendingIntent show;

        public AlarmClockInfo(long time, PendingIntent show) {
            this.time = time;
            this.show = show;
        }

        public long getTriggerTime() { return time; }
        public PendingIntent getShowIntent() { return show; }
    }

    private static final class Alarm implements Runnable {
        PendingIntent intent;
        OnAlarmListener listener;
        Handler handler;
        long again, due;
        AlarmClockInfo clock;

        public void run() {
            if (again > 0) {
                due += again;
                handler.postAtTime(this, Math.max(due, SystemClock.uptimeMillis() + 1));
            } else {
                synchronized (ALL) {
                    ALL.remove(this);
                }
            }
            if (listener != null) {
                listener.onAlarm();
                return;
            }
            try {
                intent.send(null, 0, new Intent().putExtra(Intent.EXTRA_ALARM_COUNT, 1));
            } catch (PendingIntent.CanceledException e) {
                cancel(intent, null);
            }
        }
    }

    private static final ArrayList<Alarm> ALL = new ArrayList<>();

    private AlarmManager() {}

    private static void cancel(PendingIntent intent, OnAlarmListener listener) {
        synchronized (ALL) {
            for (Alarm one : new ArrayList<>(ALL)) {
                if (one.intent != intent || one.listener != listener) continue;
                ALL.remove(one);
                one.handler.removeCallbacks(one);
            }
        }
    }

    private Alarm add(int type, long at, long again, PendingIntent intent, OnAlarmListener listener, Handler handler) {
        if (intent == null && listener == null) throw new IllegalArgumentException("operation is null");
        cancel(intent, listener);
        Alarm out = new Alarm();
        out.intent = intent;
        out.listener = listener;
        out.handler = handler == null ? new Handler(Looper.getMainLooper()) : handler;
        out.again = again;
        out.due = SystemClock.uptimeMillis() + Math.max(0, at - (type <= RTC ? System.currentTimeMillis() : SystemClock.elapsedRealtime()));
        synchronized (ALL) {
            ALL.add(out);
        }
        out.handler.postAtTime(out, out.due);
        return out;
    }

    public void set(int type, long at, PendingIntent intent) { add(type, at, 0, intent, null, null); }
    public void set(int type, long at, String tag, OnAlarmListener listener, Handler handler) { add(type, at, 0, null, listener, handler); }
    public void setRepeating(int type, long at, long every, PendingIntent intent) { add(type, at, Math.max(every, 1000), intent, null, null); }
    public void setInexactRepeating(int type, long at, long every, PendingIntent intent) { setRepeating(type, at, every, intent); }
    public void setWindow(int type, long at, long length, PendingIntent intent) { set(type, at, intent); }
    public void setWindow(int type, long at, long length, String tag, OnAlarmListener listener, Handler handler) { set(type, at, tag, listener, handler); }
    public void setExact(int type, long at, PendingIntent intent) { set(type, at, intent); }
    public void setExact(int type, long at, String tag, OnAlarmListener listener, Handler handler) { set(type, at, tag, listener, handler); }
    public void setAndAllowWhileIdle(int type, long at, PendingIntent intent) { set(type, at, intent); }
    public void setExactAndAllowWhileIdle(int type, long at, PendingIntent intent) { set(type, at, intent); }
    public void setAlarmClock(AlarmClockInfo info, PendingIntent intent) { add(RTC_WAKEUP, info.getTriggerTime(), 0, intent, null, null).clock = info; }
    public void cancel(PendingIntent intent) { if (intent != null) cancel(intent, null); }
    public void cancel(OnAlarmListener listener) { cancel(null, listener); }

    public void cancelAll() {
        synchronized (ALL) {
            for (Alarm one : ALL) one.handler.removeCallbacks(one);
            ALL.clear();
        }
    }

    public AlarmClockInfo getNextAlarmClock() {
        Alarm next = null;
        synchronized (ALL) {
            for (Alarm one : ALL) if (one.clock != null && (next == null || one.due < next.due)) next = one;
        }
        return next == null ? null : next.clock;
    }

    public boolean canScheduleExactAlarms() { return true; }
    public void setTime(long millis) { throw new SecurityException("setTime"); }
    public void setTimeZone(String zone) { throw new SecurityException("setTimeZone"); }
}
