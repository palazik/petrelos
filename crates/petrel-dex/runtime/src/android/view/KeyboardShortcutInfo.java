// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public final class KeyboardShortcutInfo {
    private final CharSequence label;
    private final int code, modifiers;
    public KeyboardShortcutInfo(CharSequence label, int code, int modifiers) { this.label = label; this.code = code; this.modifiers = modifiers; }
    public CharSequence getLabel() { return label; }
    public int getKeycode() { return code; }
    public int getModifiers() { return modifiers; }
}
