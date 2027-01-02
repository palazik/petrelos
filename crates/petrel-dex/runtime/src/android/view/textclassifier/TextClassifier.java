// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

import android.os.LocaleList;

/** Nobody looks for addresses and numbers in what somebody writes, so nothing is ever found in it. */
public interface TextClassifier {
    String TYPE_UNKNOWN = "", TYPE_OTHER = "other", TYPE_EMAIL = "email", TYPE_PHONE = "phone", TYPE_ADDRESS = "address", TYPE_URL = "url", TYPE_DATE = "date", TYPE_DATE_TIME = "datetime",
        TYPE_FLIGHT_NUMBER = "flight", HINT_TEXT_IS_EDITABLE = "android.text_is_editable", HINT_TEXT_IS_NOT_EDITABLE = "android.text_is_not_editable", WIDGET_TYPE_TEXTVIEW = "textview",
        WIDGET_TYPE_EDITTEXT = "edittext", WIDGET_TYPE_UNSELECTABLE_TEXTVIEW = "nosel-textview", WIDGET_TYPE_WEBVIEW = "webview", WIDGET_TYPE_EDIT_WEBVIEW = "edit-webview",
        WIDGET_TYPE_CUSTOM_TEXTVIEW = "customview", WIDGET_TYPE_CUSTOM_EDITTEXT = "customedit", WIDGET_TYPE_CUSTOM_UNSELECTABLE_TEXTVIEW = "nosel-customview",
        WIDGET_TYPE_NOTIFICATION = "notification", WIDGET_TYPE_CLIPBOARD = "clipboard", WIDGET_TYPE_UNKNOWN = "unknown",
        EXTRA_FROM_TEXT_CLASSIFIER = "android.view.textclassifier.extra.FROM_TEXT_CLASSIFIER";
    TextClassifier NO_OP = new TextClassifier() {};

    default TextSelection suggestSelection(TextSelection.Request request) { return new TextSelection.Builder(request.getStartIndex(), request.getEndIndex()).build(); }
    default TextSelection suggestSelection(CharSequence text, int start, int end, LocaleList languages) { return suggestSelection(new TextSelection.Request.Builder(text, start, end).setDefaultLocales(languages).build()); }
    default TextClassification classifyText(TextClassification.Request request) { return TextClassification.EMPTY; }
    default TextClassification classifyText(CharSequence text, int start, int end, LocaleList languages) { return classifyText(new TextClassification.Request.Builder(text, start, end).setDefaultLocales(languages).build()); }
    default int getMaxGenerateLinksTextLength() { return Integer.MAX_VALUE; }
    default void destroy() {}
    default boolean isDestroyed() { return false; }
}
