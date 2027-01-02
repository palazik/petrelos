// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Apps cannot start programs here: this one always says that there is none. */
public final class ProcessBuilder {
    public abstract static class Redirect {
        public enum Type { PIPE, INHERIT, READ, WRITE, APPEND }
        private final Type type;
        private final File file;
        private Redirect(Type type, File file) { this.type = type; this.file = file; }
        private static Redirect of(Type type, File file) { return new Redirect(type, file) {}; }
        public static final Redirect PIPE = of(Type.PIPE, null);
        public static final Redirect INHERIT = of(Type.INHERIT, null);
        public static final Redirect DISCARD = of(Type.WRITE, new File("/dev/null"));
        public static Redirect from(File file) { return of(Type.READ, file); }
        public static Redirect to(File file) { return of(Type.WRITE, file); }
        public static Redirect appendTo(File file) { return of(Type.APPEND, file); }
        public Type type() { return type; }
        public File file() { return file; }
    }

    private List<String> command;
    private File folder;
    private final Map<String, String> environment = new HashMap<>(System.getenv());
    private boolean together;
    private Redirect in = Redirect.PIPE, out = Redirect.PIPE, error = Redirect.PIPE;

    public ProcessBuilder(List<String> command) { command(command); }
    public ProcessBuilder(String... command) { command(command); }
    public List<String> command() { return command; }
    public ProcessBuilder command(List<String> command) { if (command == null) throw new NullPointerException(); this.command = command; return this; }
    public ProcessBuilder command(String... command) { this.command = new ArrayList<>(Arrays.asList(command)); return this; }
    public Map<String, String> environment() { return environment; }
    public File directory() { return folder; }
    public ProcessBuilder directory(File folder) { this.folder = folder; return this; }
    public boolean redirectErrorStream() { return together; }
    public ProcessBuilder redirectErrorStream(boolean on) { together = on; return this; }
    public ProcessBuilder redirectInput(Redirect to) { in = to; return this; }
    public ProcessBuilder redirectOutput(Redirect to) { out = to; return this; }
    public ProcessBuilder redirectError(Redirect to) { error = to; return this; }
    public ProcessBuilder redirectInput(File file) { return redirectInput(Redirect.from(file)); }
    public ProcessBuilder redirectOutput(File file) { return redirectOutput(Redirect.to(file)); }
    public ProcessBuilder redirectError(File file) { return redirectError(Redirect.to(file)); }
    public Redirect redirectInput() { return in; }
    public Redirect redirectOutput() { return out; }
    public Redirect redirectError() { return error; }
    public ProcessBuilder inheritIO() { in = out = error = Redirect.INHERIT; return this; }
    public Process start() throws IOException { return Runtime.getRuntime().exec(command.toArray(new String[0]), null, folder); }
}
