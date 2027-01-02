// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

public class AccountsException extends Exception {
    public AccountsException() {}
    public AccountsException(String why) { super(why); }
    public AccountsException(String why, Throwable from) { super(why, from); }
    public AccountsException(Throwable from) { super(from); }
}
