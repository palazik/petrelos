// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.database.Cursor;
import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Map;
import java.util.TreeMap;

/** One step of several that belong together. Later steps can use what came of earlier ones. */
public class ContentProviderOperation implements Parcelable {
    private static final int INSERT = 1, UPDATE = 2, DELETE = 3, ASSERT = 4;
    public static final Parcelable.Creator<ContentProviderOperation> CREATOR = new Parcelable.Creator<ContentProviderOperation>() {
        public ContentProviderOperation createFromParcel(Parcel in) { return (ContentProviderOperation) in.readValue(null); }
        public ContentProviderOperation[] newArray(int size) { return new ContentProviderOperation[size]; }
    };

    private final int kind;
    private final Uri uri;
    private final String where;
    private final String[] args;
    private final ContentValues values, references;
    private final TreeMap<Integer, Integer> argumentReferences;
    private final Integer expected;
    private final boolean yield, lenient;

    private ContentProviderOperation(Builder from) {
        kind = from.kind;
        uri = from.uri;
        where = from.where;
        args = from.args;
        values = from.values;
        references = from.references;
        argumentReferences = from.argumentReferences;
        expected = from.expected;
        yield = from.yield;
        lenient = from.lenient;
    }

    public static Builder newInsert(Uri uri) { return new Builder(INSERT, uri); }
    public static Builder newUpdate(Uri uri) { return new Builder(UPDATE, uri); }
    public static Builder newDelete(Uri uri) { return new Builder(DELETE, uri); }
    public static Builder newAssertQuery(Uri uri) { return new Builder(ASSERT, uri); }

    public Uri getUri() { return uri; }
    public boolean isYieldAllowed() { return yield; }
    public boolean isExceptionAllowed() { return lenient; }
    public boolean isInsert() { return kind == INSERT; }
    public boolean isDelete() { return kind == DELETE; }
    public boolean isUpdate() { return kind == UPDATE; }
    public boolean isAssertQuery() { return kind == ASSERT; }
    public boolean isWriteOperation() { return kind != ASSERT; }
    public boolean isReadOperation() { return kind == ASSERT; }

    private static long reference(ContentProviderResult[] before, int count, int index) {
        if (index >= count) throw new ArrayIndexOutOfBoundsException("asked for back ref " + index + " but there are only " + count + " back refs");
        ContentProviderResult found = before[index];
        return found.uri != null ? ContentUris.parseId(found.uri) : found.count;
    }

    public ContentValues resolveValueBackReferences(ContentProviderResult[] before, int count) {
        if (references == null) return values;
        ContentValues out = values == null ? new ContentValues() : new ContentValues(values);
        for (String key : references.keySet()) out.put(key, reference(before, count, references.getAsInteger(key)));
        return out;
    }

    public String[] resolveSelectionArgsBackReferences(ContentProviderResult[] before, int count) {
        if (argumentReferences == null) return args;
        int size = Math.max(args == null ? 0 : args.length, argumentReferences.lastKey() + 1);
        String[] out = args == null ? new String[size] : java.util.Arrays.copyOf(args, size);
        for (Map.Entry<Integer, Integer> one : argumentReferences.entrySet()) out[one.getKey()] = String.valueOf(reference(before, count, one.getValue()));
        return out;
    }

    public ContentProviderResult apply(ContentProvider provider, ContentProviderResult[] before, int count) throws OperationApplicationException {
        try {
            return run(provider, before, count);
        } catch (Exception e) {
            if (lenient) return new ContentProviderResult(e);
            throw e;
        }
    }

    private ContentProviderResult run(ContentProvider provider, ContentProviderResult[] before, int count) throws OperationApplicationException {
        ContentValues values = resolveValueBackReferences(before, count);
        String[] args = resolveSelectionArgsBackReferences(before, count);
        if (kind == INSERT) {
            Uri made = provider.insert(uri, values);
            if (made == null) throw new OperationApplicationException("Insert into " + uri + " returned no result");
            return new ContentProviderResult(made);
        }
        int rows;
        if (kind == DELETE) {
            rows = provider.delete(uri, where, args);
        } else if (kind == UPDATE) {
            rows = provider.update(uri, values, where, args);
        } else {
            String[] columns = values == null ? null : values.keySet().toArray(new String[0]);
            try (Cursor cursor = provider.query(uri, columns, where, args, null)) {
                rows = cursor.getCount();
                while (columns != null && cursor.moveToNext()) {
                    for (int i = 0; i < columns.length; i++) {
                        if (!java.util.Objects.equals(cursor.getString(i), values.getAsString(columns[i]))) {
                            throw new OperationApplicationException("Found value " + cursor.getString(i) + " when expected " + values.getAsString(columns[i]) + " for column " + columns[i]);
                        }
                    }
                }
            }
        }
        if (expected != null && expected != rows) throw new OperationApplicationException("Expected " + expected + " rows but actual " + rows);
        return new ContentProviderResult(rows);
    }

    public String toString() { return "ContentProviderOperation{" + kind + " " + uri + "}"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public static class Builder {
        private final int kind;
        private final Uri uri;
        private String where;
        private String[] args;
        private ContentValues values, references;
        private TreeMap<Integer, Integer> argumentReferences;
        private Integer expected;
        private boolean yield, lenient;

        private Builder(int kind, Uri uri) {
            this.kind = kind;
            this.uri = java.util.Objects.requireNonNull(uri);
        }

        public ContentProviderOperation build() {
            if (kind == UPDATE && (values == null || values.isEmpty()) && references == null) throw new IllegalArgumentException("Empty values");
            return new ContentProviderOperation(this);
        }

        public Builder withValueBackReferences(ContentValues references) {
            this.references = references;
            return this;
        }

        public Builder withValueBackReference(String key, int before) {
            if (references == null) references = new ContentValues();
            references.put(key, before);
            return this;
        }

        public Builder withSelectionBackReference(int argument, int before) {
            if (argumentReferences == null) argumentReferences = new TreeMap<>();
            argumentReferences.put(argument, before);
            return this;
        }

        public Builder withValues(ContentValues more) {
            if (values == null) values = new ContentValues();
            values.putAll(more);
            return this;
        }

        public Builder withValue(String key, Object value) {
            if (values == null) values = new ContentValues();
            if (value == null) values.putNull(key);
            else if (value instanceof byte[]) values.put(key, (byte[]) value);
            else if (value instanceof Boolean) values.put(key, (Boolean) value);
            else if (value instanceof Double) values.put(key, (Double) value);
            else if (value instanceof Float) values.put(key, (Float) value);
            else if (value instanceof Long) values.put(key, (Long) value);
            else if (value instanceof Integer) values.put(key, (Integer) value);
            else if (value instanceof Short) values.put(key, (Short) value);
            else if (value instanceof Byte) values.put(key, (Byte) value);
            else if (value instanceof CharSequence) values.put(key, value.toString());
            else throw new IllegalArgumentException("bad value type: " + value.getClass().getName());
            return this;
        }

        public Builder withSelection(String where, String[] args) {
            this.where = where;
            this.args = args == null ? null : args.clone();
            return this;
        }

        public Builder withExpectedCount(int count) {
            expected = count;
            return this;
        }

        public Builder withYieldAllowed(boolean on) {
            yield = on;
            return this;
        }

        public Builder withExceptionAllowed(boolean on) {
            lenient = on;
            return this;
        }
    }
}
