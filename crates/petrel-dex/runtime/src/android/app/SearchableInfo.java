// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.content.res.TypedArray;
import petrel.BlockParser;

public final class SearchableInfo {
    private static final int[] LOOK = {android.R.attr.label, android.R.attr.hint, android.R.attr.icon, android.R.attr.searchButtonText, android.R.attr.inputType,
        android.R.attr.imeOptions, android.R.attr.searchMode, android.R.attr.searchSuggestAuthority, android.R.attr.searchSuggestPath, android.R.attr.searchSuggestSelection,
        android.R.attr.searchSuggestIntentAction, android.R.attr.searchSuggestIntentData, android.R.attr.searchSuggestThreshold, android.R.attr.searchSettingsDescription,
        android.R.attr.autoUrlDetect, android.R.attr.includeInGlobalSearch, android.R.attr.queryAfterZeroResults};

    private final ComponentName activity;
    private final int[] numbers = new int[LOOK.length];
    private final String[] texts = new String[LOOK.length];

    private SearchableInfo(ComponentName activity, BlockParser in) {
        this.activity = activity;
        TypedArray look = petrel.AppContext.app().getResources().obtainAttributes(in, LOOK);
        for (int i = 0; i < LOOK.length; i++) {
            boolean number = i == 4 || i == 5 || i == 6 || i == 12;
            numbers[i] = number ? look.getInt(i, i == 4 ? 1 : i == 5 ? 2 : 0) : i >= 14 ? look.getBoolean(i, false) ? 1 : 0 : look.getResourceId(i, 0);
            if (i >= 7 && i <= 11) texts[i] = look.getString(i);
        }
        look.recycle();
    }

    static SearchableInfo petrelOf(ComponentName name) {
        ActivityInfo info = petrel.Manifest.find(petrel.Manifest.get().activities, name.getClassName());
        int id = info == null || info.metaData == null ? 0 : info.metaData.getInt("android.app.searchable");
        if (id == 0) return null;
        BlockParser in = (BlockParser) petrel.AppContext.app().getResources().getXml(id);
        for (int type = in.next(); type != BlockParser.END_DOCUMENT; type = in.next()) {
            if (type == BlockParser.START_TAG && in.getName().equals("searchable")) return new SearchableInfo(name, in);
        }
        return null;
    }

    public ComponentName getSearchActivity() { return activity; }
    public int getHintId() { return numbers[1]; }
    public int getInputType() { return numbers[4]; }
    public int getImeOptions() { return numbers[5]; }
    public boolean shouldRewriteQueryFromData() { return (numbers[6] & 16) != 0; }
    public boolean shouldRewriteQueryFromText() { return (numbers[6] & 32) != 0; }
    public String getSuggestAuthority() { return texts[7]; }
    public String getSuggestPackage() { return texts[7] == null ? null : activity.getPackageName(); }
    public String getSuggestPath() { return texts[8]; }
    public String getSuggestSelection() { return texts[9]; }
    public String getSuggestIntentAction() { return texts[10]; }
    public String getSuggestIntentData() { return texts[11]; }
    public int getSuggestThreshold() { return numbers[12]; }
    public int getSettingsDescriptionId() { return numbers[13]; }
    public boolean autoUrlDetect() { return numbers[14] != 0; }
    public boolean shouldIncludeInGlobalSearch() { return numbers[15] != 0; }
    public boolean queryAfterZeroResults() { return numbers[16] != 0; }
    // Nobody listens here.
    public boolean getVoiceSearchEnabled() { return false; }
    public boolean getVoiceSearchLaunchWebSearch() { return false; }
    public boolean getVoiceSearchLaunchRecognizer() { return false; }
    public int getVoiceLanguageModeId() { return 0; }
    public int getVoicePromptTextId() { return 0; }
    public int getVoiceLanguageId() { return 0; }
    public int getVoiceMaxResults() { return 0; }
}
