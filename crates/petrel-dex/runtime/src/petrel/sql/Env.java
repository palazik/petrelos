// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

/** The rows that an expression sees while it is worked out. */
final class Env {
    final Env above;
    final Database db;
    final Object[] binds;
    Object[][] rows;
    long[] ids;
    Object[] sums;
    /** What a part keeps from one row to the next, such as the answer of an inner select. */
    java.util.IdentityHashMap<Object, Object> kept;

    Env(Env above, Database db, Object[] binds, int sources) {
        this.above = above;
        this.db = db;
        this.binds = binds;
        rows = new Object[sources][];
        ids = new long[sources];
    }
}
