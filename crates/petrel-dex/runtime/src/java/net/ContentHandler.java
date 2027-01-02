// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** Makes a thing out of what comes from a connection. */
public abstract class ContentHandler {
    public ContentHandler() {}
    public abstract Object getContent(URLConnection from) throws IOException;

    public Object getContent(URLConnection from, Class[] kinds) throws IOException {
        Object all = getContent(from);
        for (Class<?> one : kinds) if (one.isInstance(all)) return all;
        return null;
    }
}
