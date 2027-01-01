// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Set;

public final class MediaMetadata implements Parcelable {
    public static final String METADATA_KEY_TITLE = "android.media.metadata.TITLE",
        METADATA_KEY_ARTIST = "android.media.metadata.ARTIST", METADATA_KEY_DURATION = "android.media.metadata.DURATION",
        METADATA_KEY_ALBUM = "android.media.metadata.ALBUM", METADATA_KEY_AUTHOR = "android.media.metadata.AUTHOR",
        METADATA_KEY_WRITER = "android.media.metadata.WRITER", METADATA_KEY_COMPOSER = "android.media.metadata.COMPOSER",
        METADATA_KEY_COMPILATION = "android.media.metadata.COMPILATION", METADATA_KEY_DATE = "android.media.metadata.DATE",
        METADATA_KEY_YEAR = "android.media.metadata.YEAR", METADATA_KEY_GENRE = "android.media.metadata.GENRE",
        METADATA_KEY_TRACK_NUMBER = "android.media.metadata.TRACK_NUMBER",
        METADATA_KEY_NUM_TRACKS = "android.media.metadata.NUM_TRACKS",
        METADATA_KEY_DISC_NUMBER = "android.media.metadata.DISC_NUMBER",
        METADATA_KEY_ALBUM_ARTIST = "android.media.metadata.ALBUM_ARTIST", METADATA_KEY_ART = "android.media.metadata.ART",
        METADATA_KEY_ART_URI = "android.media.metadata.ART_URI", METADATA_KEY_ALBUM_ART = "android.media.metadata.ALBUM_ART",
        METADATA_KEY_ALBUM_ART_URI = "android.media.metadata.ALBUM_ART_URI",
        METADATA_KEY_USER_RATING = "android.media.metadata.USER_RATING",
        METADATA_KEY_RATING = "android.media.metadata.RATING",
        METADATA_KEY_DISPLAY_TITLE = "android.media.metadata.DISPLAY_TITLE",
        METADATA_KEY_DISPLAY_SUBTITLE = "android.media.metadata.DISPLAY_SUBTITLE",
        METADATA_KEY_DISPLAY_DESCRIPTION = "android.media.metadata.DISPLAY_DESCRIPTION",
        METADATA_KEY_DISPLAY_ICON = "android.media.metadata.DISPLAY_ICON",
        METADATA_KEY_DISPLAY_ICON_URI = "android.media.metadata.DISPLAY_ICON_URI",
        METADATA_KEY_MEDIA_ID = "android.media.metadata.MEDIA_ID",
        METADATA_KEY_MEDIA_URI = "android.media.metadata.MEDIA_URI",
        METADATA_KEY_BT_FOLDER_TYPE = "android.media.metadata.BT_FOLDER_TYPE";
    public static final Parcelable.Creator<MediaMetadata> CREATOR = new Parcelable.Creator<MediaMetadata>() {
        public MediaMetadata createFromParcel(Parcel in) { return new MediaMetadata(in.readBundle()); }
        public MediaMetadata[] newArray(int size) { return new MediaMetadata[size]; }
    };

    public static final class Builder {
        private final Bundle all;
        public Builder() { all = new Bundle(); }
        public Builder(MediaMetadata from) { all = new Bundle(from.all); }
        public Builder putText(String key, CharSequence value) { all.putCharSequence(key, value); return this; }
        public Builder putString(String key, String value) { all.putCharSequence(key, value); return this; }
        public Builder putLong(String key, long value) { all.putLong(key, value); return this; }
        public Builder putRating(String key, Rating value) { all.putParcelable(key, value); return this; }
        public Builder putBitmap(String key, Bitmap value) { all.putParcelable(key, value); return this; }
        public MediaMetadata build() { return new MediaMetadata(new Bundle(all)); }
    }

    private final Bundle all;
    private MediaMetadata(Bundle all) { this.all = all; }
    public boolean containsKey(String key) { return all.containsKey(key); }
    public CharSequence getText(String key) { return all.getCharSequence(key); }
    public String getString(String key) { CharSequence out = getText(key); return out == null ? null : out.toString(); }
    public long getLong(String key) { return all.getLong(key, 0); }
    public Rating getRating(String key) { return all.getParcelable(key); }
    public Bitmap getBitmap(String key) { return all.getParcelable(key); }
    public int size() { return all.size(); }
    public Set<String> keySet() { return all.keySet(); }

    public MediaDescription getDescription() {
        return new MediaDescription.Builder().setMediaId(getString(METADATA_KEY_MEDIA_ID)).setTitle(getText(METADATA_KEY_TITLE)).setSubtitle(getText(METADATA_KEY_ARTIST))
            .setDescription(getText(METADATA_KEY_ALBUM)).setIconBitmap(getBitmap(METADATA_KEY_ALBUM_ART)).build();
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeBundle(all); }
}
