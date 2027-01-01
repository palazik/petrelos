// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.content.SharedPreferences;
import android.os.Bundle;

public class Counter extends Column {
    int count;
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs = getSharedPreferences("counter", 0);
        count = prefs.getInt("count", 0);
        output.setText("Count " + count);
        button("Increment", view -> {
            count++;
            prefs.edit().putInt("count", count).apply();
            output.setText("Count " + count);
        });
    }
}
