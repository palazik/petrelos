// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** News for the user. PetrelOS keeps them, but has no place yet where it shows them. */
public class Notification implements Parcelable {
    public static final int FOREGROUND_SERVICE_DEFAULT = 0, FOREGROUND_SERVICE_IMMEDIATE = 1,
        FOREGROUND_SERVICE_DEFERRED = 2, DEFAULT_ALL = -1, DEFAULT_SOUND = 1, DEFAULT_VIBRATE = 2, DEFAULT_LIGHTS = 4,
        STREAM_DEFAULT = -1, FLAG_SHOW_LIGHTS = 1, FLAG_ONGOING_EVENT = 2, FLAG_INSISTENT = 4, FLAG_ONLY_ALERT_ONCE = 8,
        FLAG_AUTO_CANCEL = 16, FLAG_NO_CLEAR = 32, FLAG_FOREGROUND_SERVICE = 64, FLAG_HIGH_PRIORITY = 128,
        FLAG_LOCAL_ONLY = 256, FLAG_GROUP_SUMMARY = 512, FLAG_AUTOGROUP_SUMMARY = 1024, FLAG_CAN_COLORIZE = 2048,
        FLAG_BUBBLE = 4096, FLAG_NO_DISMISS = 8192, FLAG_FSI_REQUESTED_BUT_DENIED = 16384,
        FLAG_USER_INITIATED_JOB = 32768, FLAG_LIFETIME_EXTENDED_BY_DIRECT_REPLY = 65536, FLAG_SILENT = 131072,
        FLAG_PROMOTED_ONGOING = 262144, PRIORITY_DEFAULT = 0, PRIORITY_LOW = -1, PRIORITY_MIN = -2, PRIORITY_HIGH = 1,
        PRIORITY_MAX = 2, COLOR_DEFAULT = 0, VISIBILITY_PUBLIC = 1, VISIBILITY_PRIVATE = 0, VISIBILITY_SECRET = -1,
        GROUP_ALERT_ALL = 0, GROUP_ALERT_SUMMARY = 1, GROUP_ALERT_CHILDREN = 2, BADGE_ICON_NONE = 0,
        BADGE_ICON_SMALL = 1, BADGE_ICON_LARGE = 2;
    public static final String INTENT_CATEGORY_NOTIFICATION_PREFERENCES = "android.intent.category.NOTIFICATION_PREFERENCES",
        EXTRA_CHANNEL_ID = "android.intent.extra.CHANNEL_ID",
        EXTRA_CHANNEL_GROUP_ID = "android.intent.extra.CHANNEL_GROUP_ID",
        EXTRA_NOTIFICATION_TAG = "android.intent.extra.NOTIFICATION_TAG",
        EXTRA_NOTIFICATION_ID = "android.intent.extra.NOTIFICATION_ID",
        EXTRA_REMOTE_INPUT_DRAFT = "android.remoteInputDraft", EXTRA_PREFER_SMALL_ICON = "android.app.preferSmallIcon",
        CATEGORY_CALL = "call", CATEGORY_NAVIGATION = "navigation", CATEGORY_MESSAGE = "msg", CATEGORY_EMAIL = "email",
        CATEGORY_EVENT = "event", CATEGORY_PROMO = "promo", CATEGORY_ALARM = "alarm", CATEGORY_PROGRESS = "progress",
        CATEGORY_SOCIAL = "social", CATEGORY_ERROR = "err", CATEGORY_TRANSPORT = "transport", CATEGORY_SYSTEM = "sys",
        CATEGORY_SERVICE = "service", CATEGORY_RECOMMENDATION = "recommendation", CATEGORY_STATUS = "status",
        CATEGORY_REMINDER = "reminder", CATEGORY_CAR_EMERGENCY = "car_emergency", CATEGORY_CAR_WARNING = "car_warning",
        CATEGORY_CAR_INFORMATION = "car_information", CATEGORY_WORKOUT = "workout",
        CATEGORY_LOCATION_SHARING = "location_sharing", CATEGORY_STOPWATCH = "stopwatch",
        CATEGORY_MISSED_CALL = "missed_call", CATEGORY_VOICEMAIL = "voicemail",
        EXTRA_APP_SUMMARIZATION = "android.app.extra.app_summarization", EXTRA_TITLE = "android.title",
        EXTRA_TITLE_BIG = "android.title.big", EXTRA_TEXT = "android.text", EXTRA_SUB_TEXT = "android.subText",
        EXTRA_REMOTE_INPUT_HISTORY = "android.remoteInputHistory",
        EXTRA_REMOTE_INPUT_HISTORY_ITEMS = "android.remoteInputHistoryItems",
        EXTRA_SHOW_REMOTE_INPUT_SPINNER = "android.remoteInputSpinner",
        EXTRA_HIDE_SMART_REPLIES = "android.hideSmartReplies", EXTRA_INFO_TEXT = "android.infoText",
        EXTRA_SUMMARY_TEXT = "android.summaryText", EXTRA_BIG_TEXT = "android.bigText",
        EXTRA_SHORT_CRITICAL_TEXT = "android.shortCriticalText", EXTRA_SMALL_ICON = "android.icon",
        EXTRA_LARGE_ICON = "android.largeIcon", EXTRA_LARGE_ICON_BIG = "android.largeIcon.big",
        EXTRA_PROGRESS = "android.progress", EXTRA_PROGRESS_MAX = "android.progressMax",
        EXTRA_PROGRESS_INDETERMINATE = "android.progressIndeterminate",
        EXTRA_SHOW_CHRONOMETER = "android.showChronometer",
        EXTRA_CHRONOMETER_COUNT_DOWN = "android.chronometerCountDown", EXTRA_SHOW_WHEN = "android.showWhen",
        EXTRA_PICTURE = "android.picture", EXTRA_PICTURE_ICON = "android.pictureIcon",
        EXTRA_PICTURE_CONTENT_DESCRIPTION = "android.pictureContentDescription",
        EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED = "android.showBigPictureWhenCollapsed",
        EXTRA_TEXT_LINES = "android.textLines", EXTRA_TEMPLATE = "android.template", EXTRA_PEOPLE = "android.people",
        EXTRA_PEOPLE_LIST = "android.people.list", EXTRA_ALLOW_DURING_SETUP = "android.allowDuringSetup",
        EXTRA_BACKGROUND_IMAGE_URI = "android.backgroundImageUri", EXTRA_MEDIA_SESSION = "android.mediaSession",
        EXTRA_MEDIA_REMOTE_DEVICE = "android.mediaRemoteDevice", EXTRA_MEDIA_REMOTE_ICON = "android.mediaRemoteIcon",
        EXTRA_MEDIA_REMOTE_INTENT = "android.mediaRemoteIntent", EXTRA_COMPACT_ACTIONS = "android.compactActions",
        EXTRA_SELF_DISPLAY_NAME = "android.selfDisplayName", EXTRA_MESSAGING_PERSON = "android.messagingUser",
        EXTRA_CONVERSATION_TITLE = "android.conversationTitle", EXTRA_CONVERSATION_ICON = "android.conversationIcon",
        EXTRA_CONVERSATION_UNREAD_MESSAGE_COUNT = "android.conversationUnreadMessageCount",
        EXTRA_MESSAGES = "android.messages", EXTRA_HISTORIC_MESSAGES = "android.messages.historic",
        EXTRA_IS_GROUP_CONVERSATION = "android.isGroupConversation", EXTRA_CALL_TYPE = "android.callType",
        EXTRA_CALL_IS_VIDEO = "android.callIsVideo", EXTRA_CALL_PERSON = "android.callPerson",
        EXTRA_VERIFICATION_ICON = "android.verificationIcon", EXTRA_VERIFICATION_TEXT = "android.verificationText",
        EXTRA_ANSWER_INTENT = "android.answerIntent", EXTRA_DECLINE_INTENT = "android.declineIntent",
        EXTRA_HANG_UP_INTENT = "android.hangUpIntent", EXTRA_ANSWER_COLOR = "android.answerColor",
        EXTRA_DECLINE_COLOR = "android.declineColor", EXTRA_COLORIZED = "android.colorized",
        EXTRA_PROGRESS_SEGMENTS = "android.progressSegments", EXTRA_PROGRESS_POINTS = "android.progressPoints",
        EXTRA_STYLED_BY_PROGRESS = "android.styledByProgress",
        EXTRA_PROGRESS_TRACKER_ICON = "android.progressTrackerIcon",
        EXTRA_PROGRESS_START_ICON = "android.progressStartIcon", EXTRA_PROGRESS_END_ICON = "android.progressEndIcon",
        EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing",
        EXTRA_AUDIO_CONTENTS_URI = "android.audioContents", EXTRA_SUBSTITUTE_APP_NAME = "android.substName",
        EXTRA_FOREGROUND_APPS = "android.foregroundApps",
        EXTRA_HIDE_STATUS_BAR_NOTIFICATION = "android.hideStatusBarNotification",
        EXTRA_SUMMARIZED_CONTENT = "android.summarization";
    public static final Parcelable.Creator<Notification> CREATOR = new Parcelable.Creator<Notification>() {
        public Notification createFromParcel(Parcel in) { return (Notification) in.readValue(null); }
        public Notification[] newArray(int size) { return new Notification[size]; }
    };

    public long when;
    public int icon, iconLevel, number, audioStreamType = -1, ledARGB, ledOnMS, ledOffMS, defaults, flags, priority, color = COLOR_DEFAULT, visibility;
    public PendingIntent contentIntent, deleteIntent, fullScreenIntent;
    public CharSequence tickerText;
    public RemoteViews tickerView, contentView, bigContentView, headsUpContentView;
    public Bitmap largeIcon;
    public Uri sound;
    public AudioAttributes audioAttributes;
    public long[] vibrate;
    public String category;
    public Bundle extras = new Bundle();
    public Action[] actions;
    public Notification publicVersion;
    private String channel, group, sortKey, shortcut;
    private int badge, alert;
    private long timeout;
    private Icon smallIcon, bigIcon;
    private CharSequence settings;
    private boolean bubbles = true;

    public Notification() {
        when = System.currentTimeMillis();
    }

    public Notification(int icon, CharSequence ticker, long when) {
        this.icon = icon;
        tickerText = ticker;
        this.when = when;
    }

    public Notification(Parcel in) {
        ((Notification) in.readValue(null)).cloneTo(this);
    }

    public Notification clone() {
        Notification out = new Notification();
        cloneTo(out);
        return out;
    }

    private void cloneTo(Notification out) {
        out.when = when;
        out.icon = icon;
        out.iconLevel = iconLevel;
        out.number = number;
        out.audioStreamType = audioStreamType;
        out.ledARGB = ledARGB;
        out.ledOnMS = ledOnMS;
        out.ledOffMS = ledOffMS;
        out.defaults = defaults;
        out.flags = flags;
        out.priority = priority;
        out.color = color;
        out.visibility = visibility;
        out.contentIntent = contentIntent;
        out.deleteIntent = deleteIntent;
        out.fullScreenIntent = fullScreenIntent;
        out.tickerText = tickerText;
        out.contentView = contentView;
        out.bigContentView = bigContentView;
        out.headsUpContentView = headsUpContentView;
        out.largeIcon = largeIcon;
        out.sound = sound;
        out.audioAttributes = audioAttributes;
        out.vibrate = vibrate;
        out.category = category;
        out.extras = new Bundle(extras);
        out.actions = actions;
        out.publicVersion = publicVersion;
        out.channel = channel;
        out.group = group;
        out.sortKey = sortKey;
        out.shortcut = shortcut;
        out.badge = badge;
        out.alert = alert;
        out.timeout = timeout;
        out.smallIcon = smallIcon;
        out.bigIcon = bigIcon;
        out.settings = settings;
        out.bubbles = bubbles;
    }

    public void setLatestEventInfo(Context context, CharSequence title, CharSequence text, PendingIntent intent) {
        extras.putCharSequence(EXTRA_TITLE, title);
        extras.putCharSequence(EXTRA_TEXT, text);
        contentIntent = intent;
    }

    public String getChannelId() { return channel; }
    public String getGroup() { return group; }
    public String getSortKey() { return sortKey; }
    public String getShortcutId() { return shortcut; }
    public int getBadgeIconType() { return badge; }
    public int getGroupAlertBehavior() { return alert; }
    public long getTimeoutAfter() { return timeout; }
    public CharSequence getSettingsText() { return settings; }
    public boolean getAllowSystemGeneratedContextualActions() { return bubbles; }
    public Icon getSmallIcon() { return smallIcon; }
    public Icon getLargeIcon() { return bigIcon; }
    public List<Action> getContextualActions() { return new ArrayList<>(); }
    public boolean hasImage() { return extras.get(EXTRA_PICTURE) != null; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "Notification(channel=" + channel + " pri=" + priority + " flags=0x" + Integer.toHexString(flags) + " color=0x" + Integer.toHexString(color) + ")"; }

    public static class Action implements Parcelable {
    public static final int SEMANTIC_ACTION_NONE = 0, SEMANTIC_ACTION_REPLY = 1, SEMANTIC_ACTION_MARK_AS_READ = 2,
        SEMANTIC_ACTION_MARK_AS_UNREAD = 3, SEMANTIC_ACTION_DELETE = 4, SEMANTIC_ACTION_ARCHIVE = 5,
        SEMANTIC_ACTION_MUTE = 6, SEMANTIC_ACTION_UNMUTE = 7, SEMANTIC_ACTION_THUMBS_UP = 8,
        SEMANTIC_ACTION_THUMBS_DOWN = 9, SEMANTIC_ACTION_CALL = 10, SEMANTIC_ACTION_MARK_CONVERSATION_AS_PRIORITY = 11,
        SEMANTIC_ACTION_CONVERSATION_IS_PHISHING = 12;
        public static final Parcelable.Creator<Action> CREATOR = new Parcelable.Creator<Action>() {
            public Action createFromParcel(Parcel in) { return (Action) in.readValue(null); }
            public Action[] newArray(int size) { return new Action[size]; }
        };

        public interface Extender {
            Builder extend(Builder builder);
        }

        public int icon;
        public CharSequence title;
        public PendingIntent actionIntent;
        private Icon picture;
        private Bundle extras = new Bundle();
        private RemoteInput[] inputs;
        private boolean replies = true, contextual;
        private int meaning;

        public Action(int icon, CharSequence title, PendingIntent intent) {
            this.icon = icon;
            this.title = title;
            actionIntent = intent;
        }

        public Icon getIcon() { return picture; }
        public Bundle getExtras() { return extras; }
        public boolean getAllowGeneratedReplies() { return replies; }
        public RemoteInput[] getRemoteInputs() { return inputs; }
        public RemoteInput[] getDataOnlyRemoteInputs() { return null; }
        public int getSemanticAction() { return meaning; }
        public boolean isContextual() { return contextual; }
        public boolean isAuthenticationRequired() { return false; }
        public Action clone() { return new Builder(this).build(); }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

        public static final class Builder {
            private final int icon;
            private final Icon picture;
            private final CharSequence title;
            private final PendingIntent intent;
            private final Bundle extras = new Bundle();
            private final ArrayList<RemoteInput> inputs = new ArrayList<>();
            private boolean replies = true, contextual;
            private int meaning;

            public Builder(int icon, CharSequence title, PendingIntent intent) {
                this.icon = icon;
                picture = null;
                this.title = title;
                this.intent = intent;
            }

            public Builder(Icon icon, CharSequence title, PendingIntent intent) {
                this.icon = 0;
                picture = icon;
                this.title = title;
                this.intent = intent;
            }

            public Builder(Action action) {
                icon = action.icon;
                picture = action.picture;
                title = action.title;
                intent = action.actionIntent;
                extras.putAll(action.extras);
                if (action.inputs != null) inputs.addAll(Arrays.asList(action.inputs));
                replies = action.replies;
                contextual = action.contextual;
                meaning = action.meaning;
            }

            public Builder addExtras(Bundle more) { if (more != null) extras.putAll(more); return this; }
            public Bundle getExtras() { return extras; }
            public Builder addRemoteInput(RemoteInput input) { inputs.add(input); return this; }
            public Builder setAllowGeneratedReplies(boolean on) { replies = on; return this; }
            public Builder setSemanticAction(int action) { meaning = action; return this; }
            public Builder setContextual(boolean on) { contextual = on; return this; }
            public Builder setAuthenticationRequired(boolean on) { return this; }
            public Builder extend(Extender extender) { extender.extend(this); return this; }

            public Action build() {
                Action out = new Action(icon, title, intent);
                out.picture = picture;
                out.extras = extras;
                out.inputs = inputs.isEmpty() ? null : inputs.toArray(new RemoteInput[0]);
                out.replies = replies;
                out.contextual = contextual;
                out.meaning = meaning;
                return out;
            }
        }
    }

    public interface Extender {
        Builder extend(Builder builder);
    }

    public abstract static class Style {
        protected Builder mBuilder;
        CharSequence bigTitle, summary;

        public void setBuilder(Builder builder) {
            if (mBuilder == builder) return;
            mBuilder = builder;
            if (builder != null) builder.setStyle(this);
        }

        protected void checkBuilder() { if (mBuilder == null) throw new IllegalArgumentException("Style requires a valid Builder object"); }
        protected void internalSetBigContentTitle(CharSequence title) { bigTitle = title; }
        protected void internalSetSummaryText(CharSequence text) { summary = text; }

        void fill(Bundle extras) {
            if (bigTitle != null) extras.putCharSequence(EXTRA_TITLE_BIG, bigTitle);
            if (summary != null) extras.putCharSequence(EXTRA_SUMMARY_TEXT, summary);
            extras.putString(EXTRA_TEMPLATE, getClass().getName());
        }

        public Notification build() {
            checkBuilder();
            return mBuilder.build();
        }
    }

    public static class BigPictureStyle extends Style {
        private Bitmap picture, largeIcon;

        public BigPictureStyle() {}

        public BigPictureStyle(Builder builder) {
            setBuilder(builder);
        }

        public BigPictureStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
        public BigPictureStyle setSummaryText(CharSequence text) { internalSetSummaryText(text); return this; }
        public BigPictureStyle setContentDescription(CharSequence text) { return this; }
        public BigPictureStyle bigPicture(Bitmap picture) { this.picture = picture; return this; }
        public BigPictureStyle bigPicture(Icon picture) { return this; }
        public BigPictureStyle bigLargeIcon(Bitmap icon) { largeIcon = icon; return this; }
        public BigPictureStyle bigLargeIcon(Icon icon) { return this; }
        public BigPictureStyle showBigPictureWhenCollapsed(boolean on) { return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            extras.putParcelable(EXTRA_PICTURE, picture);
            if (largeIcon != null) extras.putParcelable(EXTRA_LARGE_ICON_BIG, largeIcon);
        }
    }

    public static class BigTextStyle extends Style {
        private CharSequence text;

        public BigTextStyle() {}

        public BigTextStyle(Builder builder) {
            setBuilder(builder);
        }

        public BigTextStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
        public BigTextStyle setSummaryText(CharSequence text) { internalSetSummaryText(text); return this; }
        public BigTextStyle bigText(CharSequence text) { this.text = text; return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            extras.putCharSequence(EXTRA_BIG_TEXT, text);
        }
    }

    public static class InboxStyle extends Style {
        private final ArrayList<CharSequence> lines = new ArrayList<>();

        public InboxStyle() {}

        public InboxStyle(Builder builder) {
            setBuilder(builder);
        }

        public InboxStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
        public InboxStyle setSummaryText(CharSequence text) { internalSetSummaryText(text); return this; }
        public InboxStyle addLine(CharSequence line) { lines.add(line); return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            extras.putCharSequenceArray(EXTRA_TEXT_LINES, lines.toArray(new CharSequence[0]));
        }
    }

    public static class MessagingStyle extends Style {
        public static final int MAXIMUM_RETAINED_MESSAGES = 25;

        public static final class Message {
            private final CharSequence text;
            private final long time;
            private final Person sender;
            private final Bundle extras = new Bundle();
            private String type;
            private Uri uri;

            public Message(CharSequence text, long time, CharSequence sender) {
                this(text, time, sender == null ? null : new Person.Builder().setName(sender).build());
            }

            public Message(CharSequence text, long time, Person sender) {
                this.text = text;
                this.time = time;
                this.sender = sender;
            }

            public Message setData(String type, Uri uri) {
                this.type = type;
                this.uri = uri;
                return this;
            }

            public CharSequence getText() { return text; }
            public long getTimestamp() { return time; }
            public Bundle getExtras() { return extras; }
            public CharSequence getSender() { return sender == null ? null : sender.getName(); }
            public Person getSenderPerson() { return sender; }
            public String getDataMimeType() { return type; }
            public Uri getDataUri() { return uri; }

            Bundle bundle() {
                Bundle out = new Bundle();
                out.putCharSequence("text", text);
                out.putLong("time", time);
                if (sender != null) {
                    out.putCharSequence("sender", sender.getName());
                    out.putParcelable("sender_person", sender);
                }
                if (type != null) out.putString("type", type);
                if (uri != null) out.putParcelable("uri", uri);
                out.putBundle("extras", extras);
                return out;
            }

            public static List<Message> getMessagesFromBundleArray(Parcelable[] bundles) {
                ArrayList<Message> out = new ArrayList<>();
                for (int i = 0; bundles != null && i < bundles.length; i++) {
                    Bundle one = (Bundle) bundles[i];
                    Message made = new Message(one.getCharSequence("text"), one.getLong("time"), (Person) one.getParcelable("sender_person"));
                    made.setData(one.getString("type"), one.getParcelable("uri"));
                    out.add(made);
                }
                return out;
            }
        }

        private final Person user;
        private CharSequence conversation;
        private boolean group;
        private final ArrayList<Message> messages = new ArrayList<>(), old = new ArrayList<>();

        public MessagingStyle(CharSequence user) {
            this(new Person.Builder().setName(user).build());
        }

        public MessagingStyle(Person user) {
            this.user = user;
        }

        public Person getUser() { return user; }
        public CharSequence getUserDisplayName() { return user.getName(); }
        public MessagingStyle setConversationTitle(CharSequence title) { conversation = title; return this; }
        public CharSequence getConversationTitle() { return conversation; }
        public MessagingStyle setGroupConversation(boolean on) { group = on; return this; }
        public boolean isGroupConversation() { return group; }
        public MessagingStyle addMessage(CharSequence text, long time, CharSequence sender) { return addMessage(new Message(text, time, sender)); }
        public MessagingStyle addMessage(CharSequence text, long time, Person sender) { return addMessage(new Message(text, time, sender)); }

        public MessagingStyle addMessage(Message message) {
            messages.add(message);
            if (messages.size() > MAXIMUM_RETAINED_MESSAGES) messages.remove(0);
            return this;
        }

        public MessagingStyle addHistoricMessage(Message message) { old.add(message); return this; }
        public List<Message> getMessages() { return messages; }
        public List<Message> getHistoricMessages() { return old; }

        void fill(Bundle extras) {
            super.fill(extras);
            extras.putCharSequence(EXTRA_SELF_DISPLAY_NAME, user.getName());
            extras.putParcelable(EXTRA_MESSAGING_PERSON, user);
            if (conversation != null) extras.putCharSequence(EXTRA_CONVERSATION_TITLE, conversation);
            Parcelable[] all = new Parcelable[messages.size()];
            for (int i = 0; i < all.length; i++) all[i] = messages.get(i).bundle();
            extras.putParcelableArray(EXTRA_MESSAGES, all);
            extras.putBoolean(EXTRA_IS_GROUP_CONVERSATION, group);
        }
    }

    public static class MediaStyle extends Style {
        private int[] compact;
        private MediaSession.Token token;

        public MediaStyle() {}

        public MediaStyle(Builder builder) {
            setBuilder(builder);
        }

        public MediaStyle setShowActionsInCompactView(int... actions) { compact = actions; return this; }
        public MediaStyle setMediaSession(MediaSession.Token token) { this.token = token; return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            if (compact != null) extras.putIntArray(EXTRA_COMPACT_ACTIONS, compact);
            if (token != null) extras.putParcelable(EXTRA_MEDIA_SESSION, token);
        }
    }

    public static class DecoratedCustomViewStyle extends Style {
        public DecoratedCustomViewStyle() {}
    }

    public static class DecoratedMediaCustomViewStyle extends MediaStyle {
        public DecoratedMediaCustomViewStyle() {}
    }

    public static class Builder {
        private final Context context;
        private final Notification out;
        private final ArrayList<Action> actions = new ArrayList<>();
        private Style style;

        public Builder(Context context, String channel) {
            this(context);
            out.channel = channel;
        }

        public Builder(Context context) {
            this.context = context;
            out = new Notification();
        }

        public static Builder recoverBuilder(Context context, Notification from) {
            Builder made = new Builder(context);
            from.cloneTo(made.out);
            if (from.actions != null) made.actions.addAll(Arrays.asList(from.actions));
            return made;
        }

        private Builder put(String key, CharSequence value) { out.extras.putCharSequence(key, value); return this; }

        private Builder flag(int flag, boolean on) {
            out.flags = on ? out.flags | flag : out.flags & ~flag;
            return this;
        }

        public Builder setChannelId(String id) { out.channel = id; return this; }
        public Builder setShortcutId(String id) { out.shortcut = id; return this; }
        public Builder setLocusId(android.content.LocusId id) { return this; }
        public Builder setBubbleMetadata(Object data) { return this; }
        public Builder setBadgeIconType(int type) { out.badge = type; return this; }
        public Builder setGroupAlertBehavior(int how) { out.alert = how; return this; }
        public Builder setTimeoutAfter(long millis) { out.timeout = millis; return this; }
        public Builder setSettingsText(CharSequence text) { out.settings = text; return this; }
        public Builder setAllowSystemGeneratedContextualActions(boolean on) { out.bubbles = on; return this; }
        public Builder setForegroundServiceBehavior(int how) { return this; }
        public Builder setFlag(int flag, boolean on) { return flag(flag, on); }
        public Builder setWhen(long when) { out.when = when; return this; }
        public Builder setShowWhen(boolean on) { out.extras.putBoolean(EXTRA_SHOW_WHEN, on); return this; }
        public Builder setUsesChronometer(boolean on) { out.extras.putBoolean(EXTRA_SHOW_CHRONOMETER, on); return this; }
        public Builder setChronometerCountDown(boolean on) { out.extras.putBoolean(EXTRA_CHRONOMETER_COUNT_DOWN, on); return this; }

        public Builder setSmallIcon(int icon) {
            out.icon = icon;
            out.smallIcon = icon == 0 ? null : Icon.createWithResource(context, icon);
            return this;
        }

        public Builder setSmallIcon(int icon, int level) {
            out.iconLevel = level;
            return setSmallIcon(icon);
        }

        public Builder setSmallIcon(Icon icon) { out.smallIcon = icon; return this; }
        public Builder setContentTitle(CharSequence title) { return put(EXTRA_TITLE, title); }
        public Builder setContentText(CharSequence text) { return put(EXTRA_TEXT, text); }
        public Builder setSubText(CharSequence text) { return put(EXTRA_SUB_TEXT, text); }
        public Builder setContentInfo(CharSequence text) { return put(EXTRA_INFO_TEXT, text); }

        public Builder setRemoteInputHistory(CharSequence[] texts) {
            if (texts == null) out.extras.remove(EXTRA_REMOTE_INPUT_HISTORY);
            else out.extras.putCharSequenceArray(EXTRA_REMOTE_INPUT_HISTORY, texts);
            return this;
        }

        public Builder setNumber(int number) { out.number = number; return this; }

        public Builder setProgress(int most, int now, boolean unknown) {
            out.extras.putInt(EXTRA_PROGRESS, now);
            out.extras.putInt(EXTRA_PROGRESS_MAX, most);
            out.extras.putBoolean(EXTRA_PROGRESS_INDETERMINATE, unknown);
            return this;
        }

        public Builder setContent(RemoteViews views) { return setCustomContentView(views); }
        public Builder setCustomContentView(RemoteViews views) { out.contentView = views; return this; }
        public Builder setCustomBigContentView(RemoteViews views) { out.bigContentView = views; return this; }
        public Builder setCustomHeadsUpContentView(RemoteViews views) { out.headsUpContentView = views; return this; }
        public RemoteViews createContentView() { return out.contentView; }
        public RemoteViews createBigContentView() { return out.bigContentView; }
        public RemoteViews createHeadsUpContentView() { return out.headsUpContentView; }
        public Builder setContentIntent(PendingIntent intent) { out.contentIntent = intent; return this; }
        public Builder setDeleteIntent(PendingIntent intent) { out.deleteIntent = intent; return this; }

        public Builder setFullScreenIntent(PendingIntent intent, boolean high) {
            out.fullScreenIntent = intent;
            return flag(FLAG_HIGH_PRIORITY, high);
        }

        public Builder setTicker(CharSequence text) { out.tickerText = text; return this; }
        public Builder setTicker(CharSequence text, RemoteViews views) { return setTicker(text); }

        public Builder setLargeIcon(Bitmap icon) {
            out.largeIcon = icon;
            return setLargeIcon(icon == null ? null : Icon.createWithBitmap(icon));
        }

        public Builder setLargeIcon(Icon icon) { out.bigIcon = icon; return this; }
        public Builder setSound(Uri sound) { out.sound = sound; return this; }

        public Builder setSound(Uri sound, int stream) {
            out.audioStreamType = stream;
            return setSound(sound);
        }

        public Builder setSound(Uri sound, AudioAttributes attributes) {
            out.audioAttributes = attributes;
            return setSound(sound);
        }

        public Builder setVibrate(long[] pattern) { out.vibrate = pattern; return this; }

        public Builder setLights(int color, int on, int off) {
            out.ledARGB = color;
            out.ledOnMS = on;
            out.ledOffMS = off;
            return flag(FLAG_SHOW_LIGHTS, on != 0);
        }

        public Builder setOngoing(boolean on) { return flag(FLAG_ONGOING_EVENT, on); }
        public Builder setColorized(boolean on) { out.extras.putBoolean(EXTRA_COLORIZED, on); return this; }
        public Builder setOnlyAlertOnce(boolean on) { return flag(FLAG_ONLY_ALERT_ONCE, on); }
        public Builder setAutoCancel(boolean on) { return flag(FLAG_AUTO_CANCEL, on); }
        public Builder setLocalOnly(boolean on) { return flag(FLAG_LOCAL_ONLY, on); }
        public Builder setDefaults(int defaults) { out.defaults = defaults; return this; }
        public Builder setPriority(int priority) { out.priority = priority; return this; }
        public Builder setCategory(String category) { out.category = category; return this; }

        public Builder addPerson(String uri) {
            String[] old = out.extras.getStringArray(EXTRA_PEOPLE);
            String[] now = old == null ? new String[1] : Arrays.copyOf(old, old.length + 1);
            now[now.length - 1] = uri;
            out.extras.putStringArray(EXTRA_PEOPLE, now);
            return this;
        }

        public Builder addPerson(Person person) {
            ArrayList<Person> all = out.extras.getParcelableArrayList(EXTRA_PEOPLE_LIST);
            if (all == null) all = new ArrayList<>();
            all.add(person);
            out.extras.putParcelableArrayList(EXTRA_PEOPLE_LIST, all);
            return this;
        }

        public Builder setGroup(String group) { out.group = group; return this; }
        public Builder setGroupSummary(boolean on) { return flag(FLAG_GROUP_SUMMARY, on); }
        public Builder setSortKey(String key) { out.sortKey = key; return this; }
        public Builder addExtras(Bundle more) { if (more != null) out.extras.putAll(more); return this; }

        public Builder setExtras(Bundle extras) {
            if (extras != null) out.extras = new Bundle(extras);
            return this;
        }

        public Bundle getExtras() { return out.extras; }
        public Builder addAction(int icon, CharSequence title, PendingIntent intent) { return addAction(new Action(icon, title, intent)); }
        public Builder addAction(Action action) { if (action != null) actions.add(action); return this; }

        public Builder setActions(Action... all) {
            actions.clear();
            for (Action one : all) addAction(one);
            return this;
        }

        public Builder setStyle(Style style) {
            if (this.style == style) return this;
            this.style = style;
            if (style != null) style.setBuilder(this);
            return this;
        }

        public Style getStyle() { return style; }
        public Builder setVisibility(int visibility) { out.visibility = visibility; return this; }
        public Builder setPublicVersion(Notification other) { out.publicVersion = other; return this; }
        public Builder setColor(int color) { out.color = color; return this; }
        public Builder extend(Extender extender) { extender.extend(this); return this; }

        public Notification build() {
            Notification made = out.clone();
            made.actions = actions.isEmpty() ? null : actions.toArray(new Action[0]);
            if (style != null) style.fill(made.extras);
            return made;
        }

        public Notification getNotification() { return build(); }
    }
}
