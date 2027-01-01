// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

public class UiModeManager {
    public static final int DISABLE_CAR_MODE_GO_HOME = 1, ENABLE_CAR_MODE_GO_CAR_HOME = 1, ENABLE_CAR_MODE_ALLOW_SLEEP = 2, MODE_NIGHT_AUTO = 0, MODE_NIGHT_NO = 1,
        MODE_NIGHT_YES = 2, MODE_NIGHT_CUSTOM = 3;
    public static final String ACTION_ENTER_CAR_MODE = "android.app.action.ENTER_CAR_MODE", ACTION_EXIT_CAR_MODE = "android.app.action.EXIT_CAR_MODE",
        ACTION_ENTER_DESK_MODE = "android.app.action.ENTER_DESK_MODE", ACTION_EXIT_DESK_MODE = "android.app.action.EXIT_DESK_MODE",
        SEMANTIC_ACTION_CATEGORY = "android.intent.category";

    private UiModeManager() {}

    public int getCurrentModeType() { return android.content.res.Configuration.UI_MODE_TYPE_NORMAL; }
    public int getNightMode() { return petrel.Host.dark() ? MODE_NIGHT_YES : MODE_NIGHT_NO; }
    // The user says this in the settings of the phone, for all apps.
    public void setNightMode(int mode) {}
    public void setApplicationNightMode(int mode) {}
    public void enableCarMode(int flags) {}
    public void disableCarMode(int flags) {}
    public float getContrast() { return 0; }
}
