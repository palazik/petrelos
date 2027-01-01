// SPDX-License-Identifier: GPL-3.0-or-later
package android.nfc;

public final class NfcAdapter {
    public static final String ACTION_NDEF_DISCOVERED = "android.nfc.action.NDEF_DISCOVERED",
        ACTION_TECH_DISCOVERED = "android.nfc.action.TECH_DISCOVERED",
        ACTION_TAG_DISCOVERED = "android.nfc.action.TAG_DISCOVERED", ACTION_TAG_LEFT_FIELD = "android.nfc.action.TAG_LOST",
        EXTRA_TAG = "android.nfc.extra.TAG", EXTRA_NDEF_MESSAGES = "android.nfc.extra.NDEF_MESSAGES",
        EXTRA_ID = "android.nfc.extra.ID";
    private NfcAdapter() {}
    public static NfcAdapter getDefaultAdapter(android.content.Context context) { return null; }
    public boolean isEnabled() { return false; }
}
