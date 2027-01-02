// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

public class NetworkErrorException extends AccountsException {
    public NetworkErrorException() {}
    public NetworkErrorException(String why) { super(why); }
    public NetworkErrorException(String why, Throwable from) { super(why, from); }
    public NetworkErrorException(Throwable from) { super(from); }
}
