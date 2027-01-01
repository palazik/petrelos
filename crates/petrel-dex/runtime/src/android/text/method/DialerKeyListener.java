// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.InputType;
import android.text.Spannable;
import android.view.KeyEvent;

public class DialerKeyListener extends NumberKeyListener {
    public static final char[] CHARACTERS = "0123456789#*+-(),/N. ;".toCharArray();
    private static DialerKeyListener one;

    protected char[] getAcceptedChars() { return CHARACTERS; }

    public static DialerKeyListener getInstance() {
        if (one == null) one = new DialerKeyListener();
        return one;
    }

    public int getInputType() { return InputType.TYPE_CLASS_PHONE; }

    protected int lookup(KeyEvent event, Spannable text) {
        int match = super.lookup(event, text);
        if (match != 0) return match;
        char number = event.getNumber();
        return ok(CHARACTERS, number) ? number : 0;
    }
}
