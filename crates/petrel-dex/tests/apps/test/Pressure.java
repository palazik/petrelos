// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
import java.lang.ref.WeakReference;

public class Pressure extends Column {
    static class Own extends WeakReference<Object> {
        final String name;
        Own(Object of, String name) {
            super(of);
            this.name = name;
        }
    }

    WeakReference<Object> plain = new WeakReference<>(new int[9]);
    Own own = new Own(new int[9], "own");
    WeakReference<Object> held = new WeakReference<>(this);
    int[] previous = new int[1];
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        button("Allocate", view -> {
            int[] next = new int[131072];
            next[0] = previous[0] + 1;
            previous = next;
            output.setText("Round " + next[0]);
            if (next[0] == 100) output.append(" " + plain.get() + " " + own.get() + " " + own.name + " " + (held.get() == this));
        });
    }
}
