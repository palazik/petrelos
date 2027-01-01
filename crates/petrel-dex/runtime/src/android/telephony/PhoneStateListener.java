// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony;

public class PhoneStateListener {
    public static final int LISTEN_NONE = 0, LISTEN_SERVICE_STATE = 1, LISTEN_SIGNAL_STRENGTH = 2,
        LISTEN_MESSAGE_WAITING_INDICATOR = 4, LISTEN_CALL_FORWARDING_INDICATOR = 8, LISTEN_CELL_LOCATION = 16,
        LISTEN_CALL_STATE = 32, LISTEN_DATA_CONNECTION_STATE = 64, LISTEN_DATA_ACTIVITY = 128, LISTEN_SIGNAL_STRENGTHS = 256,
        LISTEN_CELL_INFO = 1024, LISTEN_PRECISE_CALL_STATE = 2048, LISTEN_PRECISE_DATA_CONNECTION_STATE = 4096,
        LISTEN_DATA_CONNECTION_REAL_TIME_INFO = 8192, LISTEN_SRVCC_STATE_CHANGED = 16384, LISTEN_OEM_HOOK_RAW_EVENT = 32768,
        LISTEN_CARRIER_NETWORK_CHANGE = 65536, LISTEN_VOICE_ACTIVATION_STATE = 131072, LISTEN_DATA_ACTIVATION_STATE = 262144,
        LISTEN_USER_MOBILE_DATA_STATE = 524288, LISTEN_DISPLAY_INFO_CHANGED = 1048576,
        LISTEN_PHONE_CAPABILITY_CHANGE = 2097152, LISTEN_ACTIVE_DATA_SUBSCRIPTION_ID_CHANGE = 4194304,
        LISTEN_RADIO_POWER_STATE_CHANGED = 8388608, LISTEN_EMERGENCY_NUMBER_LIST = 16777216,
        LISTEN_CALL_DISCONNECT_CAUSES = 33554432, LISTEN_CALL_ATTRIBUTES_CHANGED = 67108864,
        LISTEN_IMS_CALL_DISCONNECT_CAUSES = 134217728, LISTEN_OUTGOING_EMERGENCY_CALL = 268435456,
        LISTEN_OUTGOING_EMERGENCY_SMS = 536870912, LISTEN_REGISTRATION_FAILURE = 1073741824,
        LISTEN_BARRING_INFO = -2147483648;
    public PhoneStateListener() {}
    public void onSignalStrengthChanged(int a) {}
    public void onMessageWaitingIndicatorChanged(boolean a) {}
    public void onCallForwardingIndicatorChanged(boolean a) {}
    public void onCallStateChanged(int a, String b) {}
    public void onDataConnectionStateChanged(int a) {}
    public void onDataConnectionStateChanged(int a, int b) {}
    public void onDataActivity(int a) {}
    public void onCallDisconnectCauseChanged(int a, int b) {}
    public void onSrvccStateChanged(int a) {}
    public void onVoiceActivationStateChanged(int a) {}
    public void onDataActivationStateChanged(int a) {}
    public void onUserMobileDataStateChanged(boolean a) {}
    public void onOemHookRawEvent(byte[] a) {}
    public void onActiveDataSubscriptionIdChanged(int a) {}
    public void onRadioPowerStateChanged(int a) {}
    public void onCarrierNetworkChange(boolean a) {}
}
