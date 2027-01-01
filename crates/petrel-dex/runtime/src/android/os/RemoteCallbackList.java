// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.ArrayList;

public class RemoteCallbackList<E extends IInterface> {
    private final ArrayList<E> all = new ArrayList<>();
    private final ArrayList<Object> cookies = new ArrayList<>();

    public boolean register(E one) { return register(one, null); }

    public boolean register(E one, Object cookie) {
        all.add(one);
        return cookies.add(cookie);
    }

    public boolean unregister(E one) {
        int i = all.indexOf(one);
        if (i < 0) return false;
        all.remove(i);
        cookies.remove(i);
        return true;
    }

    public void kill() { all.clear(); cookies.clear(); }
    public int beginBroadcast() { return all.size(); }
    public E getBroadcastItem(int index) { return all.get(index); }
    public Object getBroadcastCookie(int index) { return cookies.get(index); }
    public void finishBroadcast() {}
    public int getRegisteredCallbackCount() { return all.size(); }
}
