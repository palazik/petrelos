// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.view.View;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class TransitionValues {
    public View view;
    public final Map<String, Object> values = new HashMap<>();
    /** Who has looked at this view. */
    final ArrayList<Transition> by = new ArrayList<>(2);

    @Deprecated
    public TransitionValues() {}

    public TransitionValues(View view) {
        this.view = view;
    }

    public boolean equals(Object other) { return other instanceof TransitionValues && view == ((TransitionValues) other).view && values.equals(((TransitionValues) other).values); }
    public int hashCode() { return 31 * (view == null ? 0 : view.hashCode()) + values.hashCode(); }
    public String toString() { return "TransitionValues@" + Integer.toHexString(hashCode()) + ":\n    view = " + view + "\n    values: " + values; }
}
