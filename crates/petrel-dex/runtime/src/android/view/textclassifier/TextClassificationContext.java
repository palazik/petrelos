// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

public final class TextClassificationContext {
    private final String name, kind, version;

    private TextClassificationContext(String name, String kind, String version) { this.name = name; this.kind = kind; this.version = version; }

    public String getPackageName() { return name; }
    public String getWidgetType() { return kind; }
    public String getWidgetVersion() { return version; }
    public String toString() { return "TextClassificationContext{packageName=" + name + ", widgetType=" + kind + ", widgetVersion=" + version + "}"; }

    public static final class Builder {
        private final String name, kind;
        private String version;

        public Builder(String name, String kind) { this.name = java.util.Objects.requireNonNull(name); this.kind = java.util.Objects.requireNonNull(kind); }
        public Builder setWidgetVersion(String version) { this.version = version; return this; }
        public TextClassificationContext build() { return new TextClassificationContext(name, kind, version); }
    }
}
