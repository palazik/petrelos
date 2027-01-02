// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.LocusId;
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

/** News for the user. PetrelOS shows the title and the text; all the rest is kept for who asks. */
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
    public static final AudioAttributes AUDIO_ATTRIBUTES_DEFAULT = new AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).setUsage(AudioAttributes.USAGE_NOTIFICATION).build();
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
    private LocusId locus;
    private BubbleMetadata bubble;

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
        out.locus = locus;
        out.bubble = bubble;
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
    public LocusId getLocusId() { return locus; }
    public BubbleMetadata getBubbleMetadata() { return bubble; }
    public String getShortCriticalText() { return extras.getString(EXTRA_SHORT_CRITICAL_TEXT); }

    /** What can be done about it that fits what it says. */
    public List<Action> getContextualActions() {
        ArrayList<Action> out = new ArrayList<>();
        for (int i = 0; actions != null && i < actions.length; i++) if (actions[i].isContextual()) out.add(actions[i]);
        return out;
    }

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
        private boolean replies = true, contextual, secured;
        private int meaning, emphasis, look;

        public Action(int icon, CharSequence title, PendingIntent intent) {
            this.icon = icon;
            this.title = title;
            actionIntent = intent;
        }

        public Icon getIcon() { return picture; }
        public Bundle getExtras() { return extras; }
        public boolean getAllowGeneratedReplies() { return replies; }
        public RemoteInput[] getRemoteInputs() { return inputs(false); }
        public RemoteInput[] getDataOnlyRemoteInputs() { return inputs(true); }

        /** Those for a text, or those that only take pictures and the like. */
        private RemoteInput[] inputs(boolean data) {
            ArrayList<RemoteInput> out = new ArrayList<>();
            for (int i = 0; inputs != null && i < inputs.length; i++) if (inputs[i].isDataOnly() == data) out.add(inputs[i]);
            return out.isEmpty() ? null : out.toArray(new RemoteInput[0]);
        }

        public int getSemanticAction() { return meaning; }
        public boolean isContextual() { return contextual; }
        public boolean isAuthenticationRequired() { return secured; }
        public int getEmphasisHint() { return emphasis; }
        public int getStyleHint() { return look; }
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
            private boolean replies = true, contextual, secured;
            private int meaning, emphasis, look;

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
                secured = action.secured;
                emphasis = action.emphasis;
                look = action.look;
            }

            public Builder addExtras(Bundle more) { if (more != null) extras.putAll(more); return this; }
            public Bundle getExtras() { return extras; }
            public Builder addRemoteInput(RemoteInput input) { inputs.add(input); return this; }
            public Builder setAllowGeneratedReplies(boolean on) { replies = on; return this; }
            public Builder setSemanticAction(int action) { meaning = action; return this; }
            public Builder setContextual(boolean on) { contextual = on; return this; }
            public Builder setAuthenticationRequired(boolean on) { secured = on; return this; }
            public Builder setEmphasisHint(int hint) { emphasis = hint; return this; }
            public Builder setStyleHint(int hint) { look = hint; return this; }
            public Builder extend(Extender extender) { extender.extend(this); return this; }

            public Action build() {
                if (contextual && picture == null) throw new NullPointerException("Contextual Actions must contain a valid icon");
                if (contextual && intent == null) throw new NullPointerException("Contextual Actions must contain a valid PendingIntent");
                Action out = new Action(icon, title, intent);
                out.picture = picture;
                out.extras = extras;
                out.inputs = inputs.isEmpty() ? null : inputs.toArray(new RemoteInput[0]);
                out.replies = replies;
                out.contextual = contextual;
                out.meaning = meaning;
                out.secured = secured;
                out.emphasis = emphasis;
                out.look = look;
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

        /** The other way around, for a notification that is changed later. */
        void read(Bundle extras) {
            bigTitle = extras.getCharSequence(EXTRA_TITLE_BIG);
            summary = extras.getCharSequence(EXTRA_SUMMARY_TEXT);
        }

        /** The one that a notification was made with, or null. */
        static Style of(Bundle extras) {
            String name = extras.getString(EXTRA_TEMPLATE);
            if (name == null) return null;
            Style out = null;
            for (Style one : new Style[] {new BigPictureStyle(), new BigTextStyle(), new InboxStyle(), new MediaStyle(), new DecoratedCustomViewStyle(),
                new DecoratedMediaCustomViewStyle(), new ProgressStyle(), new MessagingStyle(NOBODY), new CallStyle()}) if (one.getClass().getName().equals(name)) out = one;
            if (out != null) out.read(extras);
            return out;
        }

        private static final Person NOBODY = new Person.Builder().build();

        public Notification build() {
            checkBuilder();
            return mBuilder.build();
        }
    }

    public static class BigPictureStyle extends Style {
        private Icon picture, largeIcon;
        private CharSequence about;
        private boolean always, iconSet;

        public BigPictureStyle() {}

        public BigPictureStyle(Builder builder) {
            setBuilder(builder);
        }

        private static Icon icon(Bitmap picture) { return picture == null ? null : Icon.createWithBitmap(picture); }
        public BigPictureStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
        public BigPictureStyle setSummaryText(CharSequence text) { internalSetSummaryText(text); return this; }
        public BigPictureStyle setContentDescription(CharSequence text) { about = text; return this; }
        public BigPictureStyle bigPicture(Bitmap picture) { return bigPicture(icon(picture)); }
        public BigPictureStyle bigPicture(Icon picture) { this.picture = picture; return this; }
        public BigPictureStyle bigLargeIcon(Bitmap icon) { return bigLargeIcon(icon(icon)); }
        public BigPictureStyle bigLargeIcon(Icon icon) { largeIcon = icon; iconSet = true; return this; }
        public BigPictureStyle showBigPictureWhenCollapsed(boolean on) { always = on; return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            // A plain picture goes under the older name, which more apps know.
            Bitmap plain = picture != null && picture.getType() == Icon.TYPE_BITMAP ? picture.getBitmap() : null;
            extras.putParcelable(EXTRA_PICTURE, plain);
            extras.putParcelable(EXTRA_PICTURE_ICON, plain == null ? picture : null);
            if (iconSet) extras.putParcelable(EXTRA_LARGE_ICON_BIG, largeIcon);
            if (about != null) extras.putCharSequence(EXTRA_PICTURE_CONTENT_DESCRIPTION, about);
            extras.putBoolean(EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED, always);
        }

        void read(Bundle extras) {
            super.read(extras);
            Bitmap plain = extras.getParcelable(EXTRA_PICTURE);
            picture = plain == null ? extras.getParcelable(EXTRA_PICTURE_ICON) : icon(plain);
            iconSet = extras.containsKey(EXTRA_LARGE_ICON_BIG);
            largeIcon = extras.getParcelable(EXTRA_LARGE_ICON_BIG);
            about = extras.getCharSequence(EXTRA_PICTURE_CONTENT_DESCRIPTION);
            always = extras.getBoolean(EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED);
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

        void read(Bundle extras) {
            super.read(extras);
            text = extras.getCharSequence(EXTRA_BIG_TEXT);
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

        void read(Bundle extras) {
            super.read(extras);
            CharSequence[] all = extras.getCharSequenceArray(EXTRA_TEXT_LINES);
            if (all != null) lines.addAll(Arrays.asList(all));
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

        private Person user;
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
            if (!old.isEmpty()) {
                Parcelable[] before = new Parcelable[old.size()];
                for (int i = 0; i < before.length; i++) before[i] = old.get(i).bundle();
                extras.putParcelableArray(EXTRA_HISTORIC_MESSAGES, before);
            }
            extras.putBoolean(EXTRA_IS_GROUP_CONVERSATION, group);
        }

        void read(Bundle extras) {
            super.read(extras);
            user = extras.getParcelable(EXTRA_MESSAGING_PERSON);
            if (user == null) user = new Person.Builder().setName(extras.getCharSequence(EXTRA_SELF_DISPLAY_NAME)).build();
            conversation = extras.getCharSequence(EXTRA_CONVERSATION_TITLE);
            group = extras.getBoolean(EXTRA_IS_GROUP_CONVERSATION);
            messages.addAll(Message.getMessagesFromBundleArray(extras.getParcelableArray(EXTRA_MESSAGES)));
            old.addAll(Message.getMessagesFromBundleArray(extras.getParcelableArray(EXTRA_HISTORIC_MESSAGES)));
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

        void read(Bundle extras) {
            super.read(extras);
            compact = extras.getIntArray(EXTRA_COMPACT_ACTIONS);
            token = extras.getParcelable(EXTRA_MEDIA_SESSION);
        }
    }

    /** A call that somebody makes: who it is, and what can be done. */
    public static class CallStyle extends Style {
        public static final int CALL_TYPE_UNKNOWN = 0, CALL_TYPE_INCOMING = 1, CALL_TYPE_ONGOING = 2, CALL_TYPE_SCREENING = 3;
        private int type;
        private Person who;
        private PendingIntent answer, decline, end;
        private boolean video;
        private Integer answerColor, declineColor;
        private Icon proof;
        private CharSequence proven;

        CallStyle() {}

        private CallStyle(int type, Person who, PendingIntent answer, PendingIntent decline, PendingIntent end) {
            if (who == null || who.getName() == null || who.getName().length() == 0) throw new IllegalArgumentException("person must have a non-empty a name");
            this.type = type;
            this.who = who;
            this.answer = answer;
            this.decline = decline;
            this.end = end;
        }

        private static PendingIntent need(PendingIntent intent, String name) {
            if (intent == null) throw new NullPointerException(name + " is required");
            return intent;
        }

        public static CallStyle forIncomingCall(Person who, PendingIntent decline, PendingIntent answer) {
            need(decline, "declineIntent");
            return new CallStyle(CALL_TYPE_INCOMING, who, need(answer, "answerIntent"), decline, null);
        }

        public static CallStyle forOngoingCall(Person who, PendingIntent end) { return new CallStyle(CALL_TYPE_ONGOING, who, null, null, need(end, "hangUpIntent")); }

        public static CallStyle forScreeningCall(Person who, PendingIntent end, PendingIntent answer) {
            need(end, "hangUpIntent");
            return new CallStyle(CALL_TYPE_SCREENING, who, need(answer, "answerIntent"), null, end);
        }

        public CallStyle setIsVideo(boolean on) { video = on; return this; }
        public CallStyle setVerificationIcon(Icon icon) { proof = icon; return this; }
        public CallStyle setVerificationText(CharSequence text) { proven = text; return this; }
        public CallStyle setAnswerButtonColorHint(int color) { answerColor = color; return this; }
        public CallStyle setDeclineButtonColorHint(int color) { declineColor = color; return this; }

        void fill(Bundle extras) {
            super.fill(extras);
            extras.putInt(EXTRA_CALL_TYPE, type);
            extras.putBoolean(EXTRA_CALL_IS_VIDEO, video);
            extras.putParcelable(EXTRA_CALL_PERSON, who);
            if (proof != null) extras.putParcelable(EXTRA_VERIFICATION_ICON, proof);
            if (proven != null) extras.putCharSequence(EXTRA_VERIFICATION_TEXT, proven);
            if (answer != null) extras.putParcelable(EXTRA_ANSWER_INTENT, answer);
            if (decline != null) extras.putParcelable(EXTRA_DECLINE_INTENT, decline);
            if (end != null) extras.putParcelable(EXTRA_HANG_UP_INTENT, end);
            if (answerColor != null) extras.putInt(EXTRA_ANSWER_COLOR, answerColor);
            if (declineColor != null) extras.putInt(EXTRA_DECLINE_COLOR, declineColor);
        }

        void read(Bundle extras) {
            super.read(extras);
            type = extras.getInt(EXTRA_CALL_TYPE);
            video = extras.getBoolean(EXTRA_CALL_IS_VIDEO);
            who = extras.getParcelable(EXTRA_CALL_PERSON);
            proof = extras.getParcelable(EXTRA_VERIFICATION_ICON);
            proven = extras.getCharSequence(EXTRA_VERIFICATION_TEXT);
            answer = extras.getParcelable(EXTRA_ANSWER_INTENT);
            decline = extras.getParcelable(EXTRA_DECLINE_INTENT);
            end = extras.getParcelable(EXTRA_HANG_UP_INTENT);
            answerColor = (Integer) extras.get(EXTRA_ANSWER_COLOR);
            declineColor = (Integer) extras.get(EXTRA_DECLINE_COLOR);
        }
    }

    /** How far something on its way is, in parts of their own lengths and with places on the way. */
    public static class ProgressStyle extends Style {
        private static final int MOST = 100, POINTS = 4;

        /** A part of the way. */
        public static final class Segment {
            private final int length;
            private int id, color = COLOR_DEFAULT;

            public Segment(int length) { this.length = length; }
            public int getLength() { return length; }
            public int getId() { return id; }
            public Segment setId(int id) { this.id = id; return this; }
            public int getColor() { return color; }
            public Segment setColor(int color) { this.color = color; return this; }
            public boolean equals(Object other) { return other instanceof Segment && ((Segment) other).length == length && ((Segment) other).id == id && ((Segment) other).color == color; }
            public int hashCode() { return java.util.Objects.hash(length, id, color); }
        }

        /** A place on the way. */
        public static final class Point {
            private final int position;
            private int id, color = COLOR_DEFAULT;

            public Point(int position) { this.position = position; }
            public int getPosition() { return position; }
            public int getId() { return id; }
            public Point setId(int id) { this.id = id; return this; }
            public int getColor() { return color; }
            public Point setColor(int color) { this.color = color; return this; }
            public boolean equals(Object other) { return other instanceof Point && ((Point) other).position == position && ((Point) other).id == id && ((Point) other).color == color; }
            public int hashCode() { return java.util.Objects.hash(position, id, color); }
        }

        private ArrayList<Segment> segments = new ArrayList<>();
        private ArrayList<Point> points = new ArrayList<>();
        private int progress;
        private boolean unknown, styled = true;
        private Icon tracker, start, end;

        public ProgressStyle() {}
        public List<Segment> getProgressSegments() { return segments; }

        public ProgressStyle setProgressSegments(List<Segment> all) {
            segments = new ArrayList<>();
            for (Segment one : all) addProgressSegment(one);
            return this;
        }

        public ProgressStyle addProgressSegment(Segment one) {
            if (one.length > 0) segments.add(one);
            else android.util.Log.w("Notification", "Dropped the segment. The length is not a positive integer.");
            return this;
        }

        public List<Point> getProgressPoints() { return points; }

        public ProgressStyle setProgressPoints(List<Point> all) {
            points = new ArrayList<>();
            for (Point one : all) addProgressPoint(one);
            return this;
        }

        public ProgressStyle addProgressPoint(Point one) {
            if (one.position <= 0) {
                android.util.Log.w("Notification", "Dropped the point. The position is a negative or zero integer.");
                return this;
            }
            points.add(one);
            if (points.size() > POINTS) android.util.Log.w("Notification", "Only the first " + POINTS + " points are shown.");
            return this;
        }

        public int getProgress() { return progress; }
        public ProgressStyle setProgress(int progress) { this.progress = progress; return this; }

        /** All parts together, or 100 if there are none or too many. */
        public int getProgressMax() {
            long all = 0;
            for (Segment one : segments) all += one.length;
            return all == 0 || all > Integer.MAX_VALUE ? MOST : (int) all;
        }

        public boolean isProgressIndeterminate() { return unknown; }
        public ProgressStyle setProgressIndeterminate(boolean on) { unknown = on; return this; }
        public boolean isStyledByProgress() { return styled; }
        public ProgressStyle setStyledByProgress(boolean on) { styled = on; return this; }
        public Icon getProgressTrackerIcon() { return tracker; }
        public ProgressStyle setProgressTrackerIcon(Icon icon) { tracker = icon; return this; }
        public Icon getProgressStartIcon() { return start; }
        public ProgressStyle setProgressStartIcon(Icon icon) { start = icon; return this; }
        public Icon getProgressEndIcon() { return end; }
        public ProgressStyle setProgressEndIcon(Icon icon) { end = icon; return this; }

        private static Bundle part(String name, int value, int id, int color) {
            Bundle out = new Bundle();
            out.putInt(name, value);
            out.putInt("id", id);
            out.putInt("colorInt", color);
            return out;
        }

        void fill(Bundle extras) {
            super.fill(extras);
            ArrayList<Bundle> parts = new ArrayList<>(), places = new ArrayList<>();
            for (Segment one : segments) parts.add(part("length", one.length, one.id, one.color));
            for (Point one : points) places.add(part("position", one.position, one.id, one.color));
            extras.putParcelableArrayList(EXTRA_PROGRESS_SEGMENTS, parts);
            extras.putParcelableArrayList(EXTRA_PROGRESS_POINTS, places);
            extras.putInt(EXTRA_PROGRESS, progress);
            extras.putInt(EXTRA_PROGRESS_MAX, getProgressMax());
            extras.putBoolean(EXTRA_PROGRESS_INDETERMINATE, unknown);
            extras.putBoolean(EXTRA_STYLED_BY_PROGRESS, styled);
            if (tracker != null) extras.putParcelable(EXTRA_PROGRESS_TRACKER_ICON, tracker);
            if (start != null) extras.putParcelable(EXTRA_PROGRESS_START_ICON, start);
            if (end != null) extras.putParcelable(EXTRA_PROGRESS_END_ICON, end);
        }

        void read(Bundle extras) {
            super.read(extras);
            ArrayList<Bundle> parts = extras.getParcelableArrayList(EXTRA_PROGRESS_SEGMENTS), places = extras.getParcelableArrayList(EXTRA_PROGRESS_POINTS);
            if (parts != null) for (Bundle one : parts) addProgressSegment(new Segment(one.getInt("length")).setId(one.getInt("id")).setColor(one.getInt("colorInt")));
            if (places != null) for (Bundle one : places) addProgressPoint(new Point(one.getInt("position")).setId(one.getInt("id")).setColor(one.getInt("colorInt")));
            progress = extras.getInt(EXTRA_PROGRESS);
            unknown = extras.getBoolean(EXTRA_PROGRESS_INDETERMINATE);
            styled = extras.getBoolean(EXTRA_STYLED_BY_PROGRESS);
            tracker = extras.getParcelable(EXTRA_PROGRESS_TRACKER_ICON);
            start = extras.getParcelable(EXTRA_PROGRESS_START_ICON);
            end = extras.getParcelable(EXTRA_PROGRESS_END_ICON);
        }
    }

    /** A conversation that wants to float above other apps. PetrelOS has no such bubbles, and says so in `areBubblesAllowed`. */
    public static final class BubbleMetadata implements Parcelable {
        private static final int EXPAND = 1, SUPPRESS = 2, SUPPRESSABLE = 4;
        public static final Parcelable.Creator<BubbleMetadata> CREATOR = new Parcelable.Creator<BubbleMetadata>() {
            public BubbleMetadata createFromParcel(Parcel in) { return (BubbleMetadata) in.readValue(null); }
            public BubbleMetadata[] newArray(int size) { return new BubbleMetadata[size]; }
        };
        private String shortcut;
        private PendingIntent intent, delete;
        private Icon icon;
        private int height, heightId, flags;

        private BubbleMetadata() {}
        public String getShortcutId() { return shortcut; }
        public PendingIntent getIntent() { return intent; }
        public PendingIntent getDeleteIntent() { return delete; }
        public Icon getIcon() { return icon; }
        public int getDesiredHeight() { return height; }
        public int getDesiredHeightResId() { return heightId; }
        public boolean getAutoExpandBubble() { return (flags & EXPAND) != 0; }
        public boolean isNotificationSuppressed() { return (flags & SUPPRESS) != 0; }
        public boolean isBubbleSuppressable() { return (flags & SUPPRESSABLE) != 0; }
        /** Only what is shown can be hidden for a while. */
        public boolean isBubbleSuppressed() { return false; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

        public static final class Builder {
            private final BubbleMetadata made = new BubbleMetadata();

            @Deprecated public Builder() {}

            public Builder(String shortcut) {
                if (android.text.TextUtils.isEmpty(shortcut)) throw new NullPointerException("Bubble requires a non-null shortcut id");
                made.shortcut = shortcut;
            }

            public Builder(PendingIntent intent, Icon icon) {
                setIntent(intent);
                setIcon(icon);
            }

            private void plain(String what) {
                if (made.shortcut != null) throw new IllegalStateException("Created as a shortcut bubble, cannot set " + what + ". Consider using BubbleMetadata.Builder(PendingIntent,Icon) instead.");
            }

            public Builder setIntent(PendingIntent intent) {
                plain("a PendingIntent");
                if (intent == null) throw new NullPointerException("Bubble requires non-null pending intent");
                made.intent = intent;
                return this;
            }

            public Builder setIcon(Icon icon) {
                plain("an Icon");
                if (icon == null) throw new NullPointerException("Bubbles require non-null icon");
                made.icon = icon;
                return this;
            }

            /** In points. The last one that is set counts. */
            public Builder setDesiredHeight(int height) { made.height = Math.max(height, 0); made.heightId = 0; return this; }
            public Builder setDesiredHeightResId(int id) { made.heightId = id; made.height = 0; return this; }
            private Builder flag(int flag, boolean on) { made.flags = on ? made.flags | flag : made.flags & ~flag; return this; }
            public Builder setAutoExpandBubble(boolean on) { return flag(EXPAND, on); }
            public Builder setSuppressNotification(boolean on) { return flag(SUPPRESS, on); }
            public Builder setSuppressableBubble(boolean on) { return flag(SUPPRESSABLE, on); }
            public Builder setDeleteIntent(PendingIntent intent) { made.delete = intent; return this; }

            public BubbleMetadata build() {
                if (made.shortcut == null && made.intent == null) throw new NullPointerException("Must supply pending intent or shortcut to bubble");
                if (made.shortcut == null && made.icon == null) throw new NullPointerException("Must supply an icon or shortcut for the bubble");
                BubbleMetadata out = new BubbleMetadata();
                out.shortcut = made.shortcut;
                out.intent = made.intent;
                out.delete = made.delete;
                out.icon = made.icon;
                out.height = made.height;
                out.heightId = made.heightId;
                out.flags = made.flags;
                return out;
            }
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
            made.setStyle(Style.of(from.extras));
            return made;
        }

        private Builder put(String key, CharSequence value) { out.extras.putCharSequence(key, value); return this; }

        private Builder flag(int flag, boolean on) {
            out.flags = on ? out.flags | flag : out.flags & ~flag;
            return this;
        }

        public Builder setChannelId(String id) { out.channel = id; return this; }
        public Builder setShortcutId(String id) { out.shortcut = id; return this; }
        public Builder setLocusId(LocusId id) { out.locus = id; return this; }
        public Builder setBubbleMetadata(BubbleMetadata data) { out.bubble = data; return this; }
        /** A few letters for where there is no room for more. */
        public Builder setShortCriticalText(String text) { out.extras.putString(EXTRA_SHORT_CRITICAL_TEXT, text); return this; }
        public Builder setRequestPromotedOngoing(boolean on) { out.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, on); return this; }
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
