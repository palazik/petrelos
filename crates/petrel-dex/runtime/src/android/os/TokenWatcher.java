// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public abstract class TokenWatcher {
    private final java.util.HashMap<IBinder, String> held = new java.util.HashMap<>();
    private final Handler handler;
    public TokenWatcher(Handler handler, String tag) { this.handler = handler; }
    public abstract void acquired();
    public abstract void released();
    public void acquire(IBinder token, String tag) { synchronized (held) { if (held.isEmpty()) handler.post(this::acquired); held.put(token, tag); } }
    public void release(IBinder token) { synchronized (held) { if (held.remove(token) != null && held.isEmpty()) handler.post(this::released); } }
    public boolean isAcquired() { synchronized (held) { return !held.isEmpty(); } }
}
