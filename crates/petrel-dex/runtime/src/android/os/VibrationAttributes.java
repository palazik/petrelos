// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class VibrationAttributes implements Parcelable {
    public static final int USAGE_CLASS_UNKNOWN = 0, USAGE_CLASS_ALARM = 1, USAGE_CLASS_FEEDBACK = 2, USAGE_CLASS_MEDIA = 3, USAGE_CLASS_MASK = 15, USAGE_UNKNOWN = 0, USAGE_ALARM = 17, USAGE_RINGTONE = 33,
        USAGE_NOTIFICATION = 49, USAGE_COMMUNICATION_REQUEST = 65, USAGE_TOUCH = 18, USAGE_PHYSICAL_EMULATION = 34, USAGE_HARDWARE_FEEDBACK = 50, USAGE_ACCESSIBILITY = 66, USAGE_IME_FEEDBACK = 82,
        USAGE_GESTURE_INPUT = 98, USAGE_MEDIA = 19, FLAG_BYPASS_INTERRUPTION_POLICY = 1;
    private final int usage, flags;

    private VibrationAttributes(int usage, int flags) {
        this.usage = usage;
        this.flags = flags;
    }

    public static VibrationAttributes createForUsage(int usage) { return new VibrationAttributes(usage, 0); }
    public int getUsageClass() { return usage & USAGE_CLASS_MASK; }
    public int getUsage() { return usage; }
    public int getFlags() { return flags; }
    public boolean isFlagSet(int flag) { return (flags & flag) != 0; }
    public int describeContents() { return 0; }
    public boolean equals(Object other) { return other instanceof VibrationAttributes && ((VibrationAttributes) other).usage == usage && ((VibrationAttributes) other).flags == flags; }
    public int hashCode() { return 31 * usage + flags; }

    public void writeToParcel(Parcel out, int ignored) {
        out.writeInt(usage);
        out.writeInt(flags);
    }

    public static final Creator<VibrationAttributes> CREATOR = new Creator<VibrationAttributes>() {
        public VibrationAttributes createFromParcel(Parcel in) { return new VibrationAttributes(in.readInt(), in.readInt()); }
        public VibrationAttributes[] newArray(int size) { return new VibrationAttributes[size]; }
    };

    public static final class Builder {
        private int usage, flags;

        public Builder() {}

        public Builder(VibrationAttributes from) {
            usage = from.usage;
            flags = from.flags;
        }

        public Builder setUsage(int usage) { this.usage = usage; return this; }
        public Builder setFlags(int flags, int mask) { this.flags = this.flags & ~mask | flags & mask; return this; }
        public VibrationAttributes build() { return new VibrationAttributes(usage, flags); }
    }
}
