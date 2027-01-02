// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony;

/** One SIM card. There is none, so nobody ever gets one of these. */
public class SubscriptionInfo {
    private SubscriptionInfo() {}
    public int getSubscriptionId() { return SubscriptionManager.INVALID_SUBSCRIPTION_ID; }
    public int getSimSlotIndex() { return SubscriptionManager.INVALID_SIM_SLOT_INDEX; }
    public int getCarrierId() { return TelephonyManager.UNKNOWN_CARRIER_ID; }
    public int getCardId() { return TelephonyManager.UNINITIALIZED_CARD_ID; }
    public String getIccId() { return ""; }
    public String getNumber() { return ""; }
    public CharSequence getDisplayName() { return ""; }
    public CharSequence getCarrierName() { return ""; }
    public String getCountryIso() { return ""; }
    public String getMccString() { return null; }
    public String getMncString() { return null; }
    public int getMcc() { return 0; }
    public int getMnc() { return 0; }
    public int getIconTint() { return 0; }
    public int getDataRoaming() { return 0; }
    public boolean isEmbedded() { return false; }
    public boolean isOpportunistic() { return false; }
}
