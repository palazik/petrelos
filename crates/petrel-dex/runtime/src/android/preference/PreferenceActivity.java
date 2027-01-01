// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.Fragment;
import android.app.FragmentManager;
import android.app.FragmentTransaction;
import android.app.ListActivity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;

/** A list of headers, one of their fragments, or, as it once was, the preferences themselves. There is room for one of them only. */
@Deprecated
public abstract class PreferenceActivity extends ListActivity implements PreferenceManager.OnPreferenceTreeClickListener, PreferenceFragment.OnPreferenceStartFragmentCallback {
    public static final long HEADER_ID_UNDEFINED = -1;
    public static final String EXTRA_SHOW_FRAGMENT = ":android:show_fragment", EXTRA_SHOW_FRAGMENT_ARGUMENTS = ":android:show_fragment_args", EXTRA_SHOW_FRAGMENT_TITLE = ":android:show_fragment_title",
        EXTRA_SHOW_FRAGMENT_SHORT_TITLE = ":android:show_fragment_short_title", EXTRA_NO_HEADERS = ":android:no_headers";
    private static final String HEADERS = ":android:headers", CURRENT = ":android:cur_header", STATE = ":android:preferences", BACK = ":android:prefs";
    private static final int FIRST = 100;
    private static final int[] LOOK = {android.R.attr.id, android.R.attr.title, android.R.attr.summary, android.R.attr.breadCrumbTitle, android.R.attr.breadCrumbShortTitle, android.R.attr.icon, android.R.attr.fragment};

    @Deprecated
    public static final class Header implements Parcelable {
        public long id = HEADER_ID_UNDEFINED;
        public int titleRes, summaryRes, breadCrumbTitleRes, breadCrumbShortTitleRes, iconRes;
        public CharSequence title, summary, breadCrumbTitle, breadCrumbShortTitle;
        public String fragment;
        public Bundle fragmentArguments, extras;
        public Intent intent;

        public static final Parcelable.Creator<Header> CREATOR = new Parcelable.Creator<Header>() {
            public Header createFromParcel(Parcel in) {
                Header out = new Header();
                out.readFromParcel(in);
                return out;
            }

            public Header[] newArray(int size) { return new Header[size]; }
        };

        private static CharSequence text(Resources resources, int id, CharSequence text) { return id != 0 ? resources.getText(id) : text; }
        public CharSequence getTitle(Resources resources) { return text(resources, titleRes, title); }
        public CharSequence getSummary(Resources resources) { return text(resources, summaryRes, summary); }
        public CharSequence getBreadCrumbTitle(Resources resources) { return text(resources, breadCrumbTitleRes, breadCrumbTitle); }
        public CharSequence getBreadCrumbShortTitle(Resources resources) { return text(resources, breadCrumbShortTitleRes, breadCrumbShortTitle); }
        public int describeContents() { return 0; }

        public void writeToParcel(Parcel out, int flags) {
            out.writeLong(id);
            for (int one : new int[] {titleRes, summaryRes, breadCrumbTitleRes, breadCrumbShortTitleRes, iconRes}) out.writeInt(one);
            for (Object one : new Object[] {title, summary, breadCrumbTitle, breadCrumbShortTitle, fragment, fragmentArguments, extras, intent}) out.writeValue(one);
        }

        public void readFromParcel(Parcel in) {
            id = in.readLong();
            titleRes = in.readInt();
            summaryRes = in.readInt();
            breadCrumbTitleRes = in.readInt();
            breadCrumbShortTitleRes = in.readInt();
            iconRes = in.readInt();
            title = (CharSequence) in.readValue(null);
            summary = (CharSequence) in.readValue(null);
            breadCrumbTitle = (CharSequence) in.readValue(null);
            breadCrumbShortTitle = (CharSequence) in.readValue(null);
            fragment = (String) in.readValue(null);
            fragmentArguments = (Bundle) in.readValue(null);
            extras = (Bundle) in.readValue(null);
            intent = (Intent) in.readValue(null);
        }
    }

    private final class HeaderAdapter extends BaseAdapter {
        public int getCount() { return headers.size(); }
        public Header getItem(int position) { return headers.get(position); }
        public long getItemId(int position) { return position; }

        public View getView(int position, View old, ViewGroup parent) {
            View out = old != null ? old : Rows.row(PreferenceActivity.this);
            Header one = getItem(position);
            ((TextView) out.findViewById(android.R.id.title)).setText(one.getTitle(getResources()));
            TextView summary = (TextView) out.findViewById(android.R.id.summary);
            summary.setText(one.getSummary(getResources()));
            summary.setVisibility(TextUtils.isEmpty(summary.getText()) ? View.GONE : View.VISIBLE);
            out.findViewById(android.R.id.icon_frame).setVisibility(one.iconRes == 0 ? View.GONE : View.VISIBLE);
            if (one.iconRes != 0) ((ImageView) out.findViewById(android.R.id.icon)).setImageResource(one.iconRes);
            return out;
        }
    }

    private final ArrayList<Header> headers = new ArrayList<>();
    private final Handler handler = new Handler();
    private final Runnable bind = this::bindPreferences, rebuild = this::rebuild;
    private PreferenceManager manager;
    private FrameLayout place;
    private LinearLayout footer;
    private Bundle saved;
    private boolean single;

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        ListView list = new ListView(this);
        list.setId(android.R.id.list);
        list.setDivider(null);
        all.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        place = new FrameLayout(this);
        place.setId(android.R.id.tabcontent);
        place.setVisibility(View.GONE);
        all.addView(place, new LinearLayout.LayoutParams(-1, 0, 1));
        footer = new LinearLayout(this);
        footer.setVisibility(View.GONE);
        all.addView(footer, -1, -2);
        setContentView(all);
        String first = getIntent().getStringExtra(EXTRA_SHOW_FRAGMENT);
        if (state != null) {
            ArrayList<Header> old = state.getParcelableArrayList(HEADERS);
            if (old != null) headers.addAll(old);
        } else if (first == null || !onIsHidingHeaders()) {
            onBuildHeaders(headers);
        }
        if (first != null) {
            single = true;
            if (state == null) switchToHeader(first, getIntent().getBundleExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS));
            else showPlace();
            Intent intent = getIntent();
            int title = intent.getIntExtra(EXTRA_SHOW_FRAGMENT_TITLE, 0), brief = intent.getIntExtra(EXTRA_SHOW_FRAGMENT_SHORT_TITLE, 0);
            CharSequence text = title != 0 ? getText(title) : intent.getCharSequenceExtra(EXTRA_SHOW_FRAGMENT_TITLE);
            if (text != null) showBreadCrumbs(text, brief != 0 ? getText(brief) : intent.getCharSequenceExtra(EXTRA_SHOW_FRAGMENT_SHORT_TITLE));
        } else if (!headers.isEmpty()) {
            setListAdapter(new HeaderAdapter());
        } else {
            manager = new PreferenceManager(this, FIRST);
            manager.treeClick = this;
        }
    }

    private void showPlace() {
        place.setVisibility(View.VISIBLE);
        getListView().setVisibility(View.GONE);
    }

    // ---- Headers

    public boolean hasHeaders() { return !single && !headers.isEmpty(); }
    public List<Header> getHeaders() { return headers; }
    public boolean isMultiPane() { return false; }
    public boolean onIsMultiPane() { return false; }
    public boolean onIsHidingHeaders() { return getIntent().getBooleanExtra(EXTRA_NO_HEADERS, false); }
    public Header onGetInitialHeader() { return headers.isEmpty() ? null : headers.get(0); }
    public Header onGetNewHeader() { return null; }
    public void onBuildHeaders(List<Header> out) {}

    public void invalidateHeaders() {
        handler.removeCallbacks(rebuild);
        handler.post(rebuild);
    }

    private void rebuild() {
        headers.clear();
        onBuildHeaders(headers);
        if (getListAdapter() instanceof BaseAdapter) ((BaseAdapter) getListAdapter()).notifyDataSetChanged();
    }

    public void loadHeadersFromResource(int resource, List<Header> out) {
        try (XmlResourceParser in = getResources().getXml(resource)) {
            int type = in.next();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = in.next();
            if (!"preference-headers".equals(in.getName())) throw new RuntimeException("XML document must start with <preference-headers> tag; found" + in.getName() + " at " + in.getPositionDescription());
            while ((type = in.next()) != XmlPullParser.END_DOCUMENT) {
                if (type != XmlPullParser.START_TAG || !in.getName().equals("header")) continue;
                Header one = new Header();
                TypedArray look = obtainStyledAttributes(in, LOOK);
                one.id = look.getResourceId(0, (int) HEADER_ID_UNDEFINED);
                one.titleRes = look.getResourceId(1, 0);
                if (one.titleRes == 0) one.title = look.getText(1);
                one.summaryRes = look.getResourceId(2, 0);
                if (one.summaryRes == 0) one.summary = look.getText(2);
                one.breadCrumbTitleRes = look.getResourceId(3, 0);
                if (one.breadCrumbTitleRes == 0) one.breadCrumbTitle = look.getText(3);
                one.breadCrumbShortTitleRes = look.getResourceId(4, 0);
                if (one.breadCrumbShortTitleRes == 0) one.breadCrumbShortTitle = look.getText(4);
                one.iconRes = look.getResourceId(5, 0);
                one.fragment = look.getString(6);
                look.recycle();
                Bundle extras = new Bundle();
                int depth = in.getDepth();
                while ((type = in.next()) != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || in.getDepth() > depth)) {
                    if (type != XmlPullParser.START_TAG) continue;
                    if (in.getName().equals("extra")) getResources().parseBundleExtra("extra", in, extras);
                    else if (in.getName().equals("intent")) one.intent = Intent.parseIntent(getResources(), in, in);
                }
                if (extras.size() > 0) one.fragmentArguments = extras;
                out.add(one);
            }
        } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
            throw new RuntimeException("Error parsing headers", e);
        }
    }

    /** Apps that were made for newer versions have to say which of their fragments others may open. */
    protected boolean isValidFragment(String name) {
        if (getApplicationInfo().targetSdkVersion >= 19) throw new RuntimeException("Subclasses of PreferenceActivity must override isValidFragment(String) to verify that the Fragment class is valid! " + getClass().getName() + " has not checked if fragment " + name + " is valid.");
        return true;
    }

    protected void onListItemClick(ListView list, View view, int position, long id) {
        super.onListItemClick(list, view, position, id);
        Object item = getListAdapter() == null ? null : getListAdapter().getItem(position);
        if (item instanceof Header) onHeaderClick((Header) item, position);
    }

    public void onHeaderClick(Header header, int position) {
        if (header.fragment != null) {
            boolean other = header.breadCrumbTitleRes != 0;
            startWithFragment(header.fragment, header.fragmentArguments, null, 0, other ? header.breadCrumbTitleRes : header.titleRes, other ? header.breadCrumbShortTitleRes : 0);
        } else if (header.intent != null) {
            startActivity(header.intent);
        }
    }

    public Intent onBuildStartFragmentIntent(String name, Bundle arguments, int title, int brief) {
        return new Intent(Intent.ACTION_MAIN).setClass(this, getClass()).putExtra(EXTRA_SHOW_FRAGMENT, name).putExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS, arguments)
            .putExtra(EXTRA_SHOW_FRAGMENT_TITLE, title).putExtra(EXTRA_SHOW_FRAGMENT_SHORT_TITLE, brief).putExtra(EXTRA_NO_HEADERS, true);
    }

    public void startWithFragment(String name, Bundle arguments, Fragment target, int request) { startWithFragment(name, arguments, target, request, 0, 0); }

    public void startWithFragment(String name, Bundle arguments, Fragment target, int request, int title, int brief) {
        Intent intent = onBuildStartFragmentIntent(name, arguments, title, brief);
        if (target == null) startActivity(intent);
        else target.startActivityForResult(intent, request);
    }

    public void showBreadCrumbs(CharSequence title, CharSequence brief) { setTitle(title); }
    public void setParentTitle(CharSequence title, CharSequence brief, View.OnClickListener listener) {}

    public void switchToHeader(String name, Bundle arguments) {
        getFragmentManager().popBackStack(BACK, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        if (!isValidFragment(name)) throw new IllegalArgumentException("Invalid fragment for this activity: " + name);
        showPlace();
        getFragmentManager().beginTransaction().setTransition(FragmentTransaction.TRANSIT_NONE).replace(place.getId(), Fragment.instantiate(this, name, arguments)).commitAllowingStateLoss();
    }

    public void switchToHeader(Header header) {
        if (header.fragment == null) throw new IllegalStateException("can't switch to header that has no fragment");
        switchToHeader(header.fragment, header.fragmentArguments);
    }

    public void startPreferenceFragment(Fragment fragment, boolean push) {
        FragmentTransaction change = getFragmentManager().beginTransaction().replace(place.getId(), fragment);
        if (push) change.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN).addToBackStack(BACK);
        else change.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE);
        change.commitAllowingStateLoss();
        showPlace();
    }

    public void startPreferencePanel(String name, Bundle arguments, int title, CharSequence text, Fragment target, int request) { startWithFragment(name, arguments, target, request, title, 0); }

    public void finishPreferencePanel(Fragment caller, int result, Intent data) {
        setResult(result, data);
        finish();
    }

    public boolean onPreferenceStartFragment(PreferenceFragment caller, Preference preference) {
        startPreferencePanel(preference.getFragment(), preference.getExtras(), preference.getTitleRes(), preference.getTitle(), null, 0);
        return true;
    }

    public void setListFooter(View view) {
        footer.removeAllViews();
        footer.addView(view, -1, -2);
        footer.setVisibility(View.VISIBLE);
    }

    // ---- As it once was

    private void need() { if (manager == null) throw new RuntimeException(getListAdapter() == null ? "This should be called after super.onCreate." : "Modern two-pane PreferenceActivity requires use of a PreferenceFragment"); }

    private void bindPreferences() {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) return;
        screen.bind(getListView());
        if (saved != null) super.onRestoreInstanceState(saved);
        saved = null;
    }

    public PreferenceManager getPreferenceManager() { return manager; }

    public void setPreferenceScreen(PreferenceScreen screen) {
        need();
        if (!manager.setPreferences(screen) || screen == null) return;
        handler.removeCallbacks(bind);
        handler.post(bind);
        CharSequence title = screen.getTitle();
        if (title != null) setTitle(title);
    }

    public PreferenceScreen getPreferenceScreen() { return manager == null ? null : manager.getPreferenceScreen(); }

    public void addPreferencesFromIntent(Intent intent) {
        need();
        setPreferenceScreen(manager.inflateFromIntent(intent, getPreferenceScreen()));
    }

    public void addPreferencesFromResource(int resource) {
        need();
        setPreferenceScreen(manager.inflateFromResource(this, resource, getPreferenceScreen()));
    }

    public boolean onPreferenceTreeClick(PreferenceScreen screen, Preference preference) { return false; }
    public Preference findPreference(CharSequence key) { return manager == null ? null : manager.findPreference(key); }

    protected void onStop() {
        super.onStop();
        if (manager != null) manager.stop();
    }

    protected void onDestroy() {
        handler.removeCallbacks(bind);
        handler.removeCallbacks(rebuild);
        super.onDestroy();
        if (manager != null) manager.destroy();
    }

    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (!headers.isEmpty()) out.putParcelableArrayList(HEADERS, headers);
        if (getPreferenceScreen() == null) return;
        Bundle own = new Bundle();
        getPreferenceScreen().saveHierarchyState(own);
        out.putBundle(STATE, own);
    }

    protected void onRestoreInstanceState(Bundle state) {
        Bundle own = state.getBundle(STATE);
        if (own != null && getPreferenceScreen() != null) {
            getPreferenceScreen().restoreHierarchyState(own);
            // The list gets its place back once its rows are there.
            saved = state;
            return;
        }
        super.onRestoreInstanceState(state);
    }

    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (manager != null) manager.result(request, result, data);
    }

    protected void onNewIntent(Intent intent) { if (manager != null) manager.closeAll(); }
}
