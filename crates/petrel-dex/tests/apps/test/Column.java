// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

abstract class Column extends Activity {
    LinearLayout root;
    TextView output;
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        output = new TextView(this);
        root.addView(output);
        setContentView(root);
    }
    void button(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(click);
        root.addView(b);
    }
}
