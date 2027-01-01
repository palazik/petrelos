// SPDX-License-Identifier: GPL-3.0-or-later
package android.speech;

public class RecognizerIntent {
    public static final String ACTION_RECOGNIZE_SPEECH = "android.speech.action.RECOGNIZE_SPEECH", ACTION_WEB_SEARCH = "android.speech.action.WEB_SEARCH",
        EXTRA_LANGUAGE_MODEL = "android.speech.extra.LANGUAGE_MODEL", LANGUAGE_MODEL_FREE_FORM = "free_form", LANGUAGE_MODEL_WEB_SEARCH = "web_search",
        EXTRA_PROMPT = "android.speech.extra.PROMPT", EXTRA_LANGUAGE = "android.speech.extra.LANGUAGE", EXTRA_MAX_RESULTS = "android.speech.extra.MAX_RESULTS",
        EXTRA_RESULTS = "android.speech.extra.RESULTS";
    private RecognizerIntent() {}
}
