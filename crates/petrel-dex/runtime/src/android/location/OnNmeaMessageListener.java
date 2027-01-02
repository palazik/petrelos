// SPDX-License-Identifier: GPL-3.0-or-later
package android.location;

public interface OnNmeaMessageListener {
    void onNmeaMessage(String message, long time);
}
