// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
public class Workers extends Column {
    final Object lock = new Object();
    int number;
    void receive() throws InterruptedException {
        synchronized (lock) {
            lock.wait();
            output.setText("Received " + number);
        }
    }
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Thread reader = new Thread(() -> {
            try { receive(); } catch (InterruptedException e) { output.setText("Interrupted"); }
        });
        reader.start();
        new Thread(() -> {
            synchronized (lock) {
                try { Thread.sleep(100); } catch (InterruptedException e) { return; }
                number = 42;
                lock.notify();
            }
        }).start();
        new Thread(() -> {
            synchronized (lock) { output.setText("Entered " + number); }
            try { reader.join(); } catch (InterruptedException e) { return; }
            for (int i = 0; i < 25000; i++) number++;
            setTitle("Done " + number);
        }).start();
    }
}
