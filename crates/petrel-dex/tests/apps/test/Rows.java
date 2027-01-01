// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.widget.*;
import java.util.*;

public class Rows extends android.app.Activity {
    protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        ListView list = new ListView(this);
        ArrayList<Integer> rows = new ArrayList<>();
        for (int i = 30; i > 0; i--) rows.add(i);
        Collections.sort(rows, (a, b) -> a - b);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows));
        list.setOnItemClickListener((parent, view, position, id) ->
            setTitle("Row " + rows.get(position)));
        setContentView(list);
    }
}
