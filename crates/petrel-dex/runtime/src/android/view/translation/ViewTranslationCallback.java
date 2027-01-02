// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.translation;

import android.view.View;

/** A view that shows its text in another language when it is asked to. Nothing translates here yet, so nobody asks. */
public interface ViewTranslationCallback {
    boolean onShowTranslation(View view);
    boolean onHideTranslation(View view);
    boolean onClearTranslation(View view);
}
