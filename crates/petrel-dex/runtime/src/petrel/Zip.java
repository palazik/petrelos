// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Packs and unpacks. The Rust side of it is `src/vm/native/zip.rs`. */
public final class Zip {
    private Zip() {}

    public static native Peer opens(boolean bare);
    public static native Peer packs(boolean bare, int level);
    /** Returns how much came out. `state` gets how much was taken, and 1 at the end or 2 if the data is wrong. */
    public static native int work(Peer zip, byte[] in, int from, int count, byte[] out, int to, int room, int flush, int[] state);
}
