// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.nio.file.Files;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.stream.*;

/** Buffers, channels, files and streams. */
public class Bytes implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(Object what) { out.append(what).append('\n'); }

    private interface Step { Object get() throws Exception; }

    private void step(Step what) {
        try {
            say(what.get());
        } catch (Exception e) {
            say(e.getClass().getName() + ": " + String.valueOf(e.getMessage()).replaceAll("/\\S*/", "/"));
        }
    }

    public void run() {
        step(() -> { ByteBuffer b = ByteBuffer.allocate(16).putInt(1).putShort((short) 2).put((byte) 3).flip(); return b + " " + b.slice(4, 3).get(1) + " " + b.getInt() + " " + b.remaining() + " " + b.mark().get() + b.get() + b.reset().getShort(); });
        step(() -> { ByteBuffer b = ByteBuffer.wrap(new byte[8]).order(ByteOrder.LITTLE_ENDIAN); b.asIntBuffer().put(new int[] {1, 2}); return Arrays.toString(b.array()) + " " + b.getLong() + " " + b.asIntBuffer(); });
        step(() -> { ByteBuffer b = ByteBuffer.allocate(6); b.put(2, new byte[] {7, 8, 9}, 1, 2); byte[] some = new byte[3]; b.get(1, some); return Arrays.toString(b.array()) + Arrays.toString(some) + b.position(); });
        step(() -> ByteBuffer.allocate(2).getInt());
        step(() -> ByteBuffer.allocate(2).putInt(1));
        step(() -> ByteBuffer.allocate(2).asReadOnlyBuffer().put((byte) 1));
        step(() -> ByteBuffer.allocate(2).slice(1, 2));
        step(() -> ByteBuffer.wrap("abcd".getBytes()).mismatch(ByteBuffer.wrap("abxd".getBytes())) + " " + CharBuffer.wrap("ab").equals(CharBuffer.wrap("ab")) + " " + IntBuffer.wrap(new int[] {1, 2}).hashCode() + " " + FloatBuffer.wrap(new float[] {1, 2}).compareTo(FloatBuffer.wrap(new float[] {1, 3})) + " " + CharBuffer.wrap("hello", 1, 4));
        step(() -> { LongBuffer b = LongBuffer.allocate(4); b.put(5).put(6).flip(); return b.get(1) + " " + b + " " + b.duplicate().position(1).slice().remaining() + " " + b.compact(); });

        step(() -> {
            File folder = File.createTempFile("petrel", "");
            folder.delete();
            Path root = Files.createDirectory(folder.toPath());
            Path one = Files.write(root.resolve("one.txt"), Arrays.asList("first", "second"));
            try (FileChannel c = FileChannel.open(one, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
                say(c.size() + " " + c.position());
                c.position(c.size()).write(ByteBuffer.wrap("third\n".getBytes()));
                ByteBuffer[] parts = {ByteBuffer.allocate(5), ByteBuffer.allocate(3)};
                say(c.position(0).read(parts) + " " + new String(parts[0].array()) + " " + parts[1].flip() + " " + c.truncate(8).size() + " " + c.position());
            }
            say(Files.readAllLines(one) + " " + Files.readString(one).length());
            try (SeekableByteChannel c = Files.newByteChannel(one, StandardOpenOption.APPEND)) { c.write(ByteBuffer.wrap("more".getBytes())); }
            say(Files.lines(one).collect(Collectors.toList()));
            step(() -> Files.newByteChannel(one, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE));
            step(() -> Files.newByteChannel(root.resolve("none")));
            step(() -> FileChannel.open(one).write(ByteBuffer.allocate(1)));
            step(() -> { FileChannel c = FileChannel.open(one); c.close(); return c.read(ByteBuffer.allocate(1)); });
            Files.createDirectories(root.resolve("a/b"));
            Files.writeString(root.resolve("a/two.md"), "two");
            Files.copy(one, root.resolve("a/b/three.txt"));
            step(() -> Files.copy(one, root.resolve("a/b/three.txt")));
            step(() -> { Files.delete(root.resolve("a")); return "deleted"; });
            say(Files.walk(root).map(p -> root.relativize(p).toString()).sorted().collect(Collectors.toList()));
            say(Files.find(root, 9, (p, a) -> a.isRegularFile() && p.toString().endsWith(".txt")).map(p -> p.getFileName().toString()).sorted().collect(Collectors.toList()));
            List<String> some = new ArrayList<>();
            try (DirectoryStream<Path> all = Files.newDirectoryStream(root, "*.{txt,md}")) { for (Path p : all) some.add(p.getFileName().toString()); }
            say(some + " " + Files.mismatch(one, root.resolve("a/b/three.txt")) + " " + Files.mismatch(one, root.resolve("a/two.md")));
            say(Files.getAttribute(one, "size") + " " + Files.readAttributes(one, "size,isDirectory").get("isDirectory") + " " + Files.getPosixFilePermissions(one).contains(PosixFilePermission.OWNER_READ));
            Files.setLastModifiedTime(one, FileTime.fromMillis(1234567890123L));
            say(Files.getLastModifiedTime(one) + " " + FileTime.fromMillis(1000).toInstant());
            try (Stream<Path> all = Files.walk(root)) { for (Path p : all.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.delete(p); }
            return Files.exists(root);
        });
        step(() -> { PathMatcher m = FileSystems.getDefault().getPathMatcher("glob:**/*.{java,class}"); return m.matches(Paths.get("a/b/C.java")) + " " + m.matches(Paths.get("C.java")) + " " + m.matches(Paths.get("a/C.txt")) + " " + FileSystems.getDefault().getPathMatcher("glob:[a-c]?[!x]").matches(Paths.get("bzy")); });
        step(() -> { Path p = Paths.get("/a/./b/../c.txt"); return p.normalize() + " " + p.getNameCount() + " " + p.subpath(1, 3) + " " + p.getRoot() + " " + Paths.get("/a/b").relativize(Paths.get("/a/c/d")) + " " + Paths.get("x").resolveSibling("y") + " " + p.startsWith("/a") + " " + Paths.get("a/b").compareTo(Paths.get("a/c")); });
        step(() -> PosixFilePermissions.toString(PosixFilePermissions.fromString("rwxr-x--x")) + " " + PosixFilePermissions.fromString("r--------"));

        step(() -> { PipedInputStream in = new PipedInputStream(4); PipedOutputStream to = new PipedOutputStream(in); Thread t = new Thread(() -> { try { to.write("through a pipe".getBytes()); to.close(); } catch (IOException e) { say(e); } }); t.start(); String all = new String(in.readAllBytes()); t.join(); return all; });
        step(() -> { InputStream in = new SequenceInputStream(new ByteArrayInputStream("ab".getBytes()), new ByteArrayInputStream("cd".getBytes())); return new String(in.readNBytes(3)) + in.read() + in.read(); });
        step(() -> { PushbackInputStream in = new PushbackInputStream(new ByteArrayInputStream("xy".getBytes()), 2); int c = in.read(); in.unread(c); in.unread('w'); return new String(in.readAllBytes()); });
        step(() -> { ByteArrayOutputStream to = new ByteArrayOutputStream(); DataOutputStream d = new DataOutputStream(to); d.writeUTF("hé"); d.writeLong(-2); d.writeDouble(1.5); d.writeChars("z"); DataInputStream i = new DataInputStream(new ByteArrayInputStream(to.toByteArray())); return d.size() + i.readUTF() + i.readLong() + i.readDouble() + i.readChar() + i.available(); });
        step(() -> new DataInputStream(new ByteArrayInputStream(new byte[2])).readInt());
        step(() -> { LineNumberReader r = new LineNumberReader(new StringReader("a\nb\r\nc")); String all = ""; for (String l; (l = r.readLine()) != null;) all += l + r.getLineNumber(); return all; });
        step(() -> { StreamTokenizer t = new StreamTokenizer(new StringReader("x = 3.5 'hi' // no\n+")); StringBuilder all = new StringBuilder(); while (t.nextToken() != StreamTokenizer.TT_EOF) all.append(t.ttype).append(t.sval).append(t.nval).append(' '); return all; });
        step(() -> { ByteArrayOutputStream to = new ByteArrayOutputStream(); ObjectOutputStream o = new ObjectOutputStream(to); o.writeObject(new ArrayList<>(Arrays.asList("a", 1, null, 2.5))); o.writeObject(new TreeMap<>(Map.of("k", new int[] {1, 2}))); o.close(); ObjectInputStream i = new ObjectInputStream(new ByteArrayInputStream(to.toByteArray())); Object a = i.readObject(); return a + " " + ((int[]) ((Map<?, ?>) i.readObject()).get("k"))[1]; });
        step(() -> { ByteArrayOutputStream to = new ByteArrayOutputStream(); java.util.zip.CheckedOutputStream c = new java.util.zip.CheckedOutputStream(to, new java.util.zip.CRC32()); c.write("petrel".getBytes()); java.util.zip.Adler32 a = new java.util.zip.Adler32(); a.update("petrel".getBytes()); return c.getChecksum().getValue() + " " + a.getValue(); });

        step(() -> StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(new byte[] {'a', (byte) 0xff})));
        step(() -> StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPLACE).decode(ByteBuffer.wrap(new byte[] {'a', (byte) 0xff})));
        step(() -> StandardCharsets.US_ASCII.newEncoder().encode(CharBuffer.wrap("é")));
        step(() -> StandardCharsets.US_ASCII.newEncoder().onUnmappableCharacter(CodingErrorAction.REPLACE).encode(CharBuffer.wrap("é")).get(0));
        step(() -> StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap("é")).remaining() + " " + Charset.forName("latin1") + " " + StandardCharsets.ISO_8859_1.newEncoder().canEncode('é') + " " + Charset.isSupported("nope"));
        step(() -> Charset.forName("no such"));
        step(() -> Charset.forName("nope"));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Bytes all = new Bytes();
        all.run();
        System.out.print(all);
    }
}
