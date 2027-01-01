// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
public class Pressure extends Column {
    int[] previous = new int[1];
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        button("Allocate", view -> {
            int[] next = new int[131072];
            next[0] = previous[0] + 1;
            previous = next;
            output.setText("Round " + next[0]);
        });
    }
}
