// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.Cursor;

public interface FilterQueryProvider {
    Cursor runQuery(CharSequence constraint);
}
