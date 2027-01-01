// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

public class MutableContextWrapper extends ContextWrapper {
    public MutableContextWrapper(Context base) {
        super(base);
    }

    public void setBaseContext(Context base) { petrelRebase(base); }
}
