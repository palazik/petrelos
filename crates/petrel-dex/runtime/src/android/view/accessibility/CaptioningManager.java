// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.graphics.Typeface;
import java.util.Locale;

/** How somebody wants to see words under a film. The settings have nothing about it yet, so it is as on a new device. */
public class CaptioningManager {
    CaptioningManager() {}
    public final boolean isEnabled() { return false; }
    public final Locale getLocale() { return null; }
    public final float getFontScale() { return 1; }
    public CaptionStyle getUserStyle() { return new CaptionStyle(-1, 0xff000000, 0, 0xff000000, 255, null); }
    public final boolean isSystemAudioCaptioningEnabled() { return false; }
    public final boolean isSystemAudioCaptioningUiEnabled() { return false; }
    public final boolean isCallCaptioningEnabled() { return false; }
    public void addCaptioningChangeListener(CaptioningChangeListener one) {}
    public void removeCaptioningChangeListener(CaptioningChangeListener one) {}

    public static final class CaptionStyle {
        public static final int EDGE_TYPE_UNSPECIFIED = -1, EDGE_TYPE_NONE = 0, EDGE_TYPE_OUTLINE = 1, EDGE_TYPE_DROP_SHADOW = 2, EDGE_TYPE_RAISED = 3, EDGE_TYPE_DEPRESSED = 4;
        private static final int NOTHING = 255;
        public final int foregroundColor, backgroundColor, edgeType, edgeColor, windowColor;
        private final Typeface letters;
        CaptionStyle(int front, int back, int edge, int edgeColor, int window, Typeface letters) { foregroundColor = front; backgroundColor = back; edgeType = edge; this.edgeColor = edgeColor; windowColor = window; this.letters = letters; }
        /** A color that is not said is a transparent one that is not black. */
        private static boolean has(int color) { return color >>> 24 != 0 || (color & 0xffff00) == 0; }
        public boolean hasForegroundColor() { return has(foregroundColor); }
        public boolean hasBackgroundColor() { return has(backgroundColor); }
        public boolean hasEdgeType() { return edgeType != EDGE_TYPE_UNSPECIFIED; }
        public boolean hasEdgeColor() { return has(edgeColor); }
        public boolean hasWindowColor() { return has(windowColor); }
        public Typeface getTypeface() { return letters; }
    }

    public abstract static class CaptioningChangeListener {
        public void onEnabledChanged(boolean on) {}
        public void onUserStyleChanged(CaptionStyle style) {}
        public void onLocaleChanged(Locale locale) {}
        public void onFontScaleChanged(float scale) {}
        public void onSystemAudioCaptioningChanged(boolean on) {}
        public void onSystemAudioCaptioningUiChanged(boolean on) {}
    }
}
