// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class Observable {
    private final ArrayList<Observer> observers = new ArrayList<>();
    private boolean changed;

    public void addObserver(Observer one) { if (!observers.contains(one)) observers.add(one); }
    public void deleteObserver(Observer one) { observers.remove(one); }
    public void deleteObservers() { observers.clear(); }
    public int countObservers() { return observers.size(); }
    public boolean hasChanged() { return changed; }
    protected void setChanged() { changed = true; }
    protected void clearChanged() { changed = false; }
    public void notifyObservers() { notifyObservers(null); }

    public void notifyObservers(Object data) {
        if (!changed) return;
        changed = false;
        for (Observer one : new ArrayList<>(observers)) one.update(this, data);
    }
}
