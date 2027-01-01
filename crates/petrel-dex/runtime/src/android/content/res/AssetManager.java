// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

/** The files that an app brings along. */
public final class AssetManager implements AutoCloseable {
    public InputStream open(String name) throws IOException {
        byte[] bytes = petrel.Host.packed("assets/" + name);
        if (bytes == null) throw new FileNotFoundException(name);
        return new ByteArrayInputStream(bytes);
    }

    public void close() {}
}
