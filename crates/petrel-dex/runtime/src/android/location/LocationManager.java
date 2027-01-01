// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.app.PendingIntent;
import android.os.Bundle;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;

/** Nobody knows yet where the phone is, so there is no provider, and apps hear that it is switched off. */
public class LocationManager {
    public static final String NETWORK_PROVIDER = "network", GPS_PROVIDER = "gps", GPS_HARDWARE_PROVIDER = "gps_hardware",
        PASSIVE_PROVIDER = "passive", FUSED_PROVIDER = "fused", KEY_PROXIMITY_ENTERING = "entering",
        KEY_STATUS_CHANGED = "status", KEY_PROVIDER_ENABLED = "providerEnabled", KEY_LOCATION_CHANGED = "location",
        KEY_LOCATIONS = "locations", KEY_FLUSH_COMPLETE = "flushComplete",
        PROVIDERS_CHANGED_ACTION = "android.location.PROVIDERS_CHANGED",
        EXTRA_PROVIDER_NAME = "android.location.extra.PROVIDER_NAME",
        EXTRA_PROVIDER_ENABLED = "android.location.extra.PROVIDER_ENABLED",
        MODE_CHANGED_ACTION = "android.location.MODE_CHANGED",
        EXTRA_LOCATION_ENABLED = "android.location.extra.LOCATION_ENABLED",
        ACTION_ADAS_GNSS_ENABLED_CHANGED = "android.location.action.ADAS_GNSS_ENABLED_CHANGED",
        EXTRA_ADAS_GNSS_ENABLED = "android.location.extra.ADAS_GNSS_ENABLED",
        HIGH_POWER_REQUEST_CHANGE_ACTION = "android.location.HIGH_POWER_REQUEST_CHANGE",
        ACTION_GNSS_CAPABILITIES_CHANGED = "android.location.action.GNSS_CAPABILITIES_CHANGED",
        EXTRA_GNSS_CAPABILITIES = "android.location.extra.GNSS_CAPABILITIES",
        SETTINGS_FOOTER_DISPLAYED_ACTION = "com.android.settings.location.DISPLAYED_FOOTER",
        METADATA_SETTINGS_FOOTER_STRING = "com.android.settings.location.FOOTER_STRING",
        METADATA_SETTINGS_FOOTER_HTML = "com.android.settings.location.FOOTER_HTML";
    LocationManager() {}
    public List<String> getAllProviders() { return new ArrayList<>(); }
    public List<String> getProviders(boolean enabled) { return new ArrayList<>(); }
    public List<String> getProviders(Criteria criteria, boolean enabled) { return new ArrayList<>(); }
    public LocationProvider getProvider(String name) { return null; }
    public String getBestProvider(Criteria criteria, boolean enabled) { return null; }
    public boolean isLocationEnabled() { return false; }
    public boolean isProviderEnabled(String name) { return false; }
    public boolean hasProvider(String name) { return false; }
    public Location getLastKnownLocation(String name) { return null; }
    public void requestLocationUpdates(String provider, long millis, float meters, LocationListener one) { off(provider, one); }
    public void requestLocationUpdates(String provider, long millis, float meters, LocationListener one, Looper looper) { off(provider, one); }
    public void requestLocationUpdates(String provider, long millis, float meters, PendingIntent intent) {}
    public void requestLocationUpdates(long millis, float meters, Criteria criteria, LocationListener one, Looper looper) {}
    public void requestSingleUpdate(String provider, LocationListener one, Looper looper) { off(provider, one); }
    public void requestSingleUpdate(Criteria criteria, LocationListener one, Looper looper) {}
    private static void off(String provider, LocationListener one) { new android.os.Handler(Looper.getMainLooper()).post(() -> one.onProviderDisabled(provider)); }
    public void removeUpdates(LocationListener one) {}
    public void removeUpdates(PendingIntent intent) {}
}
