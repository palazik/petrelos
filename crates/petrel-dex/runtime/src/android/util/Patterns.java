// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.util.regex.Pattern;

public class Patterns {
    public static final Pattern WEB_URL = Pattern.compile("(?i)(https?://)?([a-z0-9]([a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}(:\\d{1,5})?(/[^\\s]*)?");
    public static final Pattern EMAIL_ADDRESS = Pattern.compile("[a-zA-Z0-9+._%\\-]{1,256}@[a-zA-Z0-9][a-zA-Z0-9\\-]{0,64}(\\.[a-zA-Z0-9][a-zA-Z0-9\\-]{0,25})+");
    public static final Pattern PHONE = Pattern.compile("(\\+[0-9]+[\\- .]*)?(\\([0-9]+\\)[\\- .]*)?([0-9][0-9\\- .]+[0-9])");

    private Patterns() {}
}
