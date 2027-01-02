// SPDX-License-Identifier: GPL-3.0-or-later
package android.nfc;

import android.content.Context;

public final class NfcManager {
    public NfcManager(Context context) {}
    /** There is no radio for it. */
    public NfcAdapter getDefaultAdapter() { return null; }
}
