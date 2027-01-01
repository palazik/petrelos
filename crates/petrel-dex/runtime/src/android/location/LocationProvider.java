// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

public class LocationProvider {
    public static final int OUT_OF_SERVICE = 0, TEMPORARILY_UNAVAILABLE = 1, AVAILABLE = 2;
    private final String name;
    LocationProvider(String name) { this.name = name; }
    public String getName() { return name; }
    public boolean requiresNetwork() { return false; }
    public boolean requiresSatellite() { return false; }
    public boolean requiresCell() { return false; }
    public boolean hasMonetaryCost() { return false; }
    public boolean supportsAltitude() { return false; }
    public boolean supportsSpeed() { return false; }
    public boolean supportsBearing() { return false; }
    public int getPowerRequirement() { return 0; }
    public int getAccuracy() { return 0; }
}
