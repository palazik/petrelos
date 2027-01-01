// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public class WebStorage {
    private static final WebStorage ONLY = new WebStorage();
    public interface QuotaUpdater { void updateQuota(long size); }
    public static WebStorage getInstance() { return ONLY; }
    public void deleteAllData() {}
    public void deleteOrigin(String origin) {}
}
