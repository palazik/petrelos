// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import android.os.Bundle;

public interface LocationListener {
    void onLocationChanged(Location location);
    default void onLocationChanged(java.util.List<Location> all) { for (Location one : all) onLocationChanged(one); }
    default void onStatusChanged(String provider, int status, Bundle extras) {}
    default void onProviderEnabled(String provider) {}
    default void onProviderDisabled(String provider) {}
    default void onFlushComplete(int code) {}
}
