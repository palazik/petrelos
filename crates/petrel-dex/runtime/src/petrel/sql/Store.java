// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import petrel.Files;

/**
 * The file of a database. It starts with a line that says what it is. Then come pieces, one for each time something
 * was kept: its length, a sum over it, and what changed. A piece that did not get finished does not count.
 * From time to time the file is written anew with only what is there.
 */
final class Store {
    private static final byte[] HEAD = "PetrelOS SQL 1\n".getBytes(StandardCharsets.UTF_8);
    private static final int SQL = 1, TABLE = 2, PUT = 3, REMOVE = 4, LAST = 5, VERSION = 6;

    private final Database db;
    private final String path;
    private byte[] bytes = new byte[256];
    private int size;
    private Table now;
    private long length, whole;
    private boolean loading;
    /** A file from SQLite. It stays as it is until something changes. */
    private boolean other;

    Store(Database db, String path) {
        this.db = db;
        this.path = path;
    }

    long length() { return length; }
    int size() { return size; }

    void back(int size) {
        this.size = size;
        now = null;
    }

    // ---- Writing

    private void room(int more) { if (size + more > bytes.length) bytes = Arrays.copyOf(bytes, Math.max(size + more, bytes.length * 2)); }

    private void number(long value) {
        room(10);
        value = value << 1 ^ value >> 63;
        while ((value & ~127L) != 0) {
            bytes[size++] = (byte) (value | 128);
            value >>>= 7;
        }
        bytes[size++] = (byte) value;
    }

    private void bytes(byte[] more) {
        number(more.length);
        room(more.length);
        System.arraycopy(more, 0, bytes, size, more.length);
        size += more.length;
    }

    private void text(String text) { bytes(text.getBytes(StandardCharsets.UTF_8)); }
    private void kind(int kind) {
        room(1);
        bytes[size++] = (byte) kind;
    }

    private void value(Object value) {
        if (value == null) {
            kind(0);
        } else if (value instanceof Long) {
            kind(1);
            number((Long) value);
        } else if (value instanceof Double) {
            kind(2);
            room(8);
            long bits = Double.doubleToRawLongBits((Double) value);
            for (int i = 56; i >= 0; i -= 8) bytes[size++] = (byte) (bits >> i);
        } else if (value instanceof String) {
            kind(3);
            text((String) value);
        } else {
            kind(4);
            bytes((byte[]) value);
        }
    }

    private boolean off() { return loading || path == null; }

    private void table(Table table) {
        if (now == table) return;
        now = table;
        kind(TABLE);
        text(table.name);
    }

    void put(Table table, long id, Object[] row) {
        if (off()) return;
        table(table);
        kind(PUT);
        number(id);
        number(row.length);
        for (Object one : row) value(one);
    }

    void remove(Table table, long id) {
        if (off()) return;
        table(table);
        kind(REMOVE);
        number(id);
    }

    void last(Table table) {
        if (off()) return;
        table(table);
        kind(LAST);
        number(table.last);
    }

    void statement(String sql) {
        if (off()) return;
        now = null;
        kind(SQL);
        text(sql);
    }

    void version(int version) {
        if (off()) return;
        kind(VERSION);
        number(version);
    }

    private byte[] piece() {
        CRC32 sum = new CRC32();
        sum.update(bytes, 0, size);
        byte[] out = new byte[size + 8];
        int crc = (int) sum.getValue();
        for (int i = 0; i < 4; i++) {
            out[i] = (byte) (size >> 24 - 8 * i);
            out[4 + i] = (byte) (crc >> 24 - 8 * i);
        }
        System.arraycopy(bytes, 0, out, 8, size);
        return out;
    }

    void commit() {
        now = null;
        if (off() || size == 0) return;
        if (other || length > 4 * whole + (4 << 20)) {
            write();
            return;
        }
        byte[] piece = piece();
        try {
            Files.write(path, length, piece, 0, piece.length);
        } catch (IOException e) {
            throw new android.database.sqlite.SQLiteDiskIOException("disk I/O error: " + e.getMessage() + " (code 778 SQLITE_IOERR_WRITE)");
        }
        length += piece.length;
        size = 0;
    }

    /** The whole file, next to the old one until it is complete. */
    void write() {
        if (path == null) return;
        size = 0;
        now = null;
        for (Table one : db.tables.values()) {
            if (one.temporary) continue;
            statement(one.sql);
            for (Table.Index index : one.indexes) if (index.sql != null) statement(index.sql);
            for (int i = 0; i < one.size; i++) put(one, one.ids[i], one.rows[i]);
            if (one.counts) last(one);
        }
        for (Database.View one : db.views.values()) if (!one.temporary) statement(one.sql);
        for (Database.Trigger one : db.triggers.values()) if (!one.temporary) statement(one.sql);
        version(db.userVersion);
        byte[] piece = piece(), all = Arrays.copyOf(HEAD, HEAD.length + piece.length);
        System.arraycopy(piece, 0, all, HEAD.length, piece.length);
        size = 0;
        now = null;
        String fresh = path + "-new";
        try {
            Files.create(fresh, false);
            Files.write(fresh, 0, all, 0, all.length);
        } catch (IOException e) {
            Files.delete(fresh);
            throw new android.database.sqlite.SQLiteDiskIOException("disk I/O error: " + e.getMessage() + " (code 778 SQLITE_IOERR_WRITE)");
        }
        if (!Files.rename(fresh, path)) throw new android.database.sqlite.SQLiteDiskIOException("disk I/O error (code 10 SQLITE_IOERR)");
        length = whole = all.length;
        other = false;
    }

    void tidy() { if (path != null && !other && length > 2 * whole + (64 << 10) && Files.exists(path)) write(); }

    // ---- Reading

    private byte[] in;
    private int at;

    private long number() {
        long out = 0;
        for (int shift = 0; ; shift += 7) {
            byte one = in[at++];
            out |= (long) (one & 127) << shift;
            if (one >= 0) return out >>> 1 ^ -(out & 1);
        }
    }

    private String text() {
        int count = (int) number();
        at += count;
        return new String(in, at - count, count, StandardCharsets.UTF_8);
    }

    private Object value() {
        switch (in[at++]) {
            case 0: return null;
            case 1: return number();
            case 2: {
                long bits = 0;
                for (int i = 0; i < 8; i++) bits = bits << 8 | in[at++] & 255;
                return Double.longBitsToDouble(bits);
            }
            case 3: return text();
            default: {
                int count = (int) number();
                at += count;
                return Arrays.copyOfRange(in, at - count, at);
            }
        }
    }

    private int four(int from) { return in[from] << 24 | (in[from + 1] & 255) << 16 | (in[from + 2] & 255) << 8 | in[from + 3] & 255; }

    private static boolean starts(byte[] all, byte[] start) {
        if (all.length < start.length) return false;
        for (int i = 0; i < start.length; i++) if (all[i] != start[i]) return false;
        return true;
    }

    void load() {
        try {
            in = Files.exists(path) ? Files.all(path) : new byte[0];
            if (in.length == 0) {
                Files.create(path, false);
                Files.write(path, 0, HEAD, 0, HEAD.length);
                length = whole = HEAD.length;
                return;
            }
        } catch (IOException e) {
            throw new android.database.sqlite.SQLiteCantOpenDatabaseException("unable to open database file: " + path + " (code 14 SQLITE_CANTOPEN)");
        }
        loading = true;
        try {
            if (starts(in, HEAD)) {
                pieces();
            } else if (starts(in, "SQLite format 3\0".getBytes(StandardCharsets.UTF_8))) {
                new Import(db, in).run();
                length = whole = in.length;
                other = true;
            } else {
                throw new android.database.sqlite.SQLiteDatabaseCorruptException("file is not a database (code 26 SQLITE_NOTADB)");
            }
            db.forget();
        } finally {
            loading = false;
            in = null;
        }
    }

    private void pieces() {
        at = HEAD.length;
        whole = 0;
        while (at + 8 <= in.length) {
            int count = four(at), sum = four(at + 4);
            if (count < 0 || at + 8 + count > in.length) break;
            CRC32 own = new CRC32();
            own.update(in, at + 8, count);
            if ((int) own.getValue() != sum) break;
            at += 8;
            piece(at + count);
            if (whole == 0) whole = at;
        }
        length = at;
    }

    private void piece(int end) {
        Table table = null;
        while (at < end) {
            switch (in[at++]) {
                case SQL: db.repeat(text()); break;
                case TABLE: table = db.tables.get(Table.low(text())); break;
                case PUT: {
                    long id = number();
                    Object[] row = new Object[(int) number()];
                    for (int i = 0; i < row.length; i++) row[i] = value();
                    table.put(id, row);
                    break;
                }
                case REMOVE: table.remove(number()); break;
                case LAST: table.last = number(); break;
                case VERSION: db.userVersion = (int) number(); break;
                default: throw new android.database.sqlite.SQLiteDatabaseCorruptException("database disk image is malformed (code 11 SQLITE_CORRUPT)");
            }
        }
    }
}
