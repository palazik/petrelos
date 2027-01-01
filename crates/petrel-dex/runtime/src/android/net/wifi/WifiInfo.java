// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.wifi;

public class WifiInfo {
    public static final String LINK_SPEED_UNITS = "Mbps", FREQUENCY_UNITS = "MHz";
    WifiInfo() {}
    public String getSSID() { return "<unknown ssid>"; }
    public String getBSSID() { return "02:00:00:00:00:00"; }
    public String getMacAddress() { return "02:00:00:00:00:00"; }
    public int getRssi() { return -60; }
    public int getLinkSpeed() { return -1; }
    public int getFrequency() { return -1; }
    public int getNetworkId() { return -1; }
    public int getIpAddress() { return 0; }
    public boolean getHiddenSSID() { return false; }
}
