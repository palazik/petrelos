// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.graphics.Bitmap;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;

public class ActivityManager {
    public static final int MOVE_TASK_WITH_HOME = 1, MOVE_TASK_NO_USER_ACTION = 2, RECENT_WITH_EXCLUDED = 1, RECENT_IGNORE_UNAVAILABLE = 2, LOCK_TASK_MODE_NONE = 0,
        LOCK_TASK_MODE_LOCKED = 1, LOCK_TASK_MODE_PINNED = 2;
    public static final String ACTION_REPORT_HEAP_LIMIT = "android.app.action.REPORT_HEAP_LIMIT", META_HOME_ALTERNATE = "android.app.home.alternate";

    public static class TaskDescription implements Parcelable {
        public static final Parcelable.Creator<TaskDescription> CREATOR = new Parcelable.Creator<TaskDescription>() {
            public TaskDescription createFromParcel(Parcel in) { return (TaskDescription) in.readValue(null); }
            public TaskDescription[] newArray(int size) { return new TaskDescription[size]; }
        };

        private final String label;
        private final Bitmap icon;
        private final int color;

        public TaskDescription(String label, int icon, int color) {
            this(label, null, color);
        }

        public TaskDescription(String label, int icon) {
            this(label, null, 0);
        }

        public TaskDescription(String label, Bitmap icon, int color) {
            if (color != 0 && color >>> 24 != 255) throw new RuntimeException("A TaskDescription's primary color should be opaque");
            this.label = label;
            this.icon = icon;
            this.color = color;
        }

        public TaskDescription(String label, Bitmap icon) {
            this(label, icon, 0);
        }

        public TaskDescription(String label) {
            this(label, null, 0);
        }

        public TaskDescription() {
            this(null, null, 0);
        }

        public TaskDescription(TaskDescription other) {
            this(other.label, other.icon, other.color);
        }

        public String getLabel() { return label; }
        public Bitmap getIcon() { return icon; }
        public int getPrimaryColor() { return color; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    }

    public static class MemoryInfo {
        public long availMem, totalMem, threshold, advertisedMem;
        public boolean lowMemory;
    }

    public static class RunningAppProcessInfo {
        public static final int IMPORTANCE_FOREGROUND = 100, IMPORTANCE_FOREGROUND_SERVICE = 125, IMPORTANCE_VISIBLE = 200, IMPORTANCE_PERCEPTIBLE_PRE_26 = 130,
            IMPORTANCE_PERCEPTIBLE = 230, IMPORTANCE_CANT_SAVE_STATE_PRE_26 = 170, IMPORTANCE_SERVICE = 300, IMPORTANCE_TOP_SLEEPING_PRE_28 = 150,
            IMPORTANCE_TOP_SLEEPING = 325, IMPORTANCE_CANT_SAVE_STATE = 350, IMPORTANCE_CACHED = 400, IMPORTANCE_BACKGROUND = 400, IMPORTANCE_EMPTY = 500,
            IMPORTANCE_GONE = 1000, REASON_UNKNOWN = 0, REASON_PROVIDER_IN_USE = 1, REASON_SERVICE_IN_USE = 2;

        public String processName;
        public int pid, uid, lastTrimLevel, importance = IMPORTANCE_FOREGROUND, lru, importanceReasonCode, importanceReasonPid;
        public String[] pkgList;
        public ComponentName importanceReasonComponent;

        public RunningAppProcessInfo() {}

        public RunningAppProcessInfo(String name, int pid, String[] packages) {
            processName = name;
            this.pid = pid;
            pkgList = packages;
        }
    }

    public static class RunningServiceInfo {
        public static final int FLAG_STARTED = 1, FLAG_FOREGROUND = 2, FLAG_SYSTEM_PROCESS = 4, FLAG_PERSISTENT_PROCESS = 8;

        public ComponentName service;
        public int pid, uid, clientCount, crashCount, flags, clientLabel;
        public String process, clientPackage;
        public boolean foreground, started;
        public long activeSince, lastActivityTime, restarting;
    }

    public static class RunningTaskInfo {
        public int id, taskId, numActivities, numRunning;
        public ComponentName baseActivity, topActivity;
        public CharSequence description;
        public Bitmap thumbnail;
    }

    public static class RecentTaskInfo {
        public int id, persistentId, affiliatedTaskId, numActivities;
        public android.content.Intent baseIntent;
        public ComponentName origActivity, baseActivity, topActivity;
        public CharSequence description;
        public TaskDescription taskDescription;
    }

    public static class ProcessErrorStateInfo {
        public static final int NO_ERROR = 0, CRASHED = 1, NOT_RESPONDING = 2;

        public int condition, pid, uid;
        public String processName, tag, shortMsg, longMsg, stackTrace;
    }

    public static class AppTask {
        public void finishAndRemoveTask() { petrel.Activities.finishAll(); }
        public RecentTaskInfo getTaskInfo() { return new RecentTaskInfo(); }
        public void moveToFront() {}
        public void startActivity(Context context, android.content.Intent intent, android.os.Bundle options) { context.startActivity(intent, options); }
        public void setExcludeFromRecents(boolean on) {}
    }

    private ActivityManager() {}

    public int getMemoryClass() { return (int) Math.max(16, Runtime.getRuntime().maxMemory() >> 20); }
    public int getLargeMemoryClass() { return getMemoryClass(); }
    public boolean isLowRamDevice() { return false; }
    public static boolean isRunningInTestHarness() { return false; }
    public static boolean isRunningInUserTestHarness() { return false; }
    public static boolean isUserAMonkey() { return false; }
    public static boolean isHighEndGfx() { return true; }
    public boolean isBackgroundRestricted() { return false; }
    public boolean isActivityStartAllowedOnDisplay(Context context, int display, android.content.Intent intent) { return true; }

    public void getMemoryInfo(MemoryInfo out) {
        Runtime runtime = Runtime.getRuntime();
        out.totalMem = out.advertisedMem = runtime.maxMemory();
        out.availMem = runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
        out.threshold = out.totalMem / 16;
        out.lowMemory = out.availMem < out.threshold;
    }

    private static RunningAppProcessInfo own() {
        RunningAppProcessInfo out = new RunningAppProcessInfo(petrel.Manifest.get().application.processName, android.os.Process.myPid(), new String[] {petrel.Manifest.get().pack});
        out.uid = android.os.Process.myUid();
        return out;
    }

    public List<RunningAppProcessInfo> getRunningAppProcesses() {
        ArrayList<RunningAppProcessInfo> out = new ArrayList<>();
        out.add(own());
        return out;
    }

    public static void getMyMemoryState(RunningAppProcessInfo out) {
        RunningAppProcessInfo own = own();
        out.processName = own.processName;
        out.pid = own.pid;
        out.uid = own.uid;
        out.pkgList = own.pkgList;
        out.importance = own.importance;
    }

    public List<RunningServiceInfo> getRunningServices(int most) {
        ArrayList<RunningServiceInfo> out = new ArrayList<>();
        for (ComponentName one : petrel.Work.running()) {
            if (out.size() >= most) break;
            RunningServiceInfo info = new RunningServiceInfo();
            info.service = one;
            info.process = petrel.Manifest.get().application.processName;
            info.pid = android.os.Process.myPid();
            info.uid = android.os.Process.myUid();
            info.started = true;
            out.add(info);
        }
        return out;
    }

    public List<RunningTaskInfo> getRunningTasks(int most) {
        ArrayList<RunningTaskInfo> out = new ArrayList<>();
        Activity top = petrel.Activities.top();
        if (top == null || most <= 0) return out;
        RunningTaskInfo info = new RunningTaskInfo();
        info.id = info.taskId = 1;
        info.topActivity = info.baseActivity = top.getComponentName();
        info.numActivities = info.numRunning = 1;
        out.add(info);
        return out;
    }

    public List<RecentTaskInfo> getRecentTasks(int most, int flags) { return new ArrayList<>(); }

    public List<AppTask> getAppTasks() {
        ArrayList<AppTask> out = new ArrayList<>();
        out.add(new AppTask());
        return out;
    }

    public List<ProcessErrorStateInfo> getProcessesInErrorState() { return null; }
    public List<ApplicationExitInfo> getHistoricalProcessExitReasons(String pack, int pid, int most) { return new ArrayList<>(); }
    public void setProcessStateSummary(byte[] state) {}
    public int getLockTaskModeState() { return LOCK_TASK_MODE_NONE; }
    public boolean isInLockTaskMode() { return false; }
    public void moveTaskToFront(int id, int flags) {}
    public void moveTaskToFront(int id, int flags, android.os.Bundle options) {}
    public void killBackgroundProcesses(String pack) {}
    public void restartPackage(String pack) {}
    public int getLauncherLargeIconDensity() { return android.content.res.Resources.getSystem().getDisplayMetrics().densityDpi; }
    public int getLauncherLargeIconSize() { return petrel.Looks.dp(48); }
    public android.util.Size getAppTaskThumbnailSize() { return new android.util.Size(petrel.Host.width() / 4, petrel.Host.height() / 4); }
    public boolean clearApplicationUserData() { return false; }

    public ConfigurationInfo getDeviceConfigurationInfo() {
        ConfigurationInfo out = new ConfigurationInfo();
        out.reqTouchScreen = android.content.res.Configuration.TOUCHSCREEN_FINGER;
        return out;
    }
}
