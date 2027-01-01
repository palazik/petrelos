// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

public interface ThemedSpinnerAdapter extends SpinnerAdapter {
    void setDropDownViewTheme(Resources.Theme theme);
    Resources.Theme getDropDownViewTheme();

    public static final class Helper {
        private final Context context;
        private final LayoutInflater inflater;
        private LayoutInflater dropDown;

        public Helper(Context context) {
            this.context = context;
            inflater = LayoutInflater.from(context);
        }

        public void setDropDownViewTheme(Resources.Theme theme) {
            if (theme == null) dropDown = null;
            else if (theme == context.getTheme()) dropDown = inflater;
            else dropDown = LayoutInflater.from(new ContextThemeWrapper(context, theme));
        }

        public Resources.Theme getDropDownViewTheme() { return dropDown == null ? null : dropDown.getContext().getTheme(); }
        public LayoutInflater getDropDownViewInflater() { return dropDown == null ? inflater : dropDown; }
    }
}
