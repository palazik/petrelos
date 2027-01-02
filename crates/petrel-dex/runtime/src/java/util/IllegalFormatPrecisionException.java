// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class IllegalFormatPrecisionException extends IllegalFormatException {
    private final int places;
    public IllegalFormatPrecisionException(int places) { this.places = places; }
    public int getPrecision() { return places; }
    public String getMessage() { return Integer.toString(places); }
}
