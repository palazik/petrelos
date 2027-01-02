// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.os.Handler;
import android.os.Looper;
import java.util.ArrayDeque;

/** One end of a channel: what goes in here comes out at the other end. */
public abstract class WebMessagePort {
    public abstract static class WebMessageCallback {
        public void onMessage(WebMessagePort port, WebMessage message) {}
    }

    public abstract void postMessage(WebMessage message);
    public abstract void close();
    public abstract void setWebMessageCallback(WebMessageCallback callback);
    public abstract void setWebMessageCallback(WebMessageCallback callback, Handler handler);

    static WebMessagePort[] pair() {
        End one = new End(), two = new End();
        one.other = two;
        two.other = one;
        return new WebMessagePort[] {one, two};
    }

    private static final class End extends WebMessagePort {
        /** What came before anybody listened. */
        private final ArrayDeque<WebMessage> waiting = new ArrayDeque<>();
        private End other;
        private WebMessageCallback callback;
        private Handler handler;
        private boolean closed, given;

        public void postMessage(WebMessage message) {
            if (closed || given) throw new IllegalStateException("Port is already closed or transferred");
            WebMessagePort[] ports = message.getPorts();
            if (ports != null) {
                for (WebMessagePort one : ports) if (one == this || one == other) throw new IllegalStateException("Source or destination port cannot be transferred");
                hand(ports);
            }
            other.come(message);
        }

        public void close() {
            if (given) throw new IllegalStateException("Port is already transferred");
            closed = true;
            other.closed = true;
        }

        public void setWebMessageCallback(WebMessageCallback callback) { setWebMessageCallback(callback, null); }

        public void setWebMessageCallback(WebMessageCallback callback, Handler handler) {
            if (closed || given) throw new IllegalStateException("Port is already closed or transferred");
            this.callback = callback;
            this.handler = handler == null ? new Handler(Looper.getMainLooper()) : handler;
            while (callback != null && !waiting.isEmpty()) come(waiting.poll());
        }

        private void come(WebMessage message) {
            if (callback == null) waiting.add(message);
            else handler.post(() -> { if (callback != null) callback.onMessage(this, message); });
        }
    }

    /** Who gives an end away cannot use it any more; who gets it gets a new one. */
    static void hand(WebMessagePort[] ports) {
        for (WebMessagePort one : ports) if (((End) one).closed || ((End) one).given) throw new IllegalStateException("Port is already closed or transferred");
        for (int i = 0; i < ports.length; i++) {
            End old = (End) ports[i], fresh = new End();
            old.given = true;
            fresh.other = old.other;
            old.other.other = fresh;
            fresh.waiting.addAll(old.waiting);
            ports[i] = fresh;
        }
    }
}
