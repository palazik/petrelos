// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.os.Handler;
import java.util.Collections;
import java.util.List;

/** Nobody reads the screen of an app to others on PetrelOS, and apps are told so. */
public final class AccessibilityManager {
    public static final int FLAG_CONTENT_ICONS = 1, FLAG_CONTENT_TEXT = 2, FLAG_CONTENT_CONTROLS = 4;
    public interface AccessibilityStateChangeListener { void onAccessibilityStateChanged(boolean on); }
    public interface TouchExplorationStateChangeListener { void onTouchExplorationStateChanged(boolean on); }
    public interface AccessibilityServicesStateChangeListener { void onAccessibilityServicesStateChanged(AccessibilityManager manager); }
    public interface AudioDescriptionRequestedChangeListener { void onAudioDescriptionRequestedChanged(boolean on); }

    public boolean isEnabled() { return false; }
    public boolean isTouchExplorationEnabled() { return false; }
    public boolean isAudioDescriptionRequested() { return false; }
    public boolean isRequestFromAccessibilityTool() { return false; }
    public static boolean isAccessibilityButtonSupported() { return false; }
    public void sendAccessibilityEvent(AccessibilityEvent event) {}
    public void interrupt() {}
    public List<AccessibilityServiceInfo> getInstalledAccessibilityServiceList() { return Collections.emptyList(); }
    public List<AccessibilityServiceInfo> getEnabledAccessibilityServiceList(int types) { return Collections.emptyList(); }
    public boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener one) { return true; }
    public void addAccessibilityStateChangeListener(AccessibilityStateChangeListener one, Handler handler) {}
    public boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener one) { return true; }
    public boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener one) { return true; }
    public void addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener one, Handler handler) {}
    public boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener one) { return true; }
    public int getRecommendedTimeoutMillis(int time, int flags) { return time; }
    public int getAccessibilityFocusStrokeWidth() { return Math.round(4 * petrel.Host.density()); }
    public int getAccessibilityFocusColor() { return 0xbf39b500; }
}
