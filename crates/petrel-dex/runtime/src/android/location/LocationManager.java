// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.app.PendingIntent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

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
    public boolean sendExtraCommand(String provider, String command, Bundle extras) { return false; }

    private static Executor on(Looper looper) {
        android.os.Handler handler = new android.os.Handler(looper == null ? Looper.getMainLooper() : looper);
        return handler::post;
    }

    private static void off(String provider, Executor on, LocationListener one) {
        if (provider == null) throw new IllegalArgumentException("invalid null provider");
        if (one == null) throw new IllegalArgumentException("invalid null listener");
        on.execute(() -> one.onProviderDisabled(provider));
    }

    public void requestLocationUpdates(String provider, long millis, float meters, LocationListener one) { off(provider, on(null), one); }
    public void requestLocationUpdates(String provider, long millis, float meters, LocationListener one, Looper looper) { off(provider, on(looper), one); }
    public void requestLocationUpdates(String provider, long millis, float meters, Executor on, LocationListener one) { off(provider, on, one); }
    public void requestLocationUpdates(String provider, LocationRequest how, Executor on, LocationListener one) { off(provider, on, one); }
    public void requestLocationUpdates(String provider, LocationRequest how, PendingIntent intent) {}
    public void requestLocationUpdates(String provider, long millis, float meters, PendingIntent intent) {}
    // No provider fits any wish, so there is none that could be switched off.
    public void requestLocationUpdates(long millis, float meters, Criteria criteria, LocationListener one, Looper looper) {}
    public void requestLocationUpdates(long millis, float meters, Criteria criteria, Executor on, LocationListener one) {}
    public void requestLocationUpdates(long millis, float meters, Criteria criteria, PendingIntent intent) {}
    public void requestSingleUpdate(String provider, LocationListener one, Looper looper) { off(provider, on(looper), one); }
    public void requestSingleUpdate(Criteria criteria, LocationListener one, Looper looper) {}
    public void requestSingleUpdate(String provider, PendingIntent intent) {}
    public void requestSingleUpdate(Criteria criteria, PendingIntent intent) {}

    /** The place now is null, because it cannot be found out. */
    public void getCurrentLocation(String provider, CancellationSignal stop, Executor on, Consumer<Location> then) {
        if (provider == null) throw new IllegalArgumentException("invalid null provider");
        if (stop != null) stop.throwIfCanceled();
        on.execute(() -> then.accept(null));
    }

    public void getCurrentLocation(String provider, LocationRequest how, CancellationSignal stop, Executor on, Consumer<Location> then) { getCurrentLocation(provider, stop, on, then); }

    public void requestFlush(String provider, LocationListener one, int code) { throw new IllegalArgumentException("unregistered listener cannot be flushed"); }
    public void requestFlush(String provider, PendingIntent intent, int code) { throw new IllegalArgumentException("unregistered pending intent cannot be flushed"); }
    public void removeUpdates(LocationListener one) {}
    public void removeUpdates(PendingIntent intent) {}
    public void addProximityAlert(double latitude, double longitude, float radius, long millis, PendingIntent intent) {}
    public void removeProximityAlert(PendingIntent intent) {}

    // Nothing here listens to satellites, so nobody can be told about them.
    public int getGnssYearOfHardware() { return 0; }
    public String getGnssHardwareModelName() { return null; }

    public GpsStatus getGpsStatus(GpsStatus old) { return GpsStatus.none(); }
    public boolean addGpsStatusListener(GpsStatus.Listener one) { return false; }
    public void removeGpsStatusListener(GpsStatus.Listener one) {}
    public boolean registerGnssStatusCallback(GnssStatus.Callback one) { return false; }
    public boolean registerGnssStatusCallback(GnssStatus.Callback one, android.os.Handler handler) { return false; }
    public boolean registerGnssStatusCallback(Executor on, GnssStatus.Callback one) { return false; }
    public void unregisterGnssStatusCallback(GnssStatus.Callback one) {}
    public boolean addNmeaListener(GpsStatus.NmeaListener one) { return false; }
    public void removeNmeaListener(GpsStatus.NmeaListener one) {}
    public boolean addNmeaListener(OnNmeaMessageListener one) { return false; }
    public boolean addNmeaListener(OnNmeaMessageListener one, android.os.Handler handler) { return false; }
    public boolean addNmeaListener(Executor on, OnNmeaMessageListener one) { return false; }
    public void removeNmeaListener(OnNmeaMessageListener one) {}

    private static IllegalArgumentException unknown(String name) { return new IllegalArgumentException("Provider \"" + name + "\" unknown"); }
    // Only who tests the phone may pretend to know a place.
    public void addTestProvider(String name, boolean net, boolean satellite, boolean cell, boolean costs, boolean height, boolean speed, boolean way, int power, int accuracy) {
        throw new SecurityException("Apps cannot pretend to know a place");
    }
    public void removeTestProvider(String name) { throw unknown(name); }
    public void setTestProviderLocation(String name, Location at) { throw unknown(name); }
    public void setTestProviderEnabled(String name, boolean on) { throw unknown(name); }
}
