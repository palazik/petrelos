// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.net.Uri;

/** The names for calendars. Apps do not see the calendar of the phone. */
public final class CalendarContract {
    public static final String AUTHORITY = "com.android.calendar", EXTRA_EVENT_BEGIN_TIME = "beginTime", EXTRA_EVENT_END_TIME = "endTime", EXTRA_EVENT_ALL_DAY = "allDay", ACCOUNT_TYPE_LOCAL = "LOCAL";
    public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar");

    public static final class Calendars implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar/calendars");
        public static final String CALENDAR_DISPLAY_NAME = "calendar_displayName", CALENDAR_COLOR = "calendar_color", ACCOUNT_NAME = "account_name", ACCOUNT_TYPE = "account_type", OWNER_ACCOUNT = "ownerAccount",
            NAME = "name", VISIBLE = "visible", CALENDAR_ACCESS_LEVEL = "calendar_access_level", SYNC_EVENTS = "sync_events", CALENDAR_TIME_ZONE = "calendar_timezone";
        public static final int CAL_ACCESS_OWNER = 700, CAL_ACCESS_READ = 200, CAL_ACCESS_CONTRIBUTOR = 500, CAL_ACCESS_EDITOR = 600;
    }

    public static final class Events implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar/events");
        public static final String TITLE = "title", DESCRIPTION = "description", EVENT_LOCATION = "eventLocation", DTSTART = "dtstart", DTEND = "dtend", ALL_DAY = "allDay", CALENDAR_ID = "calendar_id", RRULE = "rrule",
            EVENT_TIMEZONE = "eventTimezone", DURATION = "duration", HAS_ALARM = "hasAlarm", AVAILABILITY = "availability", ACCESS_LEVEL = "accessLevel", ORGANIZER = "organizer", DELETED = "deleted", DISPLAY_COLOR = "displayColor", EVENT_COLOR = "eventColor";
        public static final int AVAILABILITY_BUSY = 0, AVAILABILITY_FREE = 1, ACCESS_PRIVATE = 2, ACCESS_PUBLIC = 3;
    }

    public static final class Instances implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar/instances/when");
        public static final String BEGIN = "begin", END = "end", EVENT_ID = "event_id", START_DAY = "startDay", END_DAY = "endDay", TITLE = "title", ALL_DAY = "allDay";
    }

    public static final class Reminders implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar/reminders");
        public static final String EVENT_ID = "event_id", MINUTES = "minutes", METHOD = "method";
        public static final int METHOD_ALERT = 1, METHOD_DEFAULT = 0, MINUTES_DEFAULT = -1;
    }

    public static final class Attendees implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.calendar/attendees");
        public static final String EVENT_ID = "event_id", ATTENDEE_NAME = "attendeeName", ATTENDEE_EMAIL = "attendeeEmail";
    }
}
