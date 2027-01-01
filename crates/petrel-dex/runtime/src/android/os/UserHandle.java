// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class UserHandle {
    public static UserHandle getUserHandleForUid(int uid) { return new UserHandle(); }
    public boolean equals(Object other) { return other instanceof UserHandle; }
    public int hashCode() { return 0; }
}
