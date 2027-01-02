// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.net.Uri;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Hands the news of the app to the phone, which shows them if the user wants that. */
public class NotificationManager {
    public static final String ACTION_APP_BLOCK_STATE_CHANGED = "android.app.action.APP_BLOCK_STATE_CHANGED",
        ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED",
        ACTION_TOGGLE_NOTIFICATION_HANDLER_PANEL = "android.app.action.TOGGLE_NOTIFICATION_HANDLER_PANEL",
        ACTION_OPEN_NOTIFICATION_HANDLER_PANEL = "android.app.action.OPEN_NOTIFICATION_HANDLER_PANEL",
        ACTION_CLOSE_NOTIFICATION_HANDLER_PANEL = "android.app.action.CLOSE_NOTIFICATION_HANDLER_PANEL",
        EXTRA_NOTIFICATION_CHANNEL_ID = "android.app.extra.NOTIFICATION_CHANNEL_ID",
        EXTRA_NOTIFICATION_CHANNEL_GROUP_ID = "android.app.extra.NOTIFICATION_CHANNEL_GROUP_ID",
        EXTRA_BLOCKED_STATE = "android.app.extra.BLOCKED_STATE",
        ACTION_NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED",
        ACTION_AUTOMATIC_ZEN_RULE_STATUS_CHANGED = "android.app.action.AUTOMATIC_ZEN_RULE_STATUS_CHANGED",
        ACTION_ZEN_CONFIGURATION_CHANGED_INTERNAL = "android.app.action.ZEN_CONFIGURATION_CHANGED_INTERNAL",
        EXTRA_AUTOMATIC_ZEN_RULE_STATUS = "android.app.extra.AUTOMATIC_ZEN_RULE_STATUS",
        EXTRA_AUTOMATIC_ZEN_RULE_ID = "android.app.extra.AUTOMATIC_ZEN_RULE_ID",
        ACTION_EFFECTS_SUPPRESSOR_CHANGED = "android.os.action.ACTION_EFFECTS_SUPPRESSOR_CHANGED",
        ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED = "android.app.action.NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED",
        ACTION_NOTIFICATION_POLICY_CHANGED = "android.app.action.NOTIFICATION_POLICY_CHANGED",
        ACTION_CONSOLIDATED_NOTIFICATION_POLICY_CHANGED = "android.app.action.CONSOLIDATED_NOTIFICATION_POLICY_CHANGED",
        EXTRA_NOTIFICATION_POLICY = "android.app.extra.NOTIFICATION_POLICY",
        ACTION_INTERRUPTION_FILTER_CHANGED = "android.app.action.INTERRUPTION_FILTER_CHANGED",
        ACTION_NOTIFICATION_LISTENER_ENABLED_CHANGED = "android.app.action.NOTIFICATION_LISTENER_ENABLED_CHANGED",
        ACTION_INTERRUPTION_FILTER_CHANGED_INTERNAL = "android.app.action.INTERRUPTION_FILTER_CHANGED_INTERNAL",
        ACTION_AUTOMATIC_ZEN_RULE = "android.app.action.AUTOMATIC_ZEN_RULE",
        EXTRA_AUTOMATIC_RULE_ID = "android.app.extra.AUTOMATIC_RULE_ID";
    public static final int INTERRUPTION_FILTER_ALL = 1, INTERRUPTION_FILTER_PRIORITY = 2, INTERRUPTION_FILTER_NONE = 3,
        INTERRUPTION_FILTER_ALARMS = 4, INTERRUPTION_FILTER_UNKNOWN = 0, IMPORTANCE_UNSPECIFIED = -1000,
        IMPORTANCE_NONE = 0, IMPORTANCE_MIN = 1, IMPORTANCE_LOW = 2, IMPORTANCE_DEFAULT = 3, IMPORTANCE_HIGH = 4,
        IMPORTANCE_MAX = 5, BUBBLE_PREFERENCE_NONE = 0, BUBBLE_PREFERENCE_ALL = 1, BUBBLE_PREFERENCE_SELECTED = 2;
    private static final NotificationManager ONE = new NotificationManager();

    private final LinkedHashMap<String, NotificationChannel> channels = new LinkedHashMap<>();
    private final LinkedHashMap<String, NotificationChannelGroup> groups = new LinkedHashMap<>();
    private final LinkedHashMap<String, Notification> shown = new LinkedHashMap<>();

    private NotificationManager() {}

    public static NotificationManager petrelGet() { return ONE; }

    public void notify(int id, Notification notification) { notify(null, id, notification); }

    public synchronized void notify(String tag, int id, Notification notification) {
        if (notification.getSmallIcon() == null && notification.icon == 0) throw new IllegalArgumentException("Invalid notification (no valid small icon): " + notification);
        String key = id + "|" + tag;
        Notification before = shown.put(key, notification);
        NotificationChannel channel = channels.get(String.valueOf(notification.getChannelId()));
        int importance = channel == null ? IMPORTANCE_DEFAULT : channel.getImportance();
        if (importance == IMPORTANCE_NONE) return;
        String title = word(notification, Notification.EXTRA_TITLE), text = word(notification, Notification.EXTRA_TEXT);
        if (text.isEmpty()) text = word(notification, Notification.EXTRA_BIG_TEXT);
        if (before != null && title.equals(word(before, Notification.EXTRA_TITLE)) && text.equals(word(before, Notification.EXTRA_TEXT))) return;
        boolean quiet = importance < IMPORTANCE_DEFAULT || notification.priority < Notification.PRIORITY_DEFAULT || before != null;
        petrel.Host.notice(key, title, text, quiet);
    }

    private static String word(Notification from, String name) {
        CharSequence text = from.extras.getCharSequence(name);
        return text == null ? "" : text.toString();
    }

    /** Somebody has tapped it. */
    public void petrelTapped(String key) {
        Notification one;
        synchronized (this) {
            one = shown.get(key);
            if (one != null && (one.flags & Notification.FLAG_AUTO_CANCEL) != 0) take(key);
        }
        if (one == null || one.contentIntent == null) return;
        try {
            one.contentIntent.send();
        } catch (PendingIntent.CanceledException e) {
            // Then it leads nowhere any more.
        }
    }

    private void take(String key) { if (shown.remove(key) != null) petrel.Host.withdraw(key); }


    public void cancel(int id) { cancel(null, id); }
    public synchronized void cancel(String tag, int id) { take(id + "|" + tag); }
    public synchronized void cancelAll() { for (String key : new ArrayList<>(shown.keySet())) take(key); }
    public void createNotificationChannelGroup(NotificationChannelGroup group) { groups.put(group.getId(), group); }
    public void createNotificationChannelGroups(List<NotificationChannelGroup> all) { for (NotificationChannelGroup one : all) createNotificationChannelGroup(one); }
    public void createNotificationChannel(NotificationChannel channel) { channels.put(channel.getId(), channel); }
    public void createNotificationChannels(List<NotificationChannel> all) { for (NotificationChannel one : all) createNotificationChannel(one); }
    public NotificationChannel getNotificationChannel(String id) { return channels.get(id); }
    public NotificationChannel getNotificationChannel(String id, String conversation) { return channels.get(id); }
    public List<NotificationChannel> getNotificationChannels() { return new ArrayList<>(channels.values()); }
    public void deleteNotificationChannel(String id) { channels.remove(id); }
    public NotificationChannelGroup getNotificationChannelGroup(String id) { return groups.get(id); }
    public List<NotificationChannelGroup> getNotificationChannelGroups() { return new ArrayList<>(groups.values()); }

    public void deleteNotificationChannelGroup(String id) {
        groups.remove(id);
        channels.values().removeIf(one -> id.equals(one.getGroup()));
    }

    public android.service.notification.StatusBarNotification[] getActiveNotifications() { return new android.service.notification.StatusBarNotification[0]; }
    // Whether the user wants to see them is not for the app to know.
    public boolean areNotificationsEnabled() { return true; }
    public boolean areNotificationsPaused() { return false; }
    public boolean areBubblesAllowed() { return false; }
    public boolean canNotifyAsPackage(String pack) { return false; }
    public boolean canUseFullScreenIntent() { return false; }
    public int getImportance() { return IMPORTANCE_DEFAULT; }
    public boolean isNotificationPolicyAccessGranted() { return false; }
    public boolean isNotificationListenerAccessGranted(android.content.ComponentName name) { return false; }
    public int getCurrentInterruptionFilter() { return INTERRUPTION_FILTER_ALL; }
    public void setInterruptionFilter(int filter) { throw new SecurityException("Notification policy access denied"); }
    public boolean shouldHideSilentStatusBarIcons() { return false; }
}
