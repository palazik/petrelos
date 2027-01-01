// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

public interface AccessibilityEventSource {
    void sendAccessibilityEvent(int type);
    void sendAccessibilityEventUnchecked(AccessibilityEvent event);
}
