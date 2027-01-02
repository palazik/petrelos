// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public abstract class ServiceWorkerWebSettings {
    public abstract void setCacheMode(int mode);
    public abstract int getCacheMode();
    public abstract void setAllowContentAccess(boolean on);
    public abstract boolean getAllowContentAccess();
    public abstract void setAllowFileAccess(boolean on);
    public abstract boolean getAllowFileAccess();
    public abstract void setBlockNetworkLoads(boolean on);
    public abstract boolean getBlockNetworkLoads();
}
