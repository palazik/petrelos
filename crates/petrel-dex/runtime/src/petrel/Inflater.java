// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import java.util.HashMap;

/** Finds the views whose names are written without a package. */
public final class Inflater extends LayoutInflater {
    private static final String[] PLACES = {"android.widget.", "android.webkit.", "android.app.", "android.view."};
    private static final HashMap<String, String> KNOWN = new HashMap<>();

    public Inflater(Context context) { super(context); }
    private Inflater(LayoutInflater other, Context context) { super(other, context); }
    public LayoutInflater cloneInContext(Context context) { return new Inflater(this, context); }

    public static String prefix(String name) {
        String known = KNOWN.get(name);
        if (known != null) return known;
        for (String place : PLACES) {
            try {
                Class.forName(place + name, false, Inflater.class.getClassLoader());
                KNOWN.put(name, place);
                return place;
            } catch (ClassNotFoundException e) {
                // Perhaps in the next one.
            }
        }
        return null;
    }

    protected View onCreateView(String name, AttributeSet attrs) throws ClassNotFoundException {
        String prefix = prefix(name);
        if (prefix == null) throw new ClassNotFoundException(name);
        return createView(name, prefix, attrs);
    }
}
