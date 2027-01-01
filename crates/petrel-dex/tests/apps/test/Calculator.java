// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
import android.widget.*;

public class Calculator extends Column {
    int current, left;
    String op = "";
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        output.setText("0");
        for (String row : new String[]{"789+", "456-", "123*", "0C=/"}) {
            LinearLayout keys = new LinearLayout(this);
            root.addView(keys);
            for (int i = 0; i < row.length(); i++) {
                String key = row.substring(i, i + 1);
                Button b = new Button(this);
                b.setText(key);
                b.setOnClickListener(v -> press(key));
                keys.addView(b);
            }
        }
    }
    void press(String key) {
        if (key.equals("C")) {
            current = left = 0;
            op = "";
        } else if (key.equals("=")) {
            if (op.equals("+")) current += left;
            if (op.equals("-")) current = left - current;
            if (op.equals("*")) current *= left;
            if (op.equals("/") && current != 0) current = left / current;
            op = "";
        } else if ("+-*/".contains(key)) {
            left = current;
            current = 0;
            op = key;
        } else {
            current = current * 10 + Integer.parseInt(key);
        }
        output.setText(Integer.toString(current));
    }
}
