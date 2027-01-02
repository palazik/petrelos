// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class Build {
    public static final String UNKNOWN = "unknown";
    public static final String MODEL = "PetrelOS", MANUFACTURER = "PetrelOS", BRAND = "PetrelOS", DEVICE = "petrel",
        PRODUCT = "petrel", BOARD = "petrel", HARDWARE = "petrel", HOST = "petrel", USER = "petrel", ID = "PetrelOS",
        DISPLAY = "PetrelOS", TYPE = "user", TAGS = "release-keys", BOOTLOADER = UNKNOWN, RADIO = UNKNOWN,
        SERIAL = UNKNOWN, CPU_ABI = "arm64-v8a", CPU_ABI2 = "", FINGERPRINT = "petrel/petrel/petrel:6.0/PetrelOS/1:user/release-keys";
    public static final String[] SUPPORTED_ABIS = {"arm64-v8a"};
    public static final String[] SUPPORTED_64_BIT_ABIS = {"arm64-v8a"};
    public static final String[] SUPPORTED_32_BIT_ABIS = {};
    public static final long TIME = 1700000000000L;

    public static class VERSION {
        public static final int SDK_INT = Integer.parseInt(petrel.Host.info(petrel.Host.INFO_SDK));
        public static final String SDK = "" + SDK_INT, RELEASE = "6.0 7.0 7.1 8.0 8.1 9 10 11 12 12 13 14".split(" ")[SDK_INT - 23], INCREMENTAL = "1", CODENAME = "REL", BASE_OS = "", SECURITY_PATCH = "";
        /** The version times 100,000, and a small one behind it: here always 0. */
        public static final int PREVIEW_SDK_INT = 0, SDK_INT_FULL = SDK_INT * 100000;
    }

    public static class VERSION_CODES {
        public static final int HONEYCOMB = 11, ICE_CREAM_SANDWICH = 14, JELLY_BEAN = 16, KITKAT = 19, LOLLIPOP = 21, M = 23, N = 24, O = 26;
    }

    public static String getRadioVersion() { return null; }
    public static String getSerial() { return UNKNOWN; }
}
