// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** What to do with a page that is known to be dangerous. */
public abstract class SafeBrowsingResponse {
    public abstract void showInterstitial(boolean report);
    public abstract void proceed(boolean report);
    public abstract void backToSafety(boolean report);
}
