// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import java.util.ArrayList;

public class TaskStackBuilder {
    private final Context context;
    private final ArrayList<Intent> intents = new ArrayList<>();

    private TaskStackBuilder(Context context) {
        this.context = context;
    }

    public static TaskStackBuilder create(Context context) { return new TaskStackBuilder(context); }

    public TaskStackBuilder addNextIntent(Intent intent) {
        intents.add(intent);
        return this;
    }

    public TaskStackBuilder addNextIntentWithParentStack(Intent intent) {
        ComponentName target = intent.getComponent() != null ? intent.getComponent() : intent.resolveActivity(context.getPackageManager());
        if (target != null) addParentStack(target);
        return addNextIntent(intent);
    }

    public TaskStackBuilder addParentStack(Activity source) { return addParentStack(source.getComponentName()); }
    public TaskStackBuilder addParentStack(Class<?> source) { return addParentStack(new ComponentName(context, source)); }

    public TaskStackBuilder addParentStack(ComponentName source) {
        int at = intents.size();
        ArrayList<ActivityInfo> all = petrel.Manifest.get().activities;
        ActivityInfo one = petrel.Manifest.find(all, source.getClassName());
        if (one == null) throw new IllegalArgumentException("Bad ComponentName while traversing activity parent metadata");
        while (one != null && one.parentActivityName != null) {
            ActivityInfo parent = petrel.Manifest.find(all, one.parentActivityName);
            if (parent == null) break;
            ComponentName name = new ComponentName(parent.packageName, parent.name);
            intents.add(at, parent.parentActivityName == null ? Intent.makeMainActivity(name) : new Intent().setComponent(name));
            one = parent;
        }
        return this;
    }

    public int getIntentCount() { return intents.size(); }
    public Intent editIntentAt(int index) { return intents.get(index); }
    public void startActivities() { startActivities(null); }

    public void startActivities(Bundle options) {
        if (intents.isEmpty()) throw new IllegalStateException("No intents added to TaskStackBuilder; cannot startActivities");
        context.startActivities(getIntents(), options);
    }

    public PendingIntent getPendingIntent(int request, int flags) { return getPendingIntent(request, flags, null); }

    public PendingIntent getPendingIntent(int request, int flags, Bundle options) {
        if (intents.isEmpty()) throw new IllegalStateException("No intents added to TaskStackBuilder; cannot getPendingIntent");
        return PendingIntent.getActivities(context, request, getIntents(), flags, options);
    }

    public Intent[] getIntents() {
        Intent[] out = new Intent[intents.size()];
        for (int i = 0; i < out.length; i++) out[i] = new Intent(intents.get(i));
        if (out.length > 0) out[0].addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return out;
    }
}
