// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Arrays;

public class Signature implements Parcelable {
    public static final Parcelable.Creator<Signature> CREATOR = new Parcelable.Creator<Signature>() {
        public Signature createFromParcel(Parcel in) { return new Signature(in.createByteArray()); }
        public Signature[] newArray(int size) { return new Signature[size]; }
    };

    private final byte[] bytes;

    public Signature(byte[] bytes) {
        this.bytes = bytes.clone();
    }

    public Signature(String text) {
        if (text.length() % 2 != 0) throw new IllegalArgumentException("text size " + text.length() + " is not even");
        bytes = new byte[text.length() / 2];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) Integer.parseInt(text.substring(2 * i, 2 * i + 2), 16);
    }

    public byte[] toByteArray() { return bytes.clone(); }
    public String toCharsString() { return new String(toChars()); }
    public char[] toChars() { return toChars(null, null); }

    public char[] toChars(char[] out, int[] length) {
        if (out == null || out.length < 2 * bytes.length) out = new char[2 * bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            out[2 * i] = Character.forDigit(bytes[i] >> 4 & 15, 16);
            out[2 * i + 1] = Character.forDigit(bytes[i] & 15, 16);
        }
        if (length != null) length[0] = bytes.length;
        return out;
    }

    public boolean equals(Object other) { return other instanceof Signature && Arrays.equals(((Signature) other).bytes, bytes); }
    public int hashCode() { return Arrays.hashCode(bytes); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeByteArray(bytes); }
}
