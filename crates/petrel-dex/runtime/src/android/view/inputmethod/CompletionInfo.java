// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

public final class CompletionInfo {
    private final long id;
    private final int at;
    private final CharSequence text, label;
    public CompletionInfo(long id, int at, CharSequence text) { this(id, at, text, null); }
    public CompletionInfo(long id, int at, CharSequence text, CharSequence label) { this.id = id; this.at = at; this.text = text; this.label = label; }
    public long getId() { return id; }
    public int getPosition() { return at; }
    public CharSequence getText() { return text; }
    public CharSequence getLabel() { return label; }
}
