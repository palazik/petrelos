// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.Executor;

/** Writes down what web pages do. They run no scripts and have no process of their own, so there is never an event to tell of. */
public abstract class TracingController {
    private static final TracingController ONE = new TracingController() {
        private boolean on;

        public synchronized void start(TracingConfig how) {
            if (how == null) throw new IllegalArgumentException("tracingConfig must be non null");
            if (on) throw new IllegalStateException("Trying to start tracing while it is already running");
            on = true;
        }

        public synchronized boolean stop(OutputStream out, Executor executor) {
            if (!on) return false;
            on = false;
            if (out == null) return true;
            executor.execute(() -> {
                try (OutputStream to = out) {
                    to.write("{\"traceEvents\":[]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch (IOException e) {
                    android.util.Log.w("TracingController", "The trace could not be written", e);
                }
            });
            return true;
        }

        public synchronized boolean isTracing() { return on; }
    };

    public static TracingController getInstance() { return ONE; }
    public abstract void start(TracingConfig how);
    public abstract boolean stop(OutputStream out, Executor executor);
    public abstract boolean isTracing();
}
