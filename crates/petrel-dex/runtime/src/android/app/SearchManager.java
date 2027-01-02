// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;

public class SearchManager {
    public static final char MENU_KEY = 's';
    public static final int MENU_KEYCODE = 47, FLAG_QUERY_REFINEMENT = 1;
    public static final String QUERY = "query", USER_QUERY = "user_query", APP_DATA = "app_data", ACTION_KEY = "action_key",
        EXTRA_DATA_KEY = "intent_extra_data_key", EXTRA_SELECT_QUERY = "select_query", EXTRA_NEW_SEARCH = "new_search",
        EXTRA_WEB_SEARCH_PENDINGINTENT = "web_search_pendingintent", CURSOR_EXTRA_KEY_IN_PROGRESS = "in_progress",
        ACTION_MSG = "action_msg", SUGGEST_URI_PATH_QUERY = "search_suggest_query",
        SUGGEST_MIME_TYPE = "vnd.android.cursor.dir/vnd.android.search.suggest",
        SUGGEST_URI_PATH_SHORTCUT = "search_suggest_shortcut",
        SHORTCUT_MIME_TYPE = "vnd.android.cursor.item/vnd.android.search.suggest",
        SUGGEST_COLUMN_FORMAT = "suggest_format", SUGGEST_COLUMN_TEXT_1 = "suggest_text_1",
        SUGGEST_COLUMN_TEXT_2 = "suggest_text_2", SUGGEST_COLUMN_TEXT_2_URL = "suggest_text_2_url",
        SUGGEST_COLUMN_ICON_1 = "suggest_icon_1", SUGGEST_COLUMN_ICON_2 = "suggest_icon_2",
        SUGGEST_COLUMN_RESULT_CARD_IMAGE = "suggest_result_card_image",
        SUGGEST_COLUMN_INTENT_ACTION = "suggest_intent_action", SUGGEST_COLUMN_INTENT_DATA = "suggest_intent_data",
        SUGGEST_COLUMN_INTENT_EXTRA_DATA = "suggest_intent_extra_data",
        SUGGEST_COLUMN_INTENT_DATA_ID = "suggest_intent_data_id", SUGGEST_COLUMN_QUERY = "suggest_intent_query",
        SUGGEST_COLUMN_SHORTCUT_ID = "suggest_shortcut_id",
        SUGGEST_COLUMN_SPINNER_WHILE_REFRESHING = "suggest_spinner_while_refreshing",
        SUGGEST_COLUMN_CONTENT_TYPE = "suggest_content_type", SUGGEST_COLUMN_IS_LIVE = "suggest_is_live",
        SUGGEST_COLUMN_VIDEO_WIDTH = "suggest_video_width", SUGGEST_COLUMN_VIDEO_HEIGHT = "suggest_video_height",
        SUGGEST_COLUMN_AUDIO_CHANNEL_CONFIG = "suggest_audio_channel_config",
        SUGGEST_COLUMN_PURCHASE_PRICE = "suggest_purchase_price", SUGGEST_COLUMN_RENTAL_PRICE = "suggest_rental_price",
        SUGGEST_COLUMN_RATING_STYLE = "suggest_rating_style", SUGGEST_COLUMN_RATING_SCORE = "suggest_rating_score",
        SUGGEST_COLUMN_PRODUCTION_YEAR = "suggest_production_year", SUGGEST_COLUMN_DURATION = "suggest_duration",
        SUGGEST_COLUMN_FLAGS = "suggest_flags", SUGGEST_COLUMN_LAST_ACCESS_HINT = "suggest_last_access_hint",
        SUGGEST_NEVER_MAKE_SHORTCUT = "_-1", SUGGEST_PARAMETER_LIMIT = "limit",
        INTENT_ACTION_GLOBAL_SEARCH = "android.search.action.GLOBAL_SEARCH",
        INTENT_ACTION_SEARCH_SETTINGS = "android.search.action.SEARCH_SETTINGS",
        INTENT_ACTION_WEB_SEARCH_SETTINGS = "android.search.action.WEB_SEARCH_SETTINGS",
        INTENT_ACTION_SEARCHABLES_CHANGED = "android.search.action.SEARCHABLES_CHANGED",
        INTENT_GLOBAL_SEARCH_ACTIVITY_CHANGED = "android.search.action.GLOBAL_SEARCH_ACTIVITY_CHANGED",
        INTENT_ACTION_SEARCH_SETTINGS_CHANGED = "android.search.action.SETTINGS_CHANGED";

    public interface OnDismissListener {
        void onDismiss();
    }

    public interface OnCancelListener {
        void onCancel();
    }

    private SearchManager() {}

    /** What the manifest says of an activity that can search. */
    public SearchableInfo getSearchableInfo(ComponentName name) { return name == null ? null : SearchableInfo.petrelOf(name); }

    public java.util.List<SearchableInfo> getSearchablesInGlobalSearch() { return new java.util.ArrayList<>(); }
    public ComponentName getGlobalSearchActivity() { return null; }
    public void startSearch(String query, boolean select, ComponentName launcher, Bundle data, boolean global) {}
    public void triggerSearch(String query, ComponentName launcher, Bundle data) {}
    public void stopSearch() {}
    public void setOnDismissListener(OnDismissListener listener) {}
    public void setOnCancelListener(OnCancelListener listener) {}
    public boolean isVisible() { return false; }
}
