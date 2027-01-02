// SPDX-License-Identifier: GPL-3.0-or-later
package android.service.notification;

import android.app.Notification;

public class StatusBarNotification {
    private final String pack, tag;
    private final int id;
    private final long time;
    private final Notification notification;

    public StatusBarNotification(String pack, String other, int id, String tag, int uid, int pid, int score, Notification notification, android.os.UserHandle user, long time) {
        this.pack = pack;
        this.id = id;
        this.tag = tag;
        this.notification = notification;
        this.time = time;
    }

    public String getPackageName() { return pack; }
    public int getId() { return id; }
    public String getTag() { return tag; }
    public android.os.UserHandle getUser() { return android.os.Process.myUserHandle(); }
    public boolean isGroup() { return notification.getGroup() != null; }
    public String getGroupKey() { return isGroup() ? "0|" + pack + "|g:" + notification.getGroup() : getKey(); }
    public String getKey() { return "0|" + pack + "|" + id + "|" + tag; }
    public long getPostTime() { return time; }
    public Notification getNotification() { return notification; }
    public boolean isOngoing() { return (notification.flags & Notification.FLAG_ONGOING_EVENT) != 0; }
    public boolean isClearable() { return (notification.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR)) == 0; }
}
