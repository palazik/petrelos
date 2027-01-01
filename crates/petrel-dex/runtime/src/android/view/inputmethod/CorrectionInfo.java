// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

public final class CorrectionInfo {
    private final int offset;
    private final CharSequence old, now;
    public CorrectionInfo(int offset, CharSequence old, CharSequence now) { this.offset = offset; this.old = old; this.now = now; }
    public int getOffset() { return offset; }
    public CharSequence getOldText() { return old; }
    public CharSequence getNewText() { return now; }
}
