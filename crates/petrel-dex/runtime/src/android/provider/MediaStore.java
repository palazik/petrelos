// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.util.Collections;
import java.util.Set;

/** The names for pictures, sounds and films. Apps do not see those of the phone yet, so all lists are empty. */
public final class MediaStore {
    public static final String AUTHORITY = "media", VOLUME_INTERNAL = "internal", VOLUME_EXTERNAL = "external", VOLUME_EXTERNAL_PRIMARY = "external_primary", UNKNOWN_STRING = "<unknown>";
    public static final Uri AUTHORITY_URI = Uri.parse("content://media");
    public static final String EXTRA_URI_LIST = "uri_list", QUERY_ARG_REDACTED_URI = "android:query-arg-redacted-uri",
        EXTRA_URI = "uri", EXTRA_URI_PERMISSIONS = "uriPermissions", EXTRA_CLIP_DATA = "clip_data",
        EXTRA_CONTENT_VALUES = "content_values", EXTRA_RESULT = "result", EXTRA_FILE_DESCRIPTOR = "file_descriptor",
        EXTRA_LOCAL_PROVIDER = "local_provider", EXTRA_IS_STABLE_URIS_ENABLED = "is_stable_uris_enabled",
        EXTRA_IS_SYSTEM_GALLERY_UID = "is_system_gallery_uid",
        EXTRA_IS_SYSTEM_GALLERY_RESPONSE = "is_system_gallery_response", EXTRA_CLOUD_PROVIDER = "cloud_provider",
        EXTRA_CLOUD_PROVIDER_RESULT = "cloud_provider_result", EXTRA_OPEN_FILE_REQUEST = "open_file_request",
        EXTRA_OPEN_ASSET_FILE_REQUEST = "open_asset_file_request", EXTRA_LOCAL_ONLY = "is_local_only",
        EXTRA_ALBUM_ID = "album_id", EXTRA_ALBUM_AUTHORITY = "album_authority",
        EXTRA_CALLING_PACKAGE_UID = "calling_package_uid", QUERY_FILE_ATTRS_FROM_LEVELDB = "query_file_attrs_from_leveldb",
        QUERY_ARG_MIME_TYPE = "android:query-arg-mime_type", QUERY_ARG_SIZE_BYTES = "android:query-arg-size_bytes",
        QUERY_ARG_ALBUM_ID = "android:query-arg-album_id", QUERY_ARG_ALBUM_AUTHORITY = "android:query-arg-album_authority",
        INTENT_ACTION_MUSIC_PLAYER = "android.intent.action.MUSIC_PLAYER",
        INTENT_ACTION_MEDIA_SEARCH = "android.intent.action.MEDIA_SEARCH",
        INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH = "android.media.action.MEDIA_PLAY_FROM_SEARCH",
        INTENT_ACTION_TEXT_OPEN_FROM_SEARCH = "android.media.action.TEXT_OPEN_FROM_SEARCH",
        INTENT_ACTION_VIDEO_PLAY_FROM_SEARCH = "android.media.action.VIDEO_PLAY_FROM_SEARCH",
        EXTRA_MEDIA_ARTIST = "android.intent.extra.artist", EXTRA_MEDIA_ALBUM = "android.intent.extra.album",
        EXTRA_MEDIA_TITLE = "android.intent.extra.title", EXTRA_MEDIA_GENRE = "android.intent.extra.genre",
        EXTRA_MEDIA_PLAYLIST = "android.intent.extra.playlist",
        EXTRA_MEDIA_RADIO_CHANNEL = "android.intent.extra.radio_channel", EXTRA_MEDIA_FOCUS = "android.intent.extra.focus",
        EXTRA_SCREEN_ORIENTATION = "android.intent.extra.screenOrientation",
        EXTRA_FULL_SCREEN = "android.intent.extra.fullScreen",
        EXTRA_SHOW_ACTION_ICONS = "android.intent.extra.showActionIcons",
        EXTRA_FINISH_ON_COMPLETION = "android.intent.extra.finishOnCompletion",
        INTENT_ACTION_STILL_IMAGE_CAMERA = "android.media.action.STILL_IMAGE_CAMERA",
        META_DATA_STILL_IMAGE_CAMERA_PREWARM_SERVICE = "android.media.still_image_camera_preview_service",
        META_DATA_REVIEW_GALLERY_PREWARM_SERVICE = "android.media.review_gallery_prewarm_service",
        INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE = "android.media.action.STILL_IMAGE_CAMERA_SECURE",
        INTENT_ACTION_VIDEO_CAMERA = "android.media.action.VIDEO_CAMERA",
        ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE",
        ACTION_IMAGE_CAPTURE_SECURE = "android.media.action.IMAGE_CAPTURE_SECURE",
        ACTION_MOTION_PHOTO_CAPTURE = "android.provider.action.MOTION_PHOTO_CAPTURE",
        ACTION_MOTION_PHOTO_CAPTURE_SECURE = "android.provider.action.MOTION_PHOTO_CAPTURE_SECURE",
        ACTION_VIDEO_CAPTURE = "android.media.action.VIDEO_CAPTURE", ACTION_REVIEW = "android.provider.action.REVIEW",
        ACTION_REVIEW_SECURE = "android.provider.action.REVIEW_SECURE",
        EXTRA_BRIGHTNESS = "android.provider.extra.BRIGHTNESS", EXTRA_VIDEO_QUALITY = "android.intent.extra.videoQuality",
        EXTRA_SIZE_LIMIT = "android.intent.extra.sizeLimit", EXTRA_DURATION_LIMIT = "android.intent.extra.durationLimit",
        EXTRA_OUTPUT = "output", ACTION_PICK_IMAGES = "android.provider.action.PICK_IMAGES",
        ACTION_USER_SELECT_IMAGES_FOR_APP = "android.provider.action.USER_SELECT_IMAGES_FOR_APP",
        ACTION_PICK_IMAGES_SETTINGS = "android.provider.action.PICK_IMAGES_SETTINGS",
        EXTRA_PICK_IMAGES_IN_ORDER = "android.provider.extra.PICK_IMAGES_IN_ORDER",
        EXTRA_PICK_IMAGES_MAX = "android.provider.extra.PICK_IMAGES_MAX",
        EXTRA_PICK_IMAGES_ACCENT_COLOR = "android.provider.extra.PICK_IMAGES_ACCENT_COLOR",
        EXTRA_PICK_IMAGES_LAUNCH_TAB = "android.provider.extra.PICK_IMAGES_LAUNCH_TAB",
        EXTRA_PICK_IMAGES_HIGHLIGHT_SEARCH_RESULTS = "android.provider.extra.PICK_IMAGES_HIGHLIGHT_SEARCH_RESULTS",
        EXTRA_PICK_IMAGES_HIGHLIGHT_ALBUM = "android.provider.extra.PICK_IMAGES_HIGHLIGHT_ALBUM",
        EXTRA_ACCEPT_ORIGINAL_MEDIA_FORMAT = "android.provider.extra.ACCEPT_ORIGINAL_MEDIA_FORMAT",
        EXTRA_MEDIA_CAPABILITIES = "android.provider.extra.MEDIA_CAPABILITIES",
        EXTRA_MEDIA_CAPABILITIES_UID = "android.provider.extra.MEDIA_CAPABILITIES_UID",
        EXTRA_PICKER_PRE_SELECTION_URIS = "android.provider.extra.PICKER_PRE_SELECTION_URIS",
        EXTRA_MODE = "android.provider.extra.MODE", QUERY_ARG_RELATED_URI = "android:query-arg-related-uri",
        QUERY_ARG_ALLOW_MOVEMENT = "android:query-arg-allow-movement", QUERY_ARG_DEFER_SCAN = "android:query-arg-defer-scan",
        QUERY_ARG_INCLUDE_RECENTLY_UNMOUNTED_VOLUMES = "android:query-arg-recently-unmounted-volumes",
        QUERY_ARG_MATCH_PENDING = "android:query-arg-match-pending",
        QUERY_ARG_MATCH_TRASHED = "android:query-arg-match-trashed",
        QUERY_ARG_MATCH_FAVORITE = "android:query-arg-match-favorite",
        QUERY_ARG_LATEST_SELECTION_ONLY = "android:query-arg-latest-selection-only",
        QUERY_ARG_MEDIA_STANDARD_SORT_ORDER = "android:query-arg-media-standard-sort-order";
    public static final int MATCH_DEFAULT = 0, MATCH_INCLUDE = 1, MATCH_EXCLUDE = 2, MATCH_ONLY = 3;

    public interface MediaColumns extends BaseColumns {
        public static final String DATA = "_data", SIZE = "_size", DISPLAY_NAME = "_display_name", DATE_ADDED = "date_added",
            DATE_MODIFIED = "date_modified", DATE_TAKEN = "datetaken", INFERRED_DATE = "inferred_date",
            MIME_TYPE = "mime_type", IS_DRM = "is_drm", IS_PENDING = "is_pending", IS_TRASHED = "is_trashed",
            DATE_EXPIRES = "date_expires", WIDTH = "width", HEIGHT = "height", RESOLUTION = "resolution",
            OWNER_PACKAGE_NAME = "owner_package_name", VOLUME_NAME = "volume_name", RELATIVE_PATH = "relative_path",
            BUCKET_ID = "bucket_id", BUCKET_DISPLAY_NAME = "bucket_display_name", GROUP_ID = "group_id",
            DOCUMENT_ID = "document_id", INSTANCE_ID = "instance_id", ORIGINAL_DOCUMENT_ID = "original_document_id",
            ORIENTATION = "orientation", IS_FAVORITE = "is_favorite", IS_DOWNLOAD = "is_download",
            GENERATION_ADDED = "generation_added", GENERATION_MODIFIED = "generation_modified", XMP = "xmp",
            CD_TRACK_NUMBER = "cd_track_number", ALBUM = "album", ARTIST = "artist", AUTHOR = "author",
            COMPOSER = "composer", GENRE = "genre", TITLE = "title", YEAR = "year", DURATION = "duration",
            NUM_TRACKS = "num_tracks", WRITER = "writer", ALBUM_ARTIST = "album_artist", DISC_NUMBER = "disc_number",
            COMPILATION = "compilation", BITRATE = "bitrate", CAPTURE_FRAMERATE = "capture_framerate",
            OEM_METADATA = "oem_metadata";
    }

    public static Uri getMediaScannerUri() { return Uri.parse("content://media/none/media_scanner"); }
    public static String getVersion(Context context) { return "1"; }
    public static String getVersion(Context context, String volume) { return "1"; }
    public static Set<String> getExternalVolumeNames(Context context) { return Collections.singleton(VOLUME_EXTERNAL_PRIMARY); }
    public static Uri setIncludePending(Uri uri) { return uri; }
    public static Uri setRequireOriginal(Uri uri) { return uri; }
    public static String getVolumeName(Uri uri) { return uri.getPathSegments().get(0); }
    private static Uri at(String volume, String rest) { return Uri.parse("content://media/" + volume + "/" + rest); }

    public static final class Files {
        public static Uri getContentUri(String volume) { return at(volume, "file"); }
        public static Uri getContentUri(String volume, long id) { return at(volume, "file/" + id); }
        public interface FileColumns extends MediaColumns {
            public static final String PARENT = "parent", MIME_TYPE = "mime_type", TITLE = "title",
                MEDIA_TYPE = "media_type";
            public static final int MEDIA_TYPE_NONE = 0, MEDIA_TYPE_IMAGE = 1, MEDIA_TYPE_AUDIO = 2, MEDIA_TYPE_VIDEO = 3,
                MEDIA_TYPE_PLAYLIST = 4, MEDIA_TYPE_SUBTITLE = 5, MEDIA_TYPE_DOCUMENT = 6, MEDIA_TYPE_COUNT = 7;
        }
    }

    public static final class Downloads implements MediaColumns {
        public static final Uri INTERNAL_CONTENT_URI = at("internal", "downloads"), EXTERNAL_CONTENT_URI = at("external", "downloads");
        public static Uri getContentUri(String volume) { return at(volume, "downloads"); }
    }

    public static final class Images {
        public interface ImageColumns extends MediaColumns {
            public static final String PICASA_ID = "picasa_id", IS_PRIVATE = "isprivate", LATITUDE = "latitude",
                LONGITUDE = "longitude", DATE_TAKEN = "datetaken", ORIENTATION = "orientation",
                MINI_THUMB_MAGIC = "mini_thumb_magic", BUCKET_ID = "bucket_id", BUCKET_DISPLAY_NAME = "bucket_display_name",
                GROUP_ID = "group_id", DESCRIPTION = "description", EXPOSURE_TIME = "exposure_time", F_NUMBER = "f_number",
                ISO = "iso", SCENE_CAPTURE_TYPE = "scene_capture_type";
        }

        public static final class Media implements ImageColumns {
            public static final Uri INTERNAL_CONTENT_URI = at("internal", "images/media"), EXTERNAL_CONTENT_URI = at("external", "images/media");
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/image", DEFAULT_SORT_ORDER = "bucket_display_name";
            public static Uri getContentUri(String volume) { return at(volume, "images/media"); }

            public static Bitmap getBitmap(ContentResolver from, Uri uri) throws java.io.IOException {
                java.io.InputStream in = from.openInputStream(uri);
                Bitmap out = BitmapFactory.decodeStream(in);
                in.close();
                return out;
            }

            public static String insertImage(ContentResolver into, Bitmap picture, String title, String text) { return null; }
            public static String insertImage(ContentResolver into, String path, String title, String text) { return null; }
        }

        public static class Thumbnails implements BaseColumns {
            public static final int MINI_KIND = 1, FULL_SCREEN_KIND = 2, MICRO_KIND = 3;
            public static final Uri EXTERNAL_CONTENT_URI = at("external", "images/thumbnails");
            public static final String DATA = "_data", IMAGE_ID = "image_id", KIND = "kind";
            public static Bitmap getThumbnail(ContentResolver from, long id, int kind, BitmapFactory.Options options) { return null; }
        }
    }

    public static final class Video {
        public interface VideoColumns extends MediaColumns {
            public static final String DURATION = "duration", ARTIST = "artist", ALBUM = "album", RESOLUTION = "resolution",
                DESCRIPTION = "description", IS_PRIVATE = "isprivate", TAGS = "tags", CATEGORY = "category",
                LANGUAGE = "language", LATITUDE = "latitude", LONGITUDE = "longitude", DATE_TAKEN = "datetaken",
                MINI_THUMB_MAGIC = "mini_thumb_magic", BUCKET_ID = "bucket_id", BUCKET_DISPLAY_NAME = "bucket_display_name",
                GROUP_ID = "group_id", BOOKMARK = "bookmark", COLOR_STANDARD = "color_standard",
                COLOR_TRANSFER = "color_transfer", COLOR_RANGE = "color_range";
        }

        public static final class Media implements VideoColumns {
            public static final Uri INTERNAL_CONTENT_URI = at("internal", "video/media"), EXTERNAL_CONTENT_URI = at("external", "video/media");
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/video", DEFAULT_SORT_ORDER = "title";
            public static Uri getContentUri(String volume) { return at(volume, "video/media"); }
        }

        public static class Thumbnails implements BaseColumns {
            public static final int MINI_KIND = 1, FULL_SCREEN_KIND = 2, MICRO_KIND = 3;
            public static final Uri EXTERNAL_CONTENT_URI = at("external", "video/thumbnails");
            public static Bitmap getThumbnail(ContentResolver from, long id, int kind, BitmapFactory.Options options) { return null; }
        }
    }

    public static final class Audio {
        public interface AudioColumns extends MediaColumns {
            public static final String TITLE_KEY = "title_key", DURATION = "duration", BOOKMARK = "bookmark",
                ARTIST_ID = "artist_id", ARTIST = "artist", ALBUM_ARTIST = "album_artist", ARTIST_KEY = "artist_key",
                COMPOSER = "composer", ALBUM_ID = "album_id", ALBUM = "album", ALBUM_KEY = "album_key", TRACK = "track",
                YEAR = "year", IS_MUSIC = "is_music", IS_PODCAST = "is_podcast", IS_RINGTONE = "is_ringtone",
                IS_ALARM = "is_alarm", IS_NOTIFICATION = "is_notification", IS_AUDIOBOOK = "is_audiobook",
                IS_RECORDING = "is_recording", GENRE_ID = "genre_id", GENRE = "genre", GENRE_KEY = "genre_key",
                TITLE_RESOURCE_URI = "title_resource_uri", BITS_PER_SAMPLE = "bits_per_sample", SAMPLERATE = "samplerate";
        }

        public static final class Media implements AudioColumns {
            public static final Uri INTERNAL_CONTENT_URI = at("internal", "audio/media"), EXTERNAL_CONTENT_URI = at("external", "audio/media");
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/audio", DEFAULT_SORT_ORDER = "title_key", RECORD_SOUND_ACTION = "android.provider.MediaStore.RECORD_SOUND";
            public static Uri getContentUri(String volume) { return at(volume, "audio/media"); }
        }

        public static final class Albums implements BaseColumns {
            public static final Uri INTERNAL_CONTENT_URI = at("internal", "audio/albums"), EXTERNAL_CONTENT_URI = at("external", "audio/albums");
            public static final String ALBUM = "album", ALBUM_ART = "album_art", ARTIST = "artist", NUMBER_OF_SONGS = "numsongs", FIRST_YEAR = "minyear", LAST_YEAR = "maxyear", ALBUM_KEY = "album_key", DEFAULT_SORT_ORDER = "album_key";
            public static Uri getContentUri(String volume) { return at(volume, "audio/albums"); }
        }

        public static final class Artists implements BaseColumns {
            public static final Uri INTERNAL_CONTENT_URI = at("internal", "audio/artists"), EXTERNAL_CONTENT_URI = at("external", "audio/artists");
            public static final String ARTIST = "artist", NUMBER_OF_ALBUMS = "number_of_albums", NUMBER_OF_TRACKS = "number_of_tracks", DEFAULT_SORT_ORDER = "artist_key";
            public static Uri getContentUri(String volume) { return at(volume, "audio/artists"); }
        }

        public static final class Genres implements BaseColumns {
            public static final Uri EXTERNAL_CONTENT_URI = at("external", "audio/genres");
            public static final String NAME = "name";
            public static Uri getContentUri(String volume) { return at(volume, "audio/genres"); }
            public static Uri getContentUriForAudioId(String volume, int id) { return at(volume, "audio/media/" + id + "/genres"); }
        }

        public static final class Playlists implements BaseColumns {
            public static final Uri EXTERNAL_CONTENT_URI = at("external", "audio/playlists");
            public static final String NAME = "name", DATA = "_data", DATE_ADDED = "date_added";
            public static Uri getContentUri(String volume) { return at(volume, "audio/playlists"); }
            public static final class Members implements AudioColumns {
                public static final String AUDIO_ID = "audio_id", PLAYLIST_ID = "playlist_id", PLAY_ORDER = "play_order";
                public static Uri getContentUri(String volume, long id) { return at(volume, "audio/playlists/" + id + "/members"); }
            }
        }
    }
}
