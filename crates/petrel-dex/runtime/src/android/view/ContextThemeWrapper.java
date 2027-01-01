// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;

/** A context with a theme of its own. */
public class ContextThemeWrapper extends ContextWrapper {
    private int id;
    private Resources.Theme theme;
    private LayoutInflater inflater;
    private Configuration override;
    private Resources resources;

    public ContextThemeWrapper() {
        super(null);
    }

    public ContextThemeWrapper(Context base, int theme) {
        super(base);
        id = theme;
    }

    public ContextThemeWrapper(Context base, Resources.Theme theme) {
        super(base);
        this.theme = theme;
    }

    protected void attachBaseContext(Context base) { super.attachBaseContext(base); }

    public void applyOverrideConfiguration(Configuration override) {
        if (resources != null) throw new IllegalStateException("getResources() or getAssets() has already been called");
        if (this.override != null) throw new IllegalStateException("Override configuration has already been set");
        this.override = new Configuration(override);
    }

    public Configuration getOverrideConfiguration() { return override; }
    public AssetManager getAssets() { return getResources().getAssets(); }

    public Resources getResources() {
        if (resources == null) resources = override == null ? super.getResources() : createConfigurationContext(override).getResources();
        return resources;
    }

    public void setTheme(int id) {
        if (this.id == id) return;
        this.id = id;
        start();
    }

    public void setTheme(Resources.Theme theme) { this.theme = theme; }
    public int getThemeResId() { return id; }

    public Resources.Theme getTheme() {
        if (theme != null) return theme;
        if (id == 0) id = petrel.AppContext.usualTheme();
        start();
        return theme;
    }

    private void start() {
        boolean first = theme == null;
        if (first) {
            theme = getResources().newTheme();
            Resources.Theme below = getBaseContext() == null ? null : getBaseContext().getTheme();
            if (below != null) theme.setTo(below);
        }
        onApplyThemeResource(theme, id, first);
    }

    protected void onApplyThemeResource(Resources.Theme theme, int id, boolean first) { theme.applyStyle(id, true); }

    public Object getSystemService(String name) {
        if (!LAYOUT_INFLATER_SERVICE.equals(name)) return getBaseContext().getSystemService(name);
        if (inflater == null) inflater = LayoutInflater.from(getBaseContext()).cloneInContext(this);
        return inflater;
    }

    public boolean isUiContext() { return true; }
}
