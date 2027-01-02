// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UnsupportedEncodingException;
import java.io.Writer;

public class StreamHandler extends Handler {
    private OutputStream out;
    private Writer writer;
    private boolean begun;

    public StreamHandler() {
        setLevel(Level.INFO);
        setFormatter(new SimpleFormatter());
    }

    public StreamHandler(OutputStream out, Formatter formatter) {
        setLevel(Level.INFO);
        setFormatter(formatter);
        setOutputStream(out);
    }

    protected synchronized void setOutputStream(OutputStream out) {
        if (out == null) throw new NullPointerException();
        end();
        this.out = out;
        begun = false;
        try {
            writer = getEncoding() == null ? new OutputStreamWriter(out) : new OutputStreamWriter(out, getEncoding());
        } catch (UnsupportedEncodingException e) {
            throw new Error("Unexpected exception " + e);
        }
    }

    public synchronized void setEncoding(String name) throws UnsupportedEncodingException {
        super.setEncoding(name);
        if (out == null) return;
        flush();
        writer = name == null ? new OutputStreamWriter(out) : new OutputStreamWriter(out, name);
    }

    public synchronized void publish(LogRecord record) {
        if (!isLoggable(record)) return;
        String text;
        try {
            text = getFormatter().format(record);
        } catch (Exception e) {
            reportError(null, e, ErrorManager.FORMAT_FAILURE);
            return;
        }
        try {
            if (!begun) writer.write(getFormatter().getHead(this));
            begun = true;
            writer.write(text);
        } catch (Exception e) {
            reportError(null, e, ErrorManager.WRITE_FAILURE);
        }
    }

    public boolean isLoggable(LogRecord record) { return writer != null && super.isLoggable(record); }

    public synchronized void flush() {
        if (writer == null) return;
        try {
            writer.flush();
        } catch (IOException e) {
            reportError(null, e, ErrorManager.FLUSH_FAILURE);
        }
    }

    private void end() {
        if (writer == null) return;
        try {
            if (!begun) writer.write(getFormatter().getHead(this));
            begun = true;
            writer.write(getFormatter().getTail(this));
            writer.flush();
            writer.close();
        } catch (IOException e) {
            reportError(null, e, ErrorManager.CLOSE_FAILURE);
        }
        writer = null;
        out = null;
    }

    public synchronized void close() throws SecurityException { end(); }
}
