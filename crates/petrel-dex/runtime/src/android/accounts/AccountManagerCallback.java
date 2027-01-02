// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

public interface AccountManagerCallback<V> { void run(AccountManagerFuture<V> future); }
