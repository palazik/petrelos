// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.media.RingtoneManager;
import android.net.Uri;
import android.text.TextUtils;
import android.util.AttributeSet;

@Deprecated
public class RingtonePreference extends Preference implements PreferenceManager.OnActivityResultListener {
    private static final int[] LOOK = {android.R.attr.ringtoneType, android.R.attr.showDefault, android.R.attr.showSilent};
    private int type, request;
    private boolean showDefault, showSilent;

    public RingtonePreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        type = look.getInt(0, RingtoneManager.TYPE_RINGTONE);
        showDefault = look.getBoolean(1, true);
        showSilent = look.getBoolean(2, true);
        look.recycle();
    }

    public RingtonePreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public RingtonePreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.ringtonePreferenceStyle); }
    public RingtonePreference(Context context) { this(context, null); }

    public int getRingtoneType() { return type; }
    public void setRingtoneType(int type) { this.type = type; }
    public boolean getShowDefault() { return showDefault; }
    public void setShowDefault(boolean show) { showDefault = show; }
    public boolean getShowSilent() { return showSilent; }
    public void setShowSilent(boolean show) { showSilent = show; }

    /** Nobody answers this here so far; then the user is told so. */
    protected void onClick() {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        onPrepareRingtonePickerIntent(intent);
        PreferenceFragment fragment = getPreferenceManager().fragment;
        try {
            if (fragment != null) fragment.startActivityForResult(intent, request);
            else getPreferenceManager().activity().startActivityForResult(intent, request);
        } catch (android.content.ActivityNotFoundException e) {
            android.widget.Toast.makeText(getContext(), "There is no app to choose a sound", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    protected void onPrepareRingtonePickerIntent(Intent intent) {
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, onRestoreRingtone());
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, showDefault);
        if (showDefault) intent.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(type));
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, showSilent);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getTitle());
    }

    protected void onSaveRingtone(Uri uri) { persistString(uri == null ? "" : uri.toString()); }

    protected Uri onRestoreRingtone() {
        String out = getPersistedString(null);
        return TextUtils.isEmpty(out) ? null : Uri.parse(out);
    }

    protected Object onGetDefaultValue(TypedArray look, int index) { return look.getString(index); }

    protected void onSetInitialValue(boolean restore, Object value) {
        String text = (String) value;
        if (!restore && !TextUtils.isEmpty(text)) onSaveRingtone(Uri.parse(text));
    }

    protected void onAttachedToHierarchy(PreferenceManager manager) {
        super.onAttachedToHierarchy(manager);
        manager.addResult(this);
        request = manager.request();
    }

    public boolean onActivityResult(int request, int result, Intent data) {
        if (request != this.request) return false;
        if (data == null) return true;
        Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if (callChangeListener(uri == null ? "" : uri.toString())) onSaveRingtone(uri);
        return true;
    }
}
