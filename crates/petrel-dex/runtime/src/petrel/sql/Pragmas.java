// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.ArrayList;
import java.util.Arrays;

/** Questions about the database itself. Those that SQLite does not know are silent, and so are they here. */
final class Pragmas {
    private final Database.Job job;
    private final Database db;

    Pragmas(Database.Job job) {
        this.job = job;
        db = job.db;
    }

    private void names(String... names) { job.names = names; }
    private void row(Object... row) { job.rows.add(row); }

    private void one(String name, Object value) {
        names(name);
        row(value);
    }

    private static boolean on(String value) { return value.equals("1") || value.equalsIgnoreCase("on") || value.equalsIgnoreCase("true") || value.equalsIgnoreCase("yes"); }
    private static long flag(boolean on) { return on ? 1 : 0; }

    void run(String name, String value) {
        switch (name) {
            case "user_version":
                if (value == null) one(name, (long) db.userVersion);
                else db.version(Values.number(value).intValue());
                return;
            case "schema_version":
                if (value == null) one(name, (long) db.schemaVersion);
                return;
            case "foreign_keys":
                if (value == null) one(name, flag(db.foreign));
                else if (!db.inTransaction()) db.foreign = on(value);
                return;
            case "defer_foreign_keys":
                if (value == null) one(name, flag(db.allLate));
                else db.allLate = on(value);
                return;
            case "journal_mode": one(name, db.path == null ? "memory" : "delete"); return;
            case "encoding": if (value == null) one(name, "UTF-8"); return;
            case "integrity_check": case "quick_check": one(name, "ok"); return;
            case "synchronous": if (value == null) one(name, 2L); return;
            case "page_size": if (value == null) one(name, 4096L); return;
            case "page_count": one(name, (db.store.length() + 4095) / 4096); return;
            case "freelist_count": case "auto_vacuum": case "secure_delete": case "recursive_triggers": case "temp_store": case "read_uncommitted": case "query_only": case "mmap_size":
                if (value == null) one(name, 0L);
                return;
            case "cache_size": if (value == null) one(name, -2000L); return;
            case "busy_timeout": one("timeout", value == null ? 2500L : Values.number(value)); return;
            case "wal_checkpoint":
                names("busy", "log", "checkpointed");
                row(0L, -1L, -1L);
                return;
            case "database_list":
                names("seq", "name", "file");
                row(0L, "main", db.path == null ? "" : db.path);
                return;
            case "collation_list": {
                names("seq", "name");
                long at = 0;
                for (String one : new String[] {"UNICODE", "LOCALIZED", "RTRIM", "NOCASE", "BINARY"}) row(at++, one);
                return;
            }
            case "table_info": case "table_xinfo": info(value, name.equals("table_xinfo")); return;
            case "index_list": list(value); return;
            case "index_info": case "index_xinfo": index(value, name.equals("index_xinfo")); return;
            case "foreign_key_list": foreign(value); return;
            case "foreign_key_check": check(value); return;
        }
    }

    private void info(String name, boolean more) {
        names(more ? new String[] {"cid", "name", "type", "notnull", "dflt_value", "pk", "hidden"} : new String[] {"cid", "name", "type", "notnull", "dflt_value", "pk"});
        Table table = name == null ? null : db.table(name);
        if (table == null) {
            if (name == null || !db.views.containsKey(Table.low(name))) return;
            long at = 0;
            for (String column : db.viewNames(name)) row(at++, column, "", 0L, null, 0L, 0L);
            return;
        }
        for (int i = 0; i < table.columns.size(); i++) {
            Table.Column one = table.columns.get(i);
            Object[] row = {(long) i, one.name, one.type, flag(one.notNull != 0), one.otherwiseText, (long) one.primary, 0L};
            job.rows.add(more ? row : Arrays.copyOf(row, 6));
        }
    }

    private void list(String name) {
        names("seq", "name", "unique", "origin", "partial");
        Table table = name == null ? null : db.table(name);
        if (table == null) return;
        for (int i = table.indexes.size() - 1; i >= 0; i--) {
            Table.Index one = table.indexes.get(i);
            row((long) job.rows.size(), one.name, flag(one.unique), one.origin, flag(one.where != null));
        }
    }

    private void index(String name, boolean more) {
        names(more ? new String[] {"seqno", "cid", "name", "desc", "coll", "key"} : new String[] {"seqno", "cid", "name"});
        for (Table table : db.tables.values()) {
            for (Table.Index one : table.indexes) {
                if (!one.name.equalsIgnoreCase(name)) continue;
                for (int i = 0; i < one.columns.length; i++) {
                    Object[] row = {(long) i, one.columns[i] < 0 ? -2L : (long) one.columns[i], one.columns[i] < 0 ? null : table.columns.get(one.columns[i]).name, flag(one.down[i]), one.collations[i] == null ? "BINARY" : one.collations[i], 1L};
                    job.rows.add(more ? row : Arrays.copyOf(row, 3));
                }
                if (more) row((long) one.columns.length, -1L, null, 0L, "BINARY", 0L);
            }
        }
    }

    private void foreign(String name) {
        names("id", "seq", "table", "from", "to", "on_update", "on_delete", "match");
        Table table = name == null ? null : db.table(name);
        if (table == null) return;
        for (int i = table.foreign.size() - 1; i >= 0; i--) {
            Table.Foreign one = table.foreign.get(i);
            long id = table.foreign.size() - 1 - i;
            for (int j = 0; j < one.columns.length; j++) row(id, (long) j, one.parent, table.columns.get(one.columns[j]).name, one.names == null ? null : one.names.get(j), one.update, one.remove, "NONE");
        }
    }

    private void check(String name) {
        names("table", "rowid", "parent", "fkid");
        for (Table table : new ArrayList<>(db.tables.values())) {
            if (name != null && !name.equalsIgnoreCase(table.name)) continue;
            for (int k = 0; k < table.foreign.size(); k++) {
                Table.Foreign one = table.foreign.get(k);
                for (int i = 0; i < table.size; i++) {
                    boolean empty = false;
                    for (int column : one.columns) empty |= table.rows[i][column] == null;
                    if (!empty && (db.table(one.parent) == null || !db.hasParent(one, table.rows[i]))) row(table.name, table.ids[i], one.parent, (long) (table.foreign.size() - 1 - k));
                }
            }
        }
    }
}
