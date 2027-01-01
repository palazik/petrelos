// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

import java.util.Locale;
import java.util.TreeMap;

public class Address {
    private final Locale locale;
    private final TreeMap<Integer, String> lines = new TreeMap<>();
    public Address(Locale locale) { this.locale = locale; }
    public Locale getLocale() { return locale; }
    public String getAddressLine(int i) { return lines.get(i); }
    public void setAddressLine(int i, String line) { lines.put(i, line); }
    public int getMaxAddressLineIndex() { return lines.isEmpty() ? -1 : lines.lastKey(); }
    public String getFeatureName() { return null; }
    public String getAdminArea() { return null; }
    public String getSubAdminArea() { return null; }
    public String getLocality() { return null; }
    public String getSubLocality() { return null; }
    public String getThoroughfare() { return null; }
    public String getSubThoroughfare() { return null; }
    public String getPremises() { return null; }
    public String getPostalCode() { return null; }
    public String getCountryCode() { return null; }
    public String getCountryName() { return null; }
    public boolean hasLatitude() { return false; }
    public double getLatitude() { return 0; }
    public void setLatitude(double a) {}
    public void clearLatitude() {}
    public boolean hasLongitude() { return false; }
    public double getLongitude() { return 0; }
    public void setLongitude(double a) {}
    public void clearLongitude() {}
    public String getPhone() { return null; }
    public String getUrl() { return null; }
    public android.os.Bundle getExtras() { return null; }
}
