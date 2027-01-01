// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.Bundle;
import android.view.View;
import android.widget.TabHost;
import android.widget.TabWidget;
import android.widget.TextView;

@Deprecated
public class TabActivity extends ActivityGroup {
    private TabHost host;
    private String first;
    private int firstIndex = -1;

    public void setDefaultTab(String tag) {
        first = tag;
        firstIndex = -1;
    }

    public void setDefaultTab(int index) {
        first = null;
        firstIndex = index;
    }

    protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        need();
        String now = state.getString("currentTab");
        if (now != null) host.setCurrentTabByTag(now);
        if (host.getCurrentTab() >= 0) return;
        if (first != null) host.setCurrentTabByTag(first);
        else if (firstIndex >= 0) host.setCurrentTab(firstIndex);
    }

    protected void onPostCreate(Bundle state) {
        super.onPostCreate(state);
        need();
        if (host.getCurrentTab() == -1) host.setCurrentTab(0);
    }

    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        String now = host == null ? null : host.getCurrentTabTag();
        if (now != null) out.putString("currentTab", now);
    }

    public void onContentChanged() {
        super.onContentChanged();
        host = (TabHost) findViewById(android.R.id.tabhost);
        if (host == null) throw new RuntimeException("Your content must have a TabHost whose id attribute is 'android.R.id.tabhost'");
        host.setup(getLocalActivityManager());
    }

    /** Without a layout of the app there is a plain one: tabs above what they show. */
    private void need() {
        if (host != null) return;
        TabHost made = new TabHost(this, null);
        made.setId(android.R.id.tabhost);
        android.widget.LinearLayout all = new android.widget.LinearLayout(this);
        all.setOrientation(android.widget.LinearLayout.VERTICAL);
        TabWidget tabs = new TabWidget(this);
        tabs.setId(android.R.id.tabs);
        all.addView(tabs, -1, -2);
        android.widget.FrameLayout content = new android.widget.FrameLayout(this);
        content.setId(android.R.id.tabcontent);
        all.addView(content, -1, -1);
        made.addView(all, -1, -1);
        setContentView(made);
    }

    protected void onChildTitleChanged(Activity child, CharSequence title) {
        if (getLocalActivityManager().getCurrentActivity() != child) return;
        View tab = host.getCurrentTabView();
        if (tab instanceof TextView) ((TextView) tab).setText(title);
    }

    public TabHost getTabHost() {
        need();
        return host;
    }

    public TabWidget getTabWidget() { return getTabHost().getTabWidget(); }
}
