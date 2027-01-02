// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** What to write down about the work of web pages. */
public class TracingConfig {
    public static final int CATEGORIES_NONE = 0, CATEGORIES_ALL = 1, CATEGORIES_ANDROID_WEBVIEW = 2,
        CATEGORIES_WEB_DEVELOPER = 4, CATEGORIES_INPUT_LATENCY = 8, CATEGORIES_RENDERING = 16,
        CATEGORIES_JAVASCRIPT_AND_RENDERING = 32, CATEGORIES_FRAME_VIEWER = 64, RECORD_UNTIL_FULL = 0,
        RECORD_CONTINUOUSLY = 1;

    public static class Builder {
        private int categories = CATEGORIES_NONE, mode = RECORD_CONTINUOUSLY;
        private final List<String> own = new ArrayList<>();

        public Builder addCategories(int... some) { for (int one : some) categories |= one; return this; }
        public Builder addCategories(String... some) { own.addAll(Arrays.asList(some)); return this; }
        public Builder addCategories(Collection<String> some) { own.addAll(some); return this; }

        public Builder setTracingMode(int mode) {
            if (mode != RECORD_UNTIL_FULL && mode != RECORD_CONTINUOUSLY) throw new IllegalArgumentException("Invalid tracing mode: " + mode);
            this.mode = mode;
            return this;
        }

        public TracingConfig build() { return new TracingConfig(categories, own, mode); }
    }

    private final int categories, mode;
    private final List<String> own;

    TracingConfig(int categories, List<String> own, int mode) {
        for (String one : own) if (one.startsWith("-") || one.contains(",")) throw new IllegalArgumentException("Invalid category: " + one);
        this.categories = categories;
        this.own = new ArrayList<>(own);
        this.mode = mode;
    }

    public int getPredefinedCategories() { return categories; }
    public List<String> getCustomIncludedCategories() { return own; }
    public int getTracingMode() { return mode; }
}
