// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.*;
public class Countdown extends Column {
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        new CountDownTimer(2000, 1000) {
            public void onTick(long left) { output.setText("Left " + left); }
            public void onFinish() { output.setText("Finished"); }
        }.start();
    }
}
