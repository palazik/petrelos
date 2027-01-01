// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
import android.widget.*;
import java.util.ArrayList;

public class Todo extends Column {
    final ArrayList<String> tasks = new ArrayList<>();
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EditText input = new EditText(this);
        root.addView(input);
        button("Add", view -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            tasks.add(text);
            input.setText("");
            output.setText("Tasks " + tasks.size());
            button(text, item -> {
                if (tasks.remove(text)) {
                    ((Button)item).setText("Done " + text);
                    output.setText("Tasks " + tasks.size());
                }
            });
        });
    }
}
