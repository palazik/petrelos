// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public final class KeyboardShortcutGroup {
    private final CharSequence label;
    private final java.util.List<KeyboardShortcutInfo> items = new java.util.ArrayList<>();
    public KeyboardShortcutGroup(CharSequence label) { this.label = label; }
    public CharSequence getLabel() { return label; }
    public java.util.List<KeyboardShortcutInfo> getItems() { return items; }
    public void addItem(KeyboardShortcutInfo one) { items.add(one); }
}
