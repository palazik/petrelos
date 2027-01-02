// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class LineNumberReader extends BufferedReader {
    private int line;

    public LineNumberReader(Reader in) {
        super(in);
    }

    public int getLineNumber() { return line; }

    public String readLine() throws IOException {
        String text = super.readLine();
        if (text != null) line++;
        return text;
    }
    public void setLineNumber(int line) { this.line = line; }
}
