// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.Fragment;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

@Deprecated
public abstract class PreferenceFragment extends Fragment implements PreferenceManager.OnPreferenceTreeClickListener {
    /** An activity that wants to open the fragments of preferences itself. */
    @Deprecated
    public interface OnPreferenceStartFragmentCallback { boolean onPreferenceStartFragment(PreferenceFragment caller, Preference preference); }

    private static final String STATE = "android:preferences";
    private static final int FIRST = 100;
    private PreferenceManager manager;
    private ListView list;
    private boolean has, ready;
    private final Handler handler = new Handler();
    private final Runnable bind = this::bind;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        manager = new PreferenceManager(getActivity(), FIRST);
        manager.fragment = this;
    }

    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        ListView out = new ListView(getActivity());
        out.setId(android.R.id.list);
        out.setDivider(null);
        out.setClipToPadding(false);
        return out;
    }

    public void onActivityCreated(Bundle state) {
        super.onActivityCreated(state);
        if (has) bind();
        ready = true;
        Bundle own = state == null ? null : state.getBundle(STATE);
        if (own != null && getPreferenceScreen() != null) getPreferenceScreen().restoreHierarchyState(own);
    }

    public void onStart() {
        super.onStart();
        manager.treeClick = this;
    }

    public void onStop() {
        super.onStop();
        manager.stop();
        manager.treeClick = null;
    }

    public void onDestroyView() {
        if (list != null) list.setOnKeyListener(null);
        list = null;
        handler.removeCallbacks(bind);
        super.onDestroyView();
    }

    public void onDestroy() {
        super.onDestroy();
        manager.destroy();
    }

    public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (getPreferenceScreen() == null) return;
        Bundle own = new Bundle();
        getPreferenceScreen().saveHierarchyState(own);
        out.putBundle(STATE, own);
    }

    public void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        manager.result(request, result, data);
    }

    public PreferenceManager getPreferenceManager() { return manager; }

    public void setPreferenceScreen(PreferenceScreen screen) {
        if (!manager.setPreferences(screen) || screen == null) return;
        onUnbindPreferences();
        has = true;
        if (!ready) return;
        handler.removeCallbacks(bind);
        handler.post(bind);
    }

    public PreferenceScreen getPreferenceScreen() { return manager.getPreferenceScreen(); }

    private void need() { if (manager == null) throw new RuntimeException("This should be called after super.onCreate."); }

    public void addPreferencesFromIntent(Intent intent) {
        need();
        setPreferenceScreen(manager.inflateFromIntent(intent, getPreferenceScreen()));
    }

    public void addPreferencesFromResource(int resource) {
        need();
        setPreferenceScreen(manager.inflateFromResource(getActivity(), resource, getPreferenceScreen()));
    }

    public boolean onPreferenceTreeClick(PreferenceScreen screen, Preference preference) {
        return preference.getFragment() != null && getActivity() instanceof OnPreferenceStartFragmentCallback && ((OnPreferenceStartFragmentCallback) getActivity()).onPreferenceStartFragment(this, preference);
    }

    public Preference findPreference(CharSequence key) { return manager == null ? null : manager.findPreference(key); }

    private void bind() {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen != null && getView() != null) screen.bind(getListView());
        onBindPreferences();
    }

    protected void onBindPreferences() {}
    protected void onUnbindPreferences() {}

    public ListView getListView() {
        if (list != null) return list;
        View root = getView();
        if (root == null) throw new IllegalStateException("Content view not yet created");
        View found = root.findViewById(android.R.id.list);
        if (!(found instanceof ListView)) throw new RuntimeException("Your content must have a ListView whose id attribute is 'android.R.id.list'");
        list = (ListView) found;
        list.setOnKeyListener((view, code, event) -> {
            Object chosen = list.getSelectedItem();
            return chosen instanceof Preference && ((Preference) chosen).onKey(list.getSelectedView(), code, event);
        });
        return list;
    }

    public boolean hasListView() {
        if (list != null) return true;
        View root = getView();
        return root != null && root.findViewById(android.R.id.list) instanceof ListView;
    }
}
