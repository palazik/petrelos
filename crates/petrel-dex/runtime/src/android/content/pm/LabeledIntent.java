// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.content.Intent;
import android.graphics.drawable.Drawable;

public class LabeledIntent extends Intent {
    private final String source;
    private final int label, icon;
    private final CharSequence text;

    public LabeledIntent(Intent intent, String source, int label, int icon) {
        super(intent);
        this.source = source;
        this.label = label;
        this.icon = icon;
        text = null;
    }

    public LabeledIntent(Intent intent, String source, CharSequence label, int icon) {
        super(intent);
        this.source = source;
        this.label = 0;
        this.icon = icon;
        text = label;
    }

    public LabeledIntent(String source, int label, int icon) {
        this(new Intent(), source, label, icon);
    }

    public LabeledIntent(String source, CharSequence label, int icon) {
        this(new Intent(), source, label, icon);
    }

    public String getSourcePackage() { return source; }
    public int getLabelResource() { return label; }
    public CharSequence getNonLocalizedLabel() { return text; }
    public int getIconResource() { return icon; }
    public CharSequence loadLabel(PackageManager manager) { return text != null ? text : label == 0 ? null : manager.getText(source, label, null); }
    public Drawable loadIcon(PackageManager manager) { return icon == 0 ? null : manager.getDrawable(source, icon, null); }
}
