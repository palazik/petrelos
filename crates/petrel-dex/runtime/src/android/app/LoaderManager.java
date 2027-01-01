// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Loader;
import android.os.Bundle;
import java.io.FileDescriptor;
import java.io.PrintWriter;

public abstract class LoaderManager {
    public interface LoaderCallbacks<D> {
        Loader<D> onCreateLoader(int id, Bundle arguments);
        void onLoadFinished(Loader<D> loader, D data);
        void onLoaderReset(Loader<D> loader);
    }

    public abstract <D> Loader<D> initLoader(int id, Bundle arguments, LoaderCallbacks<D> callback);
    public abstract <D> Loader<D> restartLoader(int id, Bundle arguments, LoaderCallbacks<D> callback);
    public abstract void destroyLoader(int id);
    public abstract <D> Loader<D> getLoader(int id);
    public abstract void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args);
    public static void enableDebugLogging(boolean on) {}
}
