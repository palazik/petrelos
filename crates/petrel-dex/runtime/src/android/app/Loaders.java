// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Loader;
import android.os.Bundle;
import android.util.SparseArray;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;

/** The loaders of an activity and of its fragments. They outlive an activity that is made anew. */
final class Loaders {
    private final HashMap<String, Group> groups = new HashMap<>();

    /** `who` is a fragment, or null for the activity. */
    Group of(String who) {
        Group out = groups.get(who);
        if (out == null) groups.put(who, out = new Group());
        return out;
    }

    void start() { of(null).start(); }
    void stop(boolean keep) { of(null).stop(keep); }

    void destroy() {
        for (Group one : new ArrayList<>(groups.values())) one.destroy();
        groups.clear();
    }

    void forget(String who) {
        Group one = groups.remove(who);
        if (one != null) one.destroy();
    }

    void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) { for (Group one : groups.values()) one.dump(prefix, file, out, args); }

    private static final class Info implements Loader.OnLoadCompleteListener<Object> {
        final int id;
        final Group group;
        LoaderManager.LoaderCallbacks<Object> callback;
        Loader<Object> loader;
        Object data;
        boolean has, told, stale, gone;
        /** The one that this replaces. It goes when this one has something to show. */
        Info before;

        Info(Group group, int id, Bundle arguments, LoaderManager.LoaderCallbacks<Object> callback) {
            this.group = group;
            this.id = id;
            this.callback = callback;
            loader = callback.onCreateLoader(id, arguments);
            if (loader == null) throw new IllegalArgumentException("Object returned from onCreateLoader must not be null");
            loader.registerListener(id, this);
        }

        public void onLoadComplete(Loader<Object> loader, Object data) {
            if (gone || group.infos.get(id) != this) return;
            this.data = data;
            has = true;
            told = false;
            if (before != null) {
                before.destroy();
                before = null;
            }
            tell();
        }

        void tell() {
            if (!has || told || !group.started || stale) return;
            told = true;
            callback.onLoadFinished(loader, data);
        }

        void destroy() {
            if (gone) return;
            gone = true;
            if (before != null) before.destroy();
            if (has && callback != null) callback.onLoaderReset(loader);
            loader.unregisterListener(this);
            loader.reset();
            data = null;
        }
    }

    static final class Group extends LoaderManager {
        final SparseArray<Info> infos = new SparseArray<>();
        boolean started, kept;

        private ArrayList<Info> all() {
            ArrayList<Info> out = new ArrayList<>();
            for (int i = 0; i < infos.size(); i++) out.add(infos.valueAt(i));
            return out;
        }

        void start() {
            if (started) return;
            started = true;
            for (Info one : all()) {
                if (one.stale) {
                    infos.remove(one.id);
                    one.destroy();
                } else {
                    if (!kept || !one.loader.isStarted()) one.loader.startLoading();
                    one.tell();
                }
            }
            kept = false;
        }

        void stop(boolean keep) {
            if (!started) return;
            started = false;
            kept = keep;
            for (Info one : all()) {
                if (keep) one.stale = true;
                else one.loader.stopLoading();
                if (keep) one.told = false;
            }
        }

        void destroy() {
            for (Info one : all()) one.destroy();
            infos.clear();
        }

        public <D> Loader<D> initLoader(int id, Bundle arguments, LoaderCallbacks<D> callback) {
            Info info = infos.get(id);
            if (info == null) return make(id, arguments, callback, null);
            info.callback = (LoaderCallbacks<Object>) callback;
            info.stale = false;
            info.told = false;
            info.tell();
            return (Loader<D>) (Loader<?>) info.loader;
        }

        private <D> Loader<D> make(int id, Bundle arguments, LoaderCallbacks<D> callback, Info before) {
            Info info = new Info(this, id, arguments, (LoaderCallbacks<Object>) callback);
            info.before = before;
            infos.put(id, info);
            if (started) info.loader.startLoading();
            return (Loader<D>) (Loader<?>) info.loader;
        }

        public <D> Loader<D> restartLoader(int id, Bundle arguments, LoaderCallbacks<D> callback) {
            Info old = infos.get(id);
            if (old != null && !old.has) {
                old.loader.cancelLoad();
                Info older = old.before;
                old.before = null;
                old.destroy();
                old = older;
            } else if (old != null) {
                old.loader.abandon();
                if (old.before != null) old.before.destroy();
                old.before = null;
            }
            return make(id, arguments, callback, old);
        }

        public void destroyLoader(int id) {
            Info info = infos.get(id);
            infos.remove(id);
            if (info != null) info.destroy();
        }

        public <D> Loader<D> getLoader(int id) { return infos.get(id) == null ? null : (Loader<D>) (Loader<?>) infos.get(id).loader; }
        public void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) { for (Info one : all()) out.println(prefix + "#" + one.id + ": " + one.loader); }
    }
}
