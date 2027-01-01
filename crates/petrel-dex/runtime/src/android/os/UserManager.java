// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class UserManager {
    public static UserManager petrelNew() { return new UserManager(); }
    public boolean isUserUnlocked() { return true; }
    public boolean isSystemUser() { return true; }
}
