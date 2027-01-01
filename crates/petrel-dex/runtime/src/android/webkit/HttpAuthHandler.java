// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public class HttpAuthHandler extends android.os.Handler {
    HttpAuthHandler() {}
    public boolean useHttpAuthUsernamePassword() { return false; }
    public void cancel() {}
    public void proceed(String name, String password) {}
}
