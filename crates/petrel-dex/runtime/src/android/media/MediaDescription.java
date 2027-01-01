// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

public class MediaDescription implements Parcelable {
    public static final String EXTRA_BT_FOLDER_TYPE = "android.media.extra.BT_FOLDER_TYPE";
    public static final long BT_FOLDER_TYPE_MIXED = 0l, BT_FOLDER_TYPE_TITLES = 1l, BT_FOLDER_TYPE_ALBUMS = 2l,
        BT_FOLDER_TYPE_ARTISTS = 3l, BT_FOLDER_TYPE_GENRES = 4l, BT_FOLDER_TYPE_PLAYLISTS = 5l, BT_FOLDER_TYPE_YEARS = 6l;
    public static final Parcelable.Creator<MediaDescription> CREATOR = new Parcelable.Creator<MediaDescription>() {
        public MediaDescription createFromParcel(Parcel in) { return new Builder().setMediaId(in.readString()).setTitle(in.readString()).setSubtitle(in.readString()).setExtras(in.readBundle()).build(); }
        public MediaDescription[] newArray(int size) { return new MediaDescription[size]; }
    };

    public static class Builder {
        private final MediaDescription out = new MediaDescription();
        public Builder setMediaId(String id) { out.id = id; return this; }
        public Builder setTitle(CharSequence text) { out.title = text; return this; }
        public Builder setSubtitle(CharSequence text) { out.subtitle = text; return this; }
        public Builder setDescription(CharSequence text) { out.text = text; return this; }
        public Builder setIconBitmap(Bitmap icon) { out.icon = icon; return this; }
        public Builder setIconUri(Uri uri) { out.iconUri = uri; return this; }
        public Builder setExtras(Bundle extras) { out.extras = extras; return this; }
        public Builder setMediaUri(Uri uri) { out.uri = uri; return this; }
        public MediaDescription build() { return out; }
    }

    private String id;
    private CharSequence title, subtitle, text;
    private Bitmap icon;
    private Uri iconUri, uri;
    private Bundle extras;
    MediaDescription() {}
    public String getMediaId() { return id; }
    public CharSequence getTitle() { return title; }
    public CharSequence getSubtitle() { return subtitle; }
    public CharSequence getDescription() { return text; }
    public Bitmap getIconBitmap() { return icon; }
    public Uri getIconUri() { return iconUri; }
    public Bundle getExtras() { return extras; }
    public Uri getMediaUri() { return uri; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(id); out.writeString(title == null ? null : title.toString()); out.writeString(subtitle == null ? null : subtitle.toString()); out.writeBundle(extras); }
    public String toString() { return title + ", " + subtitle + ", " + text; }
}
