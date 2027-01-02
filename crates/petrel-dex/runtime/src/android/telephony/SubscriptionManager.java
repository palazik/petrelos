// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/** Which SIM cards are in use. The modem is off, so there are none. */
public class SubscriptionManager {
    public static final int INVALID_SUBSCRIPTION_ID = -1, INVALID_SIM_SLOT_INDEX = -1, DEFAULT_SUBSCRIPTION_ID = Integer.MAX_VALUE,
        DATA_ROAMING_ENABLE = 1, DATA_ROAMING_DISABLE = 0, SUBSCRIPTION_TYPE_LOCAL_SIM = 0, SUBSCRIPTION_TYPE_REMOTE_SIM = 1,
        PHONE_NUMBER_SOURCE_UICC = 1, PHONE_NUMBER_SOURCE_CARRIER = 2, PHONE_NUMBER_SOURCE_IMS = 3;
    public static final String ACTION_DEFAULT_SUBSCRIPTION_CHANGED = "android.telephony.action.DEFAULT_SUBSCRIPTION_CHANGED",
        ACTION_DEFAULT_SMS_SUBSCRIPTION_CHANGED = "android.telephony.action.DEFAULT_SMS_SUBSCRIPTION_CHANGED",
        ACTION_MANAGE_SUBSCRIPTION_PLANS = "android.telephony.action.MANAGE_SUBSCRIPTION_PLANS",
        ACTION_REFRESH_SUBSCRIPTION_PLANS = "android.telephony.action.REFRESH_SUBSCRIPTION_PLANS",
        EXTRA_SUBSCRIPTION_INDEX = "android.telephony.extra.SUBSCRIPTION_INDEX", EXTRA_SLOT_INDEX = "android.telephony.extra.SLOT_INDEX";

    public static class OnSubscriptionsChangedListener {
        private final Handler handler;
        public OnSubscriptionsChangedListener() { this(Looper.myLooper()); }
        public OnSubscriptionsChangedListener(Looper looper) { handler = looper == null ? new Handler(Looper.getMainLooper()) : new Handler(looper); }
        public void onSubscriptionsChanged() {}
    }

    private SubscriptionManager() {}
    public static SubscriptionManager from(Context context) { return (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE); }

    /** Everybody is called once in the beginning, and after that nothing changes. */
    public void addOnSubscriptionsChangedListener(OnSubscriptionsChangedListener one) { one.handler.post(one::onSubscriptionsChanged); }
    public void addOnSubscriptionsChangedListener(Executor on, OnSubscriptionsChangedListener one) { on.execute(one::onSubscriptionsChanged); }
    public void removeOnSubscriptionsChangedListener(OnSubscriptionsChangedListener one) {}

    public SubscriptionInfo getActiveSubscriptionInfo(int id) { return null; }
    public SubscriptionInfo getActiveSubscriptionInfoForSimSlotIndex(int slot) { return null; }
    public List<SubscriptionInfo> getActiveSubscriptionInfoList() { return Collections.emptyList(); }
    public List<SubscriptionInfo> getCompleteActiveSubscriptionInfoList() { return Collections.emptyList(); }
    public List<SubscriptionInfo> getAccessibleSubscriptionInfoList() { return null; }
    public List<SubscriptionInfo> getOpportunisticSubscriptions() { return Collections.emptyList(); }
    public int getActiveSubscriptionInfoCount() { return 0; }
    public int getActiveSubscriptionInfoCountMax() { return 0; }
    public int[] getSubscriptionIds(int slot) { return null; }
    public String getPhoneNumber(int id) { return ""; }
    public String getPhoneNumber(int id, int source) { return ""; }
    public boolean isNetworkRoaming(int id) { return false; }
    public boolean canManageSubscription(SubscriptionInfo info) { return false; }
    public static int getSlotIndex(int id) { return INVALID_SIM_SLOT_INDEX; }
    public static int getSubscriptionId(int slot) { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultVoiceSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultSmsSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultDataSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getActiveDataSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static boolean isValidSubscriptionId(int id) { return id > INVALID_SUBSCRIPTION_ID; }
    public static boolean isUsableSubscriptionId(int id) { return isValidSubscriptionId(id) && id != DEFAULT_SUBSCRIPTION_ID; }
}
