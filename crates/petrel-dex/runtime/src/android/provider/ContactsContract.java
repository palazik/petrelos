// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.net.Uri;

/** The names for contacts. There are none. */
public final class ContactsContract {
    public static final String AUTHORITY = "com.android.contacts";
    public static final Uri AUTHORITY_URI = Uri.parse("content://com.android.contacts");

    public static class Contacts implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/contacts"), CONTENT_LOOKUP_URI = Uri.parse("content://com.android.contacts/contacts/lookup"), CONTENT_FILTER_URI = Uri.parse("content://com.android.contacts/contacts/filter");
        public static final String CONTENT_TYPE = "vnd.android.cursor.dir/contact", CONTENT_ITEM_TYPE = "vnd.android.cursor.item/contact", DISPLAY_NAME = "display_name", DISPLAY_NAME_PRIMARY = "display_name", LOOKUP_KEY = "lookup",
            HAS_PHONE_NUMBER = "has_phone_number", PHOTO_ID = "photo_id", PHOTO_URI = "photo_uri", PHOTO_THUMBNAIL_URI = "photo_thumb_uri", STARRED = "starred";
    }

    public static final class Data implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/data");
        public static final String MIMETYPE = "mimetype", CONTACT_ID = "contact_id", RAW_CONTACT_ID = "raw_contact_id", DATA1 = "data1", DATA2 = "data2", DATA3 = "data3", DATA15 = "data15";
    }

    public static final class RawContacts implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/raw_contacts");
        public static final String CONTACT_ID = "contact_id", ACCOUNT_TYPE = "account_type", ACCOUNT_NAME = "account_name";
    }

    public static final class CommonDataKinds {
        public static final class Phone implements BaseColumns {
            public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/data/phones"), CONTENT_FILTER_URI = Uri.parse("content://com.android.contacts/data/phones/filter");
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/phone_v2", CONTENT_ITEM_TYPE = "vnd.android.cursor.item/phone_v2", NUMBER = "data1", TYPE = "data2", LABEL = "data3", NORMALIZED_NUMBER = "data4", DISPLAY_NAME = "display_name", CONTACT_ID = "contact_id";
            public static final int TYPE_HOME = 1, TYPE_MOBILE = 2, TYPE_WORK = 3;
        }

        public static final class Email implements BaseColumns {
            public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/data/emails");
            public static final String CONTENT_ITEM_TYPE = "vnd.android.cursor.item/email_v2", ADDRESS = "data1", DATA = "data1", TYPE = "data2", CONTACT_ID = "contact_id";
            public static final int TYPE_HOME = 1, TYPE_WORK = 2;
        }
    }

    public static final class Intents {
        public static final String SHOW_OR_CREATE_CONTACT = "com.android.contacts.action.SHOW_OR_CREATE_CONTACT";
        public static final class Insert { public static final String ACTION = "android.intent.action.INSERT", NAME = "name", PHONE = "phone", EMAIL = "email", NOTES = "notes", COMPANY = "company"; }
    }
}
