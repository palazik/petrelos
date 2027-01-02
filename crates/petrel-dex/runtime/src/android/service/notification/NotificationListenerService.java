// SPDX-License-Identifier: GPL-3.0-or-later
package android.service.notification;

import android.app.Notification;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import java.util.List;

/** Reads what other apps tell. PetrelOS lets no app do that, so the service is never connected. */
public abstract class NotificationListenerService extends Service {
    public static final String SERVICE_INTERFACE = "android.service.notification.NotificationListenerService", META_DATA_DEFAULT_FILTER_TYPES = "android.service.notification.default_filter_types",
        META_DATA_DISABLED_FILTER_TYPES = "android.service.notification.disabled_filter_types", META_DATA_DEFAULT_AUTOBIND = "android.service.notification.default_autobind_listenerservice";
    public static final int INTERRUPTION_FILTER_UNKNOWN = 0, INTERRUPTION_FILTER_ALL = 1, INTERRUPTION_FILTER_PRIORITY = 2, INTERRUPTION_FILTER_NONE = 3, INTERRUPTION_FILTER_ALARMS = 4,
        HINT_HOST_DISABLE_EFFECTS = 1, HINT_HOST_DISABLE_NOTIFICATION_EFFECTS = 2, HINT_HOST_DISABLE_CALL_EFFECTS = 4, REASON_CLICK = 1, REASON_CANCEL = 2, REASON_CANCEL_ALL = 3, REASON_ERROR = 4,
        REASON_APP_CANCEL = 8, REASON_APP_CANCEL_ALL = 9, REASON_LISTENER_CANCEL = 10, REASON_LISTENER_CANCEL_ALL = 11, REASON_GROUP_SUMMARY_CANCELED = 12, REASON_GROUP_OPTIMIZATION = 13,
        REASON_SNOOZED = 18, REASON_TIMEOUT = 19;

    /** How the system sorts what apps tell. */
    public static class RankingMap {
        RankingMap() {}
        public String[] getOrderedKeys() { return new String[0]; }
        public boolean getRanking(String key, Ranking out) { return false; }
    }

    public static class Ranking {
        private String key;
        public String getKey() { return key; }
        public int getRank() { return -1; }
        public boolean isAmbient() { return false; }
        public int getImportance() { return android.app.NotificationManager.IMPORTANCE_UNSPECIFIED; }
        public boolean canShowBadge() { return false; }
        public boolean isSuspended() { return false; }
    }

    public IBinder onBind(Intent intent) { return new Binder(); }
    public void onListenerConnected() {}
    public void onListenerDisconnected() {}
    public void onNotificationPosted(StatusBarNotification one) {}
    public void onNotificationPosted(StatusBarNotification one, RankingMap order) { onNotificationPosted(one); }
    public void onNotificationRemoved(StatusBarNotification one) {}
    public void onNotificationRemoved(StatusBarNotification one, RankingMap order) { onNotificationRemoved(one); }
    public void onNotificationRemoved(StatusBarNotification one, RankingMap order, int reason) { onNotificationRemoved(one, order); }
    public void onNotificationRankingUpdate(RankingMap order) {}
    public void onListenerHintsChanged(int hints) {}
    public void onInterruptionFilterChanged(int filter) {}
    public void onSilentStatusBarIconsVisibilityChanged(boolean hidden) {}
    public final void cancelNotification(String key) { refuse(); }
    public final void cancelNotification(String pack, String tag, int id) { refuse(); }
    public final void cancelNotifications(String[] keys) { refuse(); }
    public final void cancelAllNotifications() { refuse(); }
    public final void snoozeNotification(String key, long millis) { refuse(); }
    public final void setNotificationsShown(String[] keys) { refuse(); }
    public StatusBarNotification[] getActiveNotifications() { refuse(); return null; }
    public StatusBarNotification[] getActiveNotifications(String[] keys) { refuse(); return null; }
    public final StatusBarNotification[] getSnoozedNotifications() { refuse(); return null; }
    public RankingMap getCurrentRanking() { return new RankingMap(); }
    public final int getCurrentInterruptionFilter() { return INTERRUPTION_FILTER_UNKNOWN; }
    public final int getCurrentListenerHints() { return 0; }
    public final void requestInterruptionFilter(int filter) { refuse(); }
    public final void requestListenerHints(int hints) { refuse(); }
    public static void requestRebind(ComponentName name) {}
    public static void requestUnbind(ComponentName name) {}
    public final void requestUnbind() {}

    private static void refuse() { throw new SecurityException("Disallowed call from unknown notification listener"); }
}
