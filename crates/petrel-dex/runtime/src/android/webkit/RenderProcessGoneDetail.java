// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public abstract class RenderProcessGoneDetail {
    public abstract boolean didCrash();
    public abstract int rendererPriorityAtExit();
}
