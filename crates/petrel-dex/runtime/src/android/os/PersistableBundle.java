// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class PersistableBundle extends BaseBundle implements Cloneable {
    public PersistableBundle() {}

    public PersistableBundle(int capacity) {}

    public PersistableBundle(PersistableBundle other) {
        map.putAll(other.map);
    }

    public void putAll(PersistableBundle other) { map.putAll(other.map); }
    public void putPersistableBundle(String key, PersistableBundle value) { map.put(key, value); }
    public PersistableBundle getPersistableBundle(String key) { return (PersistableBundle) map.get(key); }
    public Object clone() { return new PersistableBundle(this); }
}
