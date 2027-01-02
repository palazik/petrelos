// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony;

/** The modem is off in PetrelOS: no SIM, no number, no network. */
public class TelephonyManager {
    public static final int PHONE_TYPE_NONE = 0, PHONE_TYPE_GSM = 1, PHONE_TYPE_CDMA = 2, PHONE_TYPE_SIP = 3,
        PHONE_TYPE_IMS = 5, PHONE_TYPE_THIRD_PARTY = 4, NETWORK_TYPE_UNKNOWN = 0, NETWORK_TYPE_GPRS = 1,
        NETWORK_TYPE_EDGE = 2, NETWORK_TYPE_UMTS = 3, NETWORK_TYPE_CDMA = 4, NETWORK_TYPE_EVDO_0 = 5,
        NETWORK_TYPE_EVDO_A = 6, NETWORK_TYPE_1xRTT = 7, NETWORK_TYPE_HSDPA = 8, NETWORK_TYPE_HSUPA = 9,
        NETWORK_TYPE_HSPA = 10, NETWORK_TYPE_IDEN = 11, NETWORK_TYPE_EVDO_B = 12, NETWORK_TYPE_LTE = 13,
        NETWORK_TYPE_EHRPD = 14, NETWORK_TYPE_HSPAP = 15, NETWORK_TYPE_GSM = 16, NETWORK_TYPE_TD_SCDMA = 17,
        NETWORK_TYPE_IWLAN = 18, NETWORK_TYPE_LTE_CA = 19, NETWORK_TYPE_NR = 20, SIM_STATE_UNKNOWN = 0, SIM_STATE_ABSENT = 1,
        SIM_STATE_PIN_REQUIRED = 2, SIM_STATE_PUK_REQUIRED = 3, SIM_STATE_NETWORK_LOCKED = 4, SIM_STATE_READY = 5,
        SIM_STATE_NOT_READY = 6, SIM_STATE_PERM_DISABLED = 7, SIM_STATE_CARD_IO_ERROR = 8, SIM_STATE_CARD_RESTRICTED = 9,
        SIM_STATE_LOADED = 10, SIM_STATE_PRESENT = 11, CALL_STATE_IDLE = 0, CALL_STATE_RINGING = 1, CALL_STATE_OFFHOOK = 2,
        DATA_UNKNOWN = -1, DATA_DISCONNECTED = 0, DATA_CONNECTING = 1, DATA_CONNECTED = 2, DATA_SUSPENDED = 3,
        DATA_DISCONNECTING = 4, DATA_ACTIVITY_NONE = 0, DATA_ACTIVITY_IN = 1, DATA_ACTIVITY_OUT = 2, DATA_ACTIVITY_INOUT = 3, DATA_ACTIVITY_DORMANT = 4,
        UNKNOWN_CARRIER_ID = -1, UNSUPPORTED_CARD_ID = -1, UNINITIALIZED_CARD_ID = -2;
    public static final String ACTION_PHONE_STATE_CHANGED = "android.intent.action.PHONE_STATE", EXTRA_STATE = "state",
        EXTRA_INCOMING_NUMBER = "incoming_number";
    TelephonyManager() {}
    public void listen(PhoneStateListener one, int events) {}
    public int getPhoneType() { return PHONE_TYPE_NONE; }
    public int getSimState() { return SIM_STATE_ABSENT; }
    public int getCallState() { return CALL_STATE_IDLE; }
    public int getDataState() { return DATA_DISCONNECTED; }
    public int getNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public String getNetworkOperator() { return ""; }
    public String getNetworkOperatorName() { return ""; }
    public String getNetworkCountryIso() { return ""; }
    public String getSimCountryIso() { return ""; }
    public String getSimOperator() { return ""; }
    public String getSimOperatorName() { return ""; }
    public boolean isNetworkRoaming() { return false; }
    public boolean hasIccCard() { return false; }
    public boolean isVoiceCapable() { return false; }
    public boolean isSmsCapable() { return false; }
    public boolean isDataEnabled() { return false; }
    public String getDeviceId() { throw new SecurityException("The ID of the phone is not for apps"); }
    public String getSubscriberId() { throw new SecurityException("The ID of the phone is not for apps"); }
    public String getLine1Number() { return null; }

    // The same for one of several SIM cards.
    public TelephonyManager createForSubscriptionId(int id) { return this; }
    public int getSubscriptionId() { return SubscriptionManager.INVALID_SUBSCRIPTION_ID; }
    public int getPhoneCount() { return 0; }
    public int getActiveModemCount() { return 0; }
    public int getSupportedModemCount() { return 0; }
    public int getSimState(int slot) { return SIM_STATE_ABSENT; }
    public int getCallStateForSubscription() { return CALL_STATE_IDLE; }
    public int getVoiceNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataActivity() { return DATA_ACTIVITY_NONE; }
    public int getSimCarrierId() { return UNKNOWN_CARRIER_ID; }
    public int getSimSpecificCarrierId() { return UNKNOWN_CARRIER_ID; }
    public int getCarrierIdFromSimMccMnc() { return UNKNOWN_CARRIER_ID; }
    public CharSequence getSimCarrierIdName() { return null; }
    public CharSequence getSimSpecificCarrierIdName() { return null; }
    public int getCardIdForDefaultEuicc() { return UNSUPPORTED_CARD_ID; }
    public boolean isMultiSimEnabled() { return false; }
    public boolean isWorldPhone() { return false; }
    public boolean isDataRoamingEnabled() { return false; }
    public boolean isDataCapable() { return false; }
    public boolean isDeviceVoiceCapable() { return false; }
    public boolean isDeviceSmsCapable() { return false; }
    public boolean hasCarrierPrivileges() { return false; }
    public String getNetworkCountryIso(int slot) { return ""; }
    public String getNetworkSpecifier() { return ""; }
    public String getDeviceSoftwareVersion() { return null; }
    public String getTypeAllocationCode() { return null; }
    public String getManufacturerCode() { return null; }
    public String getGroupIdLevel1() { return null; }
    public String getVoiceMailNumber() { return null; }
    public String getVoiceMailAlphaTag() { return null; }
    public String getMmsUserAgent() { return null; }
    public String getMmsUAProfUrl() { return null; }

    // Numbers that say which phone or card this is have been closed to apps since Android 10.
    public String getDeviceId(int slot) { return getDeviceId(); }
    public String getImei() { return getDeviceId(); }
    public String getImei(int slot) { return getDeviceId(); }
    public String getMeid() { return getDeviceId(); }
    public String getMeid(int slot) { return getDeviceId(); }
    public String getNai() { return getDeviceId(); }
    public String getSimSerialNumber() { return getDeviceId(); }
}
