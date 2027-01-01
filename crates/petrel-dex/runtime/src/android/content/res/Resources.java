// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

/** Only the density so far, and the error for what is not there. */
public class Resources {
    public static class NotFoundException extends RuntimeException {
        public NotFoundException() {}

        public NotFoundException(String text) {
            super(text);
        }

        public NotFoundException(String text, Exception cause) {
            super(text, cause);
        }
    }

    public static int petrelDensity() { return Math.round(petrel.Host.density() * 160); }
}
