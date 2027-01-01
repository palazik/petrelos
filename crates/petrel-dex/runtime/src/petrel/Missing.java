// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** What is thrown where an app asks for something that is not there. The loop shows it and goes on. */
public final class Missing extends UnsupportedOperationException {
    public Missing(String what) {
        super(what + " is not supported");
    }
}
