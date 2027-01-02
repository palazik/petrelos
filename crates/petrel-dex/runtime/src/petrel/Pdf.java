// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Writes PDF files. The Rust side of it is `src/vm/pdf.rs`. */
public final class Pdf {
    private Pdf() {}

    /** Pages as a file: what each of them has remembered, and how wide and high it is. */
    public static native byte[] write(Peer[] pages, int[] sizes);
}
