// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteDatabaseCorruptException;
import android.database.sqlite.SQLiteException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import petrel.Host;

/** Reads the files of SQLite, which apps bring along with their data in them. The layout is described at sqlite.org/fileformat.html. */
final class Import {
    private final Database db;
    private final byte[] in;
    private final int page, usable;
    private final Charset charset;

    private interface Rows { void row(long id, Object[] row); }

    Import(Database db, byte[] in) {
        this.db = db;
        this.in = in;
        int size = two(16);
        page = size == 1 ? 65536 : size;
        usable = page - (in[20] & 255);
        int encoding = (int) big(56, 4);
        charset = encoding == 2 ? StandardCharsets.UTF_16LE : encoding == 3 ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_8;
    }

    private int two(int at) { return (in[at] & 255) << 8 | in[at + 1] & 255; }

    private static long big(byte[] in, int at, int count) {
        long out = in[at];
        for (int i = 1; i < count; i++) out = out << 8 | in[at + i] & 255;
        return out;
    }

    private long big(int at, int count) { return big(in, at, count); }

    /** The number of the last `vary`, and where it ended. */
    private int end;

    private long vary(byte[] in, int at) {
        long out = 0;
        for (int i = 0; i < 8; i++) {
            byte one = in[at++];
            out = out << 7 | one & 127;
            if (one >= 0) {
                end = at;
                return out;
            }
        }
        end = at + 1;
        return out << 8 | in[at] & 255;
    }

    private void tree(int number, Rows out) {
        int start = (number - 1) * page, head = number == 1 ? start + 100 : start;
        int kind = in[head], count = two(head + 3), cells = head + (kind == 5 ? 12 : 8);
        if (kind != 5 && kind != 13) throw new SQLiteDatabaseCorruptException("database disk image is malformed (code 11 SQLITE_CORRUPT)");
        for (int i = 0; i < count; i++) {
            int cell = start + two(cells + 2 * i);
            if (kind == 5) {
                tree((int) big(cell, 4), out);
                continue;
            }
            int size = (int) vary(in, cell);
            long id = vary(in, end);
            out.row(id, record(payload(end, size)));
        }
        if (kind == 5) tree((int) big(head + 8, 4), out);
    }

    /** What does not fit on a page goes on in others. */
    private byte[] payload(int at, int size) {
        int most = usable - 35;
        if (size <= most) return Arrays.copyOfRange(in, at, at + size);
        int least = (usable - 12) * 32 / 255 - 23, here = least + (size - least) % (usable - 4);
        if (here > most) here = least;
        byte[] out = Arrays.copyOf(Arrays.copyOfRange(in, at, at + here), size);
        int next = (int) big(at + here, 4);
        while (here < size && next > 0) {
            int from = (next - 1) * page, count = Math.min(usable - 4, size - here);
            System.arraycopy(in, from + 4, out, here, count);
            here += count;
            next = (int) big(from, 4);
        }
        return out;
    }

    private Object[] record(byte[] data) {
        int head = (int) vary(data, 0), at = head, from = end;
        ArrayList<Object> out = new ArrayList<>();
        while (from < head) {
            long type = vary(data, from);
            from = end;
            int size = type >= 12 ? (int) (type - 12) / 2 : type < 5 ? (int) type : type == 5 ? 6 : type < 8 ? 8 : 0;
            if (type == 0) out.add(null);
            else if (type < 7) out.add(big(data, at, size));
            else if (type == 7) out.add(Double.longBitsToDouble(big(data, at, 8)));
            else if (type < 10) out.add(type - 8);
            else if (type % 2 == 0) out.add(Arrays.copyOfRange(data, at, at + size));
            else out.add(new String(data, at, size, charset));
            at += size;
        }
        return out.toArray();
    }

    void run() {
        ArrayList<Object[]> all = new ArrayList<>();
        tree(1, (id, row) -> all.add(row));
        HashMap<String, Integer> roots = new HashMap<>();
        for (Object[] one : all) if (one[0].equals("table") && one[3] instanceof Long) roots.put(Table.low((String) one[1]), (int) (long) (Long) one[3]);
        // First tables, because the others need them.
        for (int turn = 0; turn < 2; turn++) {
            for (Object[] one : all) {
                String name = (String) one[1], sql = (String) one[4];
                if (sql == null || name.startsWith("sqlite_") || one[0].equals("table") != (turn == 0) || shadow(all, name)) continue;
                try {
                    db.repeat(sql);
                } catch (SQLiteException e) {
                    if (turn == 0) throw e;
                    Host.problem("The " + one[0] + " " + name + " of a database was left out: " + e.getMessage());
                    continue;
                }
                if (turn == 0) fill(db.tables.get(Table.low(name)), roots);
            }
        }
        if (roots.containsKey("sqlite_sequence")) {
            tree(roots.get("sqlite_sequence"), (id, row) -> {
                Table table = db.tables.get(Table.low(Values.text(row[0])));
                if (table != null) table.last = Math.max(table.last, Values.number(row[1]).longValue());
            });
        }
        db.userVersion = (int) big(60, 4);
        db.schemaVersion = (int) big(40, 4);
    }

    /** Full text search keeps what it needs in tables of its own. */
    private static boolean shadow(ArrayList<Object[]> all, String name) {
        for (Object[] one : all) {
            if (one[4] == null || !((String) one[4]).toUpperCase(java.util.Locale.ROOT).startsWith("CREATE VIRTUAL")) continue;
            for (String end : new String[] {"_content", "_segments", "_segdir", "_docsize", "_stat", "_data", "_idx", "_config"}) if (name.equalsIgnoreCase(one[1] + end)) return true;
        }
        return false;
    }

    private void fill(Table table, HashMap<String, Integer> roots) {
        int width = table.columns.size(), skip = table.search ? 1 : 0;
        Integer root = roots.get(Table.low(table.name) + (table.search ? "_content" : ""));
        if (root == null || root == 0) return;
        if (in[(root - 1) * page] == 2 || in[(root - 1) * page] == 10) throw new SQLiteException("The table " + table.name + " is WITHOUT ROWID, which cannot be read from a file of SQLite yet");
        Object[] otherwise = new Object[width];
        Env none = new Env(null, db, new Object[0], 0);
        for (int i = 0; i < width; i++) {
            Table.Column column = table.columns.get(i);
            otherwise[i] = column.otherwise == null ? null : Values.apply(column.affinity, column.otherwise.get(none));
        }
        tree(root, (id, row) -> {
            Object[] own = new Object[width];
            for (int i = 0; i < width; i++) {
                // Rows from before a column was added are shorter.
                own[i] = i + skip < row.length ? row[i + skip] : otherwise[i];
                if (own[i] instanceof Long && table.columns.get(i).affinity == Values.REAL) own[i] = ((Long) own[i]).doubleValue();
            }
            if (table.id >= 0) own[table.id] = id;
            table.put(id, own);
        });
    }
}
