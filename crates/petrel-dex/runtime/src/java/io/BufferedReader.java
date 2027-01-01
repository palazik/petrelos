// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class BufferedReader extends Reader {
    private Reader in;
    private char[] part;
    private int at, end;
    private int mark = -1;
    private boolean skipNewline;

    public BufferedReader(Reader in) {
        this(in, 8192);
    }

    public BufferedReader(Reader in, int size) {
        if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0");
        this.in = java.util.Objects.requireNonNull(in);
        part = new char[size];
    }

    private boolean fill() throws IOException {
        if (in == null) throw new IOException("Stream closed");
        if (at < end) return true;
        if (mark >= 0) {
            // From the mark on everything is kept.
            System.arraycopy(part, mark, part, 0, end - mark);
            at = end -= mark;
            mark = 0;
            if (end == part.length) part = java.util.Arrays.copyOf(part, part.length * 2);
        } else {
            at = end = 0;
        }
        int n = in.read(part, end, part.length - end);
        if (n > 0) end += n;
        return n > 0;
    }

    private void skipNewline() throws IOException {
        if (skipNewline && fill() && part[at] == '\n') at++;
        skipNewline = false;
    }

    public int read() throws IOException {
        skipNewline();
        return fill() ? part[at++] : -1;
    }

    public int read(char[] out, int start, int count) throws IOException {
        petrel.Files.check(out.length, start, count);
        skipNewline();
        if (count == 0) return 0;
        if (!fill()) return -1;
        int n = Math.min(count, end - at);
        System.arraycopy(part, at, out, start, n);
        at += n;
        return n;
    }

    public String readLine() throws IOException {
        skipNewline();
        StringBuilder line = null;
        while (fill()) {
            int i = at;
            while (i < end && part[i] != '\n' && part[i] != '\r') i++;
            String piece = new String(part, at, i - at);
            at = i;
            if (i < end) {
                skipNewline = part[at++] == '\r';
                return line == null ? piece : line.append(piece).toString();
            }
            if (line == null) line = new StringBuilder();
            line.append(piece);
        }
        return line == null ? null : line.toString();
    }

    public java.util.stream.Stream<String> lines() {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        try {
            for (String line; (line = readLine()) != null; ) all.add(line);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return all.stream();
    }

    public boolean ready() throws IOException { return at < end || in.ready(); }
    public boolean markSupported() { return true; }

    public void mark(int limit) throws IOException {
        skipNewline();
        mark = at;
    }

    public void reset() throws IOException {
        if (mark < 0) throw new IOException("Stream not marked");
        at = mark;
    }

    public void close() throws IOException {
        if (in != null) in.close();
        in = null;
    }
}
