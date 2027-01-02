// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** The system keeps no accounts of apps yet. So nobody has one, and whoever wants to keep one is told that it is not possible. */
public class AccountManager {
    public static final int ERROR_CODE_REMOTE_EXCEPTION = 1, ERROR_CODE_NETWORK_ERROR = 3, ERROR_CODE_CANCELED = 4,
        ERROR_CODE_INVALID_RESPONSE = 5, ERROR_CODE_UNSUPPORTED_OPERATION = 6, ERROR_CODE_BAD_ARGUMENTS = 7,
        ERROR_CODE_BAD_REQUEST = 8, ERROR_CODE_BAD_AUTHENTICATION = 9, ERROR_CODE_USER_RESTRICTED = 100,
        ERROR_CODE_MANAGEMENT_DISABLED_FOR_ACCOUNT_TYPE = 101, VISIBILITY_UNDEFINED = 0, VISIBILITY_VISIBLE = 1,
        VISIBILITY_USER_MANAGED_VISIBLE = 2, VISIBILITY_NOT_VISIBLE = 3, VISIBILITY_USER_MANAGED_NOT_VISIBLE = 4;
    AccountManager() {}
    public static AccountManager get(Context context) { if (context == null) throw new IllegalArgumentException("context is null"); return (AccountManager) context.getSystemService(Context.ACCOUNT_SERVICE); }

    /** An answer that is there at once. */
    private static final class Answer<V> implements AccountManagerFuture<V> {
        private final V value;
        private final String wrong;
        Answer(V value, String wrong) { this.value = value; this.wrong = wrong; }
        public boolean cancel(boolean stop) { return false; }
        public boolean isCancelled() { return false; }
        public boolean isDone() { return true; }
        public V getResult() throws AuthenticatorException { if (wrong != null) throw new AuthenticatorException(wrong); return value; }
        public V getResult(long time, TimeUnit unit) throws AuthenticatorException { return getResult(); }
    }

    private static <V> AccountManagerFuture<V> answer(V value, String wrong, AccountManagerCallback<V> callback, Handler handler) {
        Answer<V> out = new Answer<>(value, wrong);
        if (callback != null) (handler == null ? new Handler(Looper.getMainLooper()) : handler).post(() -> callback.run(out));
        return out;
    }

    /** No app is there that could sign in. */
    private static AccountManagerFuture<Bundle> nobody(AccountManagerCallback<Bundle> callback, Handler handler) { return answer(null, "bind failure", callback, handler); }
    private static void need(Object value, String name) { if (value == null) throw new IllegalArgumentException(name + " is null"); }
    private static petrel.Missing missing() { return new petrel.Missing("Keeping accounts of an app"); }

    public Account[] getAccounts() { return new Account[0]; }
    public Account[] getAccountsByType(String type) { return new Account[0]; }
    public Account[] getAccountsByTypeForPackage(String type, String name) { return new Account[0]; }
    public AuthenticatorDescription[] getAuthenticatorTypes() { return new AuthenticatorDescription[0]; }
    public Map<Account, Integer> getAccountsAndVisibilityForPackage(String name, String type) { return Collections.emptyMap(); }
    public String getPassword(Account account) { need(account, "account"); return null; }
    public String getUserData(Account account, String key) { need(account, "account"); need(key, "key"); return null; }
    public String peekAuthToken(Account account, String kind) { need(account, "account"); need(kind, "authTokenType"); return null; }
    public String getPreviousName(Account account) { need(account, "account"); return null; }
    public void invalidateAuthToken(String type, String token) { need(type, "accountType"); }
    public boolean notifyAccountAuthenticated(Account account) { need(account, "account"); return false; }
    public boolean removeAccountExplicitly(Account account) { need(account, "account"); return false; }
    public boolean addAccountExplicitly(Account account, String password, Bundle data) { need(account, "account"); throw missing(); }
    public boolean addAccountExplicitly(Account account, String password, Bundle data, Map<String, Integer> seen) { need(account, "account"); throw missing(); }
    public void setPassword(Account account, String password) { need(account, "account"); throw missing(); }
    public void clearPassword(Account account) { need(account, "account"); }
    public void setUserData(Account account, String key, String value) { need(account, "account"); need(key, "key"); throw missing(); }
    public void setAuthToken(Account account, String kind, String token) { need(account, "account"); need(kind, "authTokenType"); throw missing(); }
    public AccountManagerFuture<Boolean> hasFeatures(Account account, String[] features, AccountManagerCallback<Boolean> callback, Handler handler) { need(account, "account"); need(features, "features"); return answer(null, "bind failure", callback, handler); }
    public AccountManagerFuture<Account[]> getAccountsByTypeAndFeatures(String type, String[] features, AccountManagerCallback<Account[]> callback, Handler handler) { need(type, "type"); return answer(new Account[0], null, callback, handler); }
    public AccountManagerFuture<Boolean> removeAccount(Account account, AccountManagerCallback<Boolean> callback, Handler handler) { need(account, "account"); return answer(null, "bind failure", callback, handler); }
    public AccountManagerFuture<Bundle> removeAccount(Account account, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(account, "account"); return nobody(callback, handler); }
    public String blockingGetAuthToken(Account account, String kind, boolean tell) throws OperationCanceledException, java.io.IOException, AuthenticatorException { need(account, "account"); need(kind, "authTokenType"); throw new AuthenticatorException("bind failure"); }
    public AccountManagerFuture<Bundle> getAuthToken(Account account, String kind, Bundle options, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(account, "account"); need(kind, "authTokenType"); return nobody(callback, handler); }
    public AccountManagerFuture<Bundle> getAuthToken(Account account, String kind, boolean tell, AccountManagerCallback<Bundle> callback, Handler handler) { return getAuthToken(account, kind, null, tell, callback, handler); }
    public AccountManagerFuture<Bundle> getAuthToken(Account account, String kind, Bundle options, boolean tell, AccountManagerCallback<Bundle> callback, Handler handler) { need(account, "account"); need(kind, "authTokenType"); return nobody(callback, handler); }
    public AccountManagerFuture<Bundle> addAccount(String type, String kind, String[] features, Bundle options, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(type, "accountType"); return nobody(callback, handler); }
    public AccountManagerFuture<Bundle> confirmCredentials(Account account, Bundle options, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(account, "account"); return nobody(callback, handler); }
    public AccountManagerFuture<Bundle> updateCredentials(Account account, String kind, Bundle options, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(account, "account"); return nobody(callback, handler); }
    public AccountManagerFuture<Bundle> editProperties(String type, Activity from, AccountManagerCallback<Bundle> callback, Handler handler) { need(type, "accountType"); return nobody(callback, handler); }

    public AccountManagerFuture<Bundle> getAuthTokenByFeatures(String type, String kind, String[] features, Activity from, Bundle adding, Bundle options, AccountManagerCallback<Bundle> callback, Handler handler) {
        need(type, "account type");
        need(kind, "authTokenType");
        return nobody(callback, handler);
    }

    public void addOnAccountsUpdatedListener(OnAccountsUpdateListener one, Handler handler, boolean now) { addOnAccountsUpdatedListener(one, handler, now, null); }
    public void addOnAccountsUpdatedListener(OnAccountsUpdateListener one, Handler handler, boolean now, String[] types) { need(one, "the listener"); if (now) (handler == null ? new Handler(Looper.getMainLooper()) : handler).post(() -> one.onAccountsUpdated(getAccounts())); }
    public void removeOnAccountsUpdatedListener(OnAccountsUpdateListener one) { need(one, "listener"); }

    /** A question to the system, and no page of it answers to this yet. */
    public static Intent newChooseAccountIntent(Account chosen, List<Account> allowed, String[] types, String text, String kind, String[] features, Bundle options) {
        Intent out = new Intent().setClassName("android", "android.accounts.ChooseTypeAndAccountActivity");
        out.putExtra("allowableAccounts", allowed == null ? null : new ArrayList<>(allowed));
        return out.putExtra("allowableAccountTypes", types).putExtra("addAccountOptions", options).putExtra("selectedAccount", chosen).putExtra("descriptionTextOverride", text)
            .putExtra("authTokenType", kind).putExtra("addAccountRequiredFeatures", features);
    }
    public static Intent newChooseAccountIntent(Account chosen, ArrayList<Account> allowed, String[] types, boolean always, String text, String kind, String[] features, Bundle options) { return newChooseAccountIntent(chosen, allowed, types, text, kind, features, options); }
}
