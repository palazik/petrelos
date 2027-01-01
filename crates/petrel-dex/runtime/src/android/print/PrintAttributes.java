// SPDX-License-Identifier: GPL-3.0-or-later
package android.print;

import android.content.pm.PackageManager;
import android.os.Parcel;
import android.os.Parcelable;

public final class PrintAttributes implements Parcelable {
    public static final int COLOR_MODE_MONOCHROME = 1, COLOR_MODE_COLOR = 2, DUPLEX_MODE_NONE = 1, DUPLEX_MODE_LONG_EDGE = 2, DUPLEX_MODE_SHORT_EDGE = 4;
    public static final Parcelable.Creator<PrintAttributes> CREATOR = new Parcelable.Creator<PrintAttributes>() {
        public PrintAttributes createFromParcel(Parcel in) { return (PrintAttributes) in.readValue(null); }
        public PrintAttributes[] newArray(int size) { return new PrintAttributes[size]; }
    };

    /** In thousandths of an inch. */
    public static final class MediaSize {
        public static final MediaSize UNKNOWN_PORTRAIT = new MediaSize("UNKNOWN_PORTRAIT", "Unknown portrait", 1, Integer.MAX_VALUE), UNKNOWN_LANDSCAPE = new MediaSize("UNKNOWN_LANDSCAPE", "Unknown landscape", Integer.MAX_VALUE, 1),
            ISO_A3 = new MediaSize("ISO_A3", "ISO A3", 11690, 16540), ISO_A4 = new MediaSize("ISO_A4", "ISO A4", 8270, 11690), ISO_A5 = new MediaSize("ISO_A5", "ISO A5", 5830, 8270), ISO_A6 = new MediaSize("ISO_A6", "ISO A6", 4130, 5830),
            ISO_B5 = new MediaSize("ISO_B5", "ISO B5", 6930, 9840), NA_LETTER = new MediaSize("NA_LETTER", "Letter", 8500, 11000), NA_LEGAL = new MediaSize("NA_LEGAL", "Legal", 8500, 14000), NA_TABLOID = new MediaSize("NA_TABLOID", "Tabloid", 11000, 17000);
        private final String id, label;
        private final int width, height;

        public MediaSize(String id, String label, int width, int height) {
            if (id == null || id.isEmpty()) throw new IllegalArgumentException("id cannot be empty.");
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("The size has to be greater than zero.");
            this.id = id;
            this.label = label;
            this.width = width;
            this.height = height;
        }

        public String getId() { return id; }
        public CharSequence getLabel(PackageManager packages) { return label; }
        public int getWidthMils() { return width; }
        public int getHeightMils() { return height; }
        public boolean isPortrait() { return height >= width; }
        public MediaSize asPortrait() { return isPortrait() ? this : new MediaSize(id, label, height, width); }
        public MediaSize asLandscape() { return !isPortrait() ? this : new MediaSize(id, label, height, width); }
        public boolean equals(Object other) { return other instanceof MediaSize && ((MediaSize) other).width == width && ((MediaSize) other).height == height; }
        public int hashCode() { return width * 31 + height; }
        public String toString() { return "MediaSize{id: " + id + ", label: " + label + ", heightMils: " + height + ", widthMils: " + width + "}"; }
    }

    public static final class Resolution {
        private final String id, label;
        private final int x, y;

        public Resolution(String id, String label, int x, int y) {
            if (id == null || id.isEmpty()) throw new IllegalArgumentException("id cannot be empty.");
            if (label == null || label.isEmpty()) throw new IllegalArgumentException("label cannot be empty.");
            if (x <= 0 || y <= 0) throw new IllegalArgumentException("The resolution has to be greater than zero.");
            this.id = id;
            this.label = label;
            this.x = x;
            this.y = y;
        }

        public String getId() { return id; }
        public String getLabel() { return label; }
        public int getHorizontalDpi() { return x; }
        public int getVerticalDpi() { return y; }
        public boolean equals(Object other) { return other instanceof Resolution && ((Resolution) other).x == x && ((Resolution) other).y == y; }
        public int hashCode() { return x * 31 + y; }
    }

    public static final class Margins {
        public static final Margins NO_MARGINS = new Margins(0, 0, 0, 0);
        private final int left, top, right, bottom;

        public Margins(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        public int getLeftMils() { return left; }
        public int getTopMils() { return top; }
        public int getRightMils() { return right; }
        public int getBottomMils() { return bottom; }
        public int hashCode() { return ((left * 31 + top) * 31 + right) * 31 + bottom; }

        public boolean equals(Object other) {
            if (!(other instanceof Margins)) return false;
            Margins it = (Margins) other;
            return it.left == left && it.top == top && it.right == right && it.bottom == bottom;
        }
    }

    public static final class Builder {
        private final PrintAttributes out = new PrintAttributes();

        public Builder setMediaSize(MediaSize size) { out.size = size; return this; }
        public Builder setResolution(Resolution resolution) { out.resolution = resolution; return this; }
        public Builder setMinMargins(Margins margins) { out.margins = margins; return this; }
        public Builder setColorMode(int mode) { out.color = mode; return this; }
        public Builder setDuplexMode(int mode) { out.duplex = mode; return this; }
        public PrintAttributes build() { return out; }
    }

    private MediaSize size;
    private Resolution resolution;
    private Margins margins;
    private int color, duplex;

    PrintAttributes() {}

    public MediaSize getMediaSize() { return size; }
    public Resolution getResolution() { return resolution; }
    public Margins getMinMargins() { return margins; }
    public int getColorMode() { return color; }
    public int getDuplexMode() { return duplex; }
    public int hashCode() { return java.util.Objects.hash(size, resolution, margins, color, duplex); }

    public boolean equals(Object other) {
        if (!(other instanceof PrintAttributes)) return false;
        PrintAttributes it = (PrintAttributes) other;
        return java.util.Objects.equals(it.size, size) && java.util.Objects.equals(it.resolution, resolution) && java.util.Objects.equals(it.margins, margins) && it.color == color && it.duplex == duplex;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
