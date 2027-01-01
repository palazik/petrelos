// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.Selection;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.GridView;

/** Several letters to choose one from. */
public class CharacterPickerDialog extends Dialog implements AdapterView.OnItemClickListener, View.OnClickListener {
    private final Editable text;
    private final String options;
    private final boolean insert;

    public CharacterPickerDialog(Context context, View view, Editable text, String options, boolean insert) {
        super(context);
        this.text = text;
        this.options = options;
        this.insert = insert;
    }

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        GridView grid = new GridView(getContext());
        grid.setNumColumns(4);
        String[] all = new String[options.length()];
        for (int i = 0; i < all.length; i++) all[i] = options.substring(i, i + 1);
        grid.setAdapter(new ArrayAdapter<String>(getContext(), android.R.layout.simple_list_item_1, all));
        grid.setOnItemClickListener(this);
        setContentView(grid);
    }

    public void onItemClick(AdapterView parent, View view, int position, long id) {
        String one = options.substring(position, position + 1);
        int at = Selection.getSelectionEnd(text);
        if (insert || at == 0) text.insert(Math.max(0, at), one);
        else text.replace(at - 1, at, one);
        dismiss();
    }

    public void onClick(View view) { dismiss(); }
}
