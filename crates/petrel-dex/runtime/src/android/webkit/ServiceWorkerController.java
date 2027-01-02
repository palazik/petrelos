// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** Scripts that pages leave behind to work on. Pages run no scripts here, so nobody ever asks the client. */
public abstract class ServiceWorkerController {
    private static final ServiceWorkerController ONE = new ServiceWorkerController() {
        private final ServiceWorkerWebSettings settings = new ServiceWorkerWebSettings() {
            private int cache = WebSettings.LOAD_DEFAULT;
            private boolean content = true, file = true, closed;
            public void setCacheMode(int mode) { cache = mode; }
            public int getCacheMode() { return cache; }
            public void setAllowContentAccess(boolean on) { content = on; }
            public boolean getAllowContentAccess() { return content; }
            public void setAllowFileAccess(boolean on) { file = on; }
            public boolean getAllowFileAccess() { return file; }
            public void setBlockNetworkLoads(boolean on) { closed = on; }
            public boolean getBlockNetworkLoads() { return closed; }
        };
        public ServiceWorkerWebSettings getServiceWorkerWebSettings() { return settings; }
        public void setServiceWorkerClient(ServiceWorkerClient client) {}
    };

    public static ServiceWorkerController getInstance() { return ONE; }
    public abstract ServiceWorkerWebSettings getServiceWorkerWebSettings();
    public abstract void setServiceWorkerClient(ServiceWorkerClient client);
}
