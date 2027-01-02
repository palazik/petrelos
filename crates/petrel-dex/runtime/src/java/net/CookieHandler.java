// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public abstract class CookieHandler {
    private static CookieHandler one;
    public static synchronized CookieHandler getDefault() { return one; }
    public static synchronized void setDefault(CookieHandler other) { one = other; }
    public abstract Map<String, List<String>> get(URI uri, Map<String, List<String>> asked) throws IOException;
    public abstract void put(URI uri, Map<String, List<String>> answered) throws IOException;
}
