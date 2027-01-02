// SPDX-License-Identifier: GPL-3.0-or-later
package android.speech.tts;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** No voice can read texts here, and apps are told so as Android tells it: the start fails. */
public class TextToSpeech {
    public static final int SUCCESS = 0, ERROR = -1, STOPPED = -2, ERROR_SYNTHESIS = -3, ERROR_SERVICE = -4, ERROR_OUTPUT = -5, ERROR_NETWORK = -6, ERROR_NETWORK_TIMEOUT = -7, ERROR_INVALID_REQUEST = -8,
        ERROR_NOT_INSTALLED_YET = -9, QUEUE_FLUSH = 0, QUEUE_ADD = 1, LANG_AVAILABLE = 0, LANG_COUNTRY_AVAILABLE = 1, LANG_COUNTRY_VAR_AVAILABLE = 2, LANG_MISSING_DATA = -1, LANG_NOT_SUPPORTED = -2;
    public static final String ACTION_TTS_QUEUE_PROCESSING_COMPLETED = "android.speech.tts.TTS_QUEUE_PROCESSING_COMPLETED";

    public interface OnInitListener { void onInit(int status); }
    public interface OnUtteranceCompletedListener { void onUtteranceCompleted(String id); }

    public static class EngineInfo {
        public String name, label;
        public int icon;
    }

    public class Engine {
        public static final int DEFAULT_STREAM = 3, CHECK_VOICE_DATA_PASS = 1, CHECK_VOICE_DATA_FAIL = 0;
        public static final String INTENT_ACTION_TTS_SERVICE = "android.intent.action.TTS_SERVICE", ACTION_INSTALL_TTS_DATA = "android.speech.tts.engine.INSTALL_TTS_DATA",
            ACTION_CHECK_TTS_DATA = "android.speech.tts.engine.CHECK_TTS_DATA", ACTION_TTS_DATA_INSTALLED = "android.speech.tts.engine.TTS_DATA_INSTALLED", KEY_PARAM_STREAM = "streamType",
            KEY_PARAM_UTTERANCE_ID = "utteranceId", KEY_PARAM_VOLUME = "volume", KEY_PARAM_PAN = "pan", KEY_PARAM_SESSION_ID = "sessionId", EXTRA_AVAILABLE_VOICES = "availableVoices";
    }

    public TextToSpeech(Context context, OnInitListener listener) {
        if (listener != null) new Handler(Looper.getMainLooper()).post(() -> listener.onInit(ERROR));
    }

    public TextToSpeech(Context context, OnInitListener listener, String engine) { this(context, listener); }
    public static int getMaxSpeechInputLength() { return 4000; }
    public void shutdown() {}
    public int stop() { return ERROR; }
    public boolean isSpeaking() { return false; }
    public int speak(CharSequence text, int mode, Bundle parameters, String id) { return ERROR; }
    public int speak(String text, int mode, HashMap<String, String> parameters) { return ERROR; }
    public int playSilentUtterance(long millis, int mode, String id) { return ERROR; }
    public int playEarcon(String name, int mode, Bundle parameters, String id) { return ERROR; }
    public int synthesizeToFile(CharSequence text, Bundle parameters, File file, String id) { return ERROR; }
    public int addSpeech(String text, String packageName, int id) { return ERROR; }
    public int addEarcon(String text, String packageName, int id) { return ERROR; }
    public int setSpeechRate(float rate) { return ERROR; }
    public int setPitch(float pitch) { return ERROR; }
    public int setAudioAttributes(android.media.AudioAttributes attributes) { return ERROR; }
    public int setLanguage(Locale locale) { return LANG_NOT_SUPPORTED; }
    public int isLanguageAvailable(Locale locale) { return LANG_NOT_SUPPORTED; }
    public Locale getLanguage() { return null; }
    public Set<Locale> getAvailableLanguages() { return Collections.emptySet(); }
    public Set<Voice> getVoices() { return Collections.emptySet(); }
    public Voice getVoice() { return null; }
    public Voice getDefaultVoice() { return null; }
    public int setVoice(Voice voice) { return ERROR; }
    public int setOnUtteranceProgressListener(UtteranceProgressListener listener) { return SUCCESS; }
    public int setOnUtteranceCompletedListener(OnUtteranceCompletedListener listener) { return SUCCESS; }
    public String getDefaultEngine() { return null; }
    public List<EngineInfo> getEngines() { return new ArrayList<>(); }
}
