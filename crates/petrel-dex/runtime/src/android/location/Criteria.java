// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

public class Criteria {
    public static final int NO_REQUIREMENT = 0, POWER_LOW = 1, POWER_MEDIUM = 2, POWER_HIGH = 3, ACCURACY_FINE = 1,
        ACCURACY_COARSE = 2, ACCURACY_LOW = 1, ACCURACY_MEDIUM = 2, ACCURACY_HIGH = 3;
    public Criteria() {}
    private int keptHorizontalAccuracy;
    private int keptVerticalAccuracy;
    private int keptSpeedAccuracy;
    private int keptBearingAccuracy;
    private int keptAccuracy;
    private int keptPowerRequirement;
    private boolean keptCostAllowed;
    private boolean keptAltitudeRequired;
    private boolean keptSpeedRequired;
    private boolean keptBearingRequired;
    public void setHorizontalAccuracy(int a) { keptHorizontalAccuracy = a; }
    public int getHorizontalAccuracy() { return keptHorizontalAccuracy; }
    public void setVerticalAccuracy(int a) { keptVerticalAccuracy = a; }
    public int getVerticalAccuracy() { return keptVerticalAccuracy; }
    public void setSpeedAccuracy(int a) { keptSpeedAccuracy = a; }
    public int getSpeedAccuracy() { return keptSpeedAccuracy; }
    public void setBearingAccuracy(int a) { keptBearingAccuracy = a; }
    public int getBearingAccuracy() { return keptBearingAccuracy; }
    public void setAccuracy(int a) { keptAccuracy = a; }
    public int getAccuracy() { return keptAccuracy; }
    public void setPowerRequirement(int a) { keptPowerRequirement = a; }
    public int getPowerRequirement() { return keptPowerRequirement; }
    public void setCostAllowed(boolean a) { keptCostAllowed = a; }
    public boolean isCostAllowed() { return keptCostAllowed; }
    public void setAltitudeRequired(boolean a) { keptAltitudeRequired = a; }
    public boolean isAltitudeRequired() { return keptAltitudeRequired; }
    public void setSpeedRequired(boolean a) { keptSpeedRequired = a; }
    public boolean isSpeedRequired() { return keptSpeedRequired; }
    public void setBearingRequired(boolean a) { keptBearingRequired = a; }
    public boolean isBearingRequired() { return keptBearingRequired; }
}
