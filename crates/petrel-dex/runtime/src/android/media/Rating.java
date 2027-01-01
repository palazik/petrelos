// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.os.Parcel;
import android.os.Parcelable;

public final class Rating implements Parcelable {
    public static final int RATING_NONE = 0, RATING_HEART = 1, RATING_THUMB_UP_DOWN = 2, RATING_3_STARS = 3,
        RATING_4_STARS = 4, RATING_5_STARS = 5, RATING_PERCENTAGE = 6;
    public static final Parcelable.Creator<Rating> CREATOR = new Parcelable.Creator<Rating>() {
        public Rating createFromParcel(Parcel in) { return new Rating(in.readInt(), in.readFloat()); }
        public Rating[] newArray(int size) { return new Rating[size]; }
    };
    private final int style;
    private final float value;
    private Rating(int style, float value) { this.style = style; this.value = value; }
    public static Rating newUnratedRating(int style) { return new Rating(style, -1); }
    public static Rating newHeartRating(boolean on) { return new Rating(RATING_HEART, on ? 1 : 0); }
    public static Rating newThumbRating(boolean up) { return new Rating(RATING_THUMB_UP_DOWN, up ? 1 : 0); }
    public static Rating newStarRating(int style, float stars) { return new Rating(style, stars); }
    public static Rating newPercentageRating(float percent) { return new Rating(RATING_PERCENTAGE, percent); }
    public boolean isRated() { return value >= 0; }
    public int getRatingStyle() { return style; }
    public boolean hasHeart() { return style == RATING_HEART && value == 1; }
    public boolean isThumbUp() { return style == RATING_THUMB_UP_DOWN && value == 1; }
    public float getStarRating() { return value; }
    public float getPercentRating() { return value; }
    public int describeContents() { return style; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(style); out.writeFloat(value); }
}
