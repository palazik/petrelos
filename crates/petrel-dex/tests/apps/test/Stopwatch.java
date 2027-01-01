// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.*;

public class Stopwatch extends Column implements Runnable {
    Handler handler = new Handler();
    long start;
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        button("Start", v -> {
            handler.removeCallbacks(this);
            start = System.currentTimeMillis();
            run();
        });
        button("Stop", v -> handler.removeCallbacks(this));
    }
    public void run() {
        output.setText("Seconds " + (System.currentTimeMillis() - start) / 1000);
        handler.postDelayed(this, 1000);
    }
}
