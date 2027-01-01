// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class RemoteInput implements Parcelable {
    public static final String RESULTS_CLIP_LABEL = "android.remoteinput.results", EXTRA_RESULTS_DATA = "android.remoteinput.resultsData";
    private static final String TYPED = "android.remoteinput.dataTypeResultsData", SOURCE = "android.remoteinput.resultsSource";
    public static final int SOURCE_FREE_FORM_INPUT = 0, SOURCE_CHOICE = 1, EDIT_CHOICES_BEFORE_SENDING_AUTO = 0, EDIT_CHOICES_BEFORE_SENDING_DISABLED = 1,
        EDIT_CHOICES_BEFORE_SENDING_ENABLED = 2;
    public static final Parcelable.Creator<RemoteInput> CREATOR = new Parcelable.Creator<RemoteInput>() {
        public RemoteInput createFromParcel(Parcel in) { return (RemoteInput) in.readValue(null); }
        public RemoteInput[] newArray(int size) { return new RemoteInput[size]; }
    };

    private final String key;
    private final CharSequence label;
    private final CharSequence[] choices;
    private final boolean free;
    private final int edit;
    private final Bundle extras;
    private final HashSet<String> types;

    private RemoteInput(Builder from) {
        key = from.key;
        label = from.label;
        choices = from.choices;
        free = from.free;
        edit = from.edit;
        extras = from.extras;
        types = from.types;
    }

    public String getResultKey() { return key; }
    public CharSequence getLabel() { return label; }
    public CharSequence[] getChoices() { return choices; }
    public Set<String> getAllowedDataTypes() { return types; }
    public boolean isDataOnly() { return !free && (choices == null || choices.length == 0) && !types.isEmpty(); }
    public boolean getAllowFreeFormInput() { return free; }
    public int getEditChoicesBeforeSending() { return edit; }
    public Bundle getExtras() { return extras; }

    private static Intent held(Intent intent) {
        ClipData clip = intent.getClipData();
        return clip == null || clip.getItemCount() == 0 || !RESULTS_CLIP_LABEL.contentEquals(String.valueOf(clip.getDescription().getLabel())) ? null : clip.getItemAt(0).getIntent();
    }

    private static Intent holder(Intent intent) {
        Intent out = held(intent);
        return out == null ? new Intent() : out;
    }

    public static Bundle getResultsFromIntent(Intent intent) {
        Intent held = held(intent);
        return held == null ? null : held.getBundleExtra(EXTRA_RESULTS_DATA);
    }

    public static Map<String, Uri> getDataResultsFromIntent(Intent intent, String key) {
        Intent held = held(intent);
        Bundle all = held == null ? null : held.getBundleExtra(TYPED + key);
        if (all == null) return null;
        HashMap<String, Uri> out = new HashMap<>();
        for (String type : all.keySet()) out.put(type, Uri.parse(all.getString(type)));
        return out.isEmpty() ? null : out;
    }

    public static void addResultsToIntent(RemoteInput[] inputs, Intent intent, Bundle results) {
        Intent held = holder(intent);
        Bundle all = held.getBundleExtra(EXTRA_RESULTS_DATA);
        if (all == null) all = new Bundle();
        for (RemoteInput one : inputs) {
            Object found = results.get(one.key);
            if (found instanceof CharSequence) all.putCharSequence(one.key, (CharSequence) found);
        }
        held.putExtra(EXTRA_RESULTS_DATA, all);
        intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, held));
    }

    public static void addDataResultToIntent(RemoteInput input, Intent intent, Map<String, Uri> results) {
        Intent held = holder(intent);
        Bundle all = new Bundle();
        for (Map.Entry<String, Uri> one : results.entrySet()) if (one.getValue() != null) all.putString(one.getKey(), one.getValue().toString());
        held.putExtra(TYPED + input.key, all);
        intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, held));
    }

    public static void setResultsSource(Intent intent, int source) {
        Intent held = holder(intent);
        held.putExtra(SOURCE, source);
        intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, held));
    }

    public static int getResultsSource(Intent intent) { return held(intent) == null ? SOURCE_FREE_FORM_INPUT : held(intent).getIntExtra(SOURCE, SOURCE_FREE_FORM_INPUT); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public static final class Builder {
        private final String key;
        private final Bundle extras = new Bundle();
        private final HashSet<String> types = new HashSet<>();
        private CharSequence label;
        private CharSequence[] choices;
        private boolean free = true;
        private int edit;

        public Builder(String key) {
            if (key == null) throw new IllegalArgumentException("Result key can't be null");
            this.key = key;
        }

        public Builder setLabel(CharSequence label) { this.label = label; return this; }
        public Builder setChoices(CharSequence[] choices) { this.choices = choices; return this; }
        public Builder setAllowFreeFormInput(boolean on) { free = on; return this; }
        public Builder setEditChoicesBeforeSending(int how) { edit = how; return this; }
        public Bundle getExtras() { return extras; }

        public Builder setAllowDataType(String type, boolean on) {
            if (on) types.add(type);
            else types.remove(type);
            return this;
        }

        public Builder addExtras(Bundle more) {
            if (more != null) extras.putAll(more);
            return this;
        }

        public RemoteInput build() { return new RemoteInput(this); }
    }
}
