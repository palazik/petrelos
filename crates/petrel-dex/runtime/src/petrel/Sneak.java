// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Throws what its caller did not say that it throws. */
public final class Sneak {
    public static RuntimeException up(Throwable error) {
        Sneak.<RuntimeException>out(error);
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void out(Throwable error) throws T {
        throw (T) error;
    }
}
