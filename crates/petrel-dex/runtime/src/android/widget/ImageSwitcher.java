// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.AttributeSet;

public class ImageSwitcher extends ViewSwitcher {
    public ImageSwitcher(Context context) { super(context); }
    public ImageSwitcher(Context context, AttributeSet attrs) { super(context, attrs); }

    private ImageView next() { return (ImageView) getNextView(); }

    public void setImageResource(int resid) {
        if (next() != null) next().setImageResource(resid);
        showNext();
    }

    public void setImageURI(Uri uri) {
        if (next() != null) next().setImageURI(uri);
        showNext();
    }

    public void setImageDrawable(Drawable drawable) {
        if (next() != null) next().setImageDrawable(drawable);
        showNext();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ImageSwitcher"; }
}
