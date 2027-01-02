// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** An answer asks for another try, and what was sent on its way cannot be sent again. */
public class HttpRetryException extends IOException {
    private final int code;
    private final String place;
    public HttpRetryException(String why, int code) { this(why, code, null); }
    public HttpRetryException(String why, int code, String place) { super(why); this.code = code; this.place = place; }
    public int responseCode() { return code; }
    public String getReason() { return super.getMessage(); }
    public String getLocation() { return place; }
}
