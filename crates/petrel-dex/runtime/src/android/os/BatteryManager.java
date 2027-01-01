// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class BatteryManager {
    public static final String EXTRA_LEVEL = "level", EXTRA_SCALE = "scale", EXTRA_STATUS = "status", EXTRA_PLUGGED = "plugged";
    public static final int BATTERY_STATUS_CHARGING = 2, BATTERY_STATUS_FULL = 5, BATTERY_PROPERTY_CAPACITY = 4;

    public static BatteryManager petrelNew() { return new BatteryManager(); }
    public int getIntProperty(int id) { return id == BATTERY_PROPERTY_CAPACITY ? 100 : 0; }
    public boolean isCharging() { return false; }
}
