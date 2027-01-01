// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.os.Bundle;
import java.io.*;

public class Files extends Column {
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String name = "test.data";
        try {
            FileInputStream input = openFileInput(name);
            output.setText("Read " + input.read());
            input.close();
        } catch (FileNotFoundException e) {
            output.setText("Empty");
        } catch (IOException e) {
            output.setText("Failed");
        }
        button("Write", view -> {
            try {
                FileOutputStream out = openFileOutput(name, 0);
                out.write(42);
                out.close();
            } catch (IOException e) {
                output.setText("Failed");
            }
        });
    }
}
