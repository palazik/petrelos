// SPDX-License-Identifier: GPL-3.0-or-later
package android.bluetooth;

/** Apps have no way to Bluetooth yet. Null is the documented answer for that. */
public final class BluetoothAdapter {
    public static final int STATE_OFF = 10, STATE_TURNING_ON = 11, STATE_ON = 12, STATE_TURNING_OFF = 13,
        STATE_BLE_TURNING_ON = 14, STATE_BLE_ON = 15, STATE_BLE_TURNING_OFF = 16, STATE_DISCONNECTED = 0,
        STATE_CONNECTING = 1, STATE_CONNECTED = 2, STATE_DISCONNECTING = 3;
    public static final String ACTION_STATE_CHANGED = "android.bluetooth.adapter.action.STATE_CHANGED",
        ACTION_REQUEST_DISCOVERABLE = "android.bluetooth.adapter.action.REQUEST_DISCOVERABLE",
        ACTION_REQUEST_ENABLE = "android.bluetooth.adapter.action.REQUEST_ENABLE",
        ACTION_REQUEST_DISABLE = "android.bluetooth.adapter.action.REQUEST_DISABLE",
        ACTION_REQUEST_BLE_SCAN_ALWAYS_AVAILABLE = "android.bluetooth.adapter.action.REQUEST_BLE_SCAN_ALWAYS_AVAILABLE";
    private BluetoothAdapter() {}
    public static BluetoothAdapter getDefaultAdapter() { return null; }
    public boolean isEnabled() { return false; }
    public int getState() { return STATE_OFF; }
}
