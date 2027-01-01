// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public abstract class WebBackForwardList implements Cloneable, java.io.Serializable {
    public abstract int getCurrentIndex();
    public abstract int getSize();
    protected abstract WebBackForwardList clone();
}
