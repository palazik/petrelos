// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

public class AuthenticatorException extends AccountsException {
    public AuthenticatorException() {}
    public AuthenticatorException(String why) { super(why); }
    public AuthenticatorException(String why, Throwable from) { super(why, from); }
    public AuthenticatorException(Throwable from) { super(from); }
}
