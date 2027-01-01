// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** The old one, which only knows texts. */
public abstract class ClipboardManager {
    public abstract CharSequence getText();
    public abstract void setText(CharSequence text);
    public abstract boolean hasText();
}
