// SPDX-License-Identifier: GPL-3.0-or-later
package android.print;

import android.os.Parcel;
import android.os.Parcelable;

public final class PrintDocumentInfo implements Parcelable {
    public static final int PAGE_COUNT_UNKNOWN = -1, CONTENT_TYPE_UNKNOWN = -1, CONTENT_TYPE_DOCUMENT = 0, CONTENT_TYPE_PHOTO = 1;
    public static final Parcelable.Creator<PrintDocumentInfo> CREATOR = new Parcelable.Creator<PrintDocumentInfo>() {
        public PrintDocumentInfo createFromParcel(Parcel in) { return (PrintDocumentInfo) in.readValue(null); }
        public PrintDocumentInfo[] newArray(int size) { return new PrintDocumentInfo[size]; }
    };
    private final String name;
    private int pages = PAGE_COUNT_UNKNOWN, type = CONTENT_TYPE_DOCUMENT;

    public static final class Builder {
        private final PrintDocumentInfo out;

        public Builder(String name) {
            if (name == null || name.isEmpty()) throw new IllegalArgumentException("name cannot be empty");
            out = new PrintDocumentInfo(name);
        }

        public Builder setPageCount(int count) { out.pages = count; return this; }
        public Builder setContentType(int type) { out.type = type; return this; }
        public PrintDocumentInfo build() { return out; }
    }

    private PrintDocumentInfo(String name) {
        this.name = name;
    }

    public String getName() { return name; }
    public int getPageCount() { return pages; }
    public int getContentType() { return type; }
    public long getDataSize() { return 0; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
