// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IntSummaryStatistics;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.PrimitiveIterator;
import java.util.Spliterator;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** The parts of `java.*` that libraries use: packing, paths, streams, objects as bytes. */
public class Library implements Runnable {
    private static StringBuilder out = new StringBuilder();

    private static void say(Object... parts) {
        for (Object part : parts) out.append(part).append(' ');
        out.append('\n');
    }

    private static byte[] words(int count) {
        StringBuilder text = new StringBuilder();
        int x = 7;
        for (int i = 0; i < count; i++) {
            x = x * 1103515245 + 12345;
            text.append("petrel,gliding,above,the,waves".split(",")[(x >>> 16) % 5]).append(' ');
        }
        return text.toString().getBytes();
    }

    private static void packing(File folder) throws Exception {
        byte[] data = words(20000);
        Deflater packs = new Deflater(9);
        packs.setInput(data);
        packs.finish();
        byte[] packed = new byte[data.length];
        int size = packs.deflate(packed);
        say(packs.finished(), size < data.length / 4, packs.getTotalIn(), packs.getAdler());
        Inflater opens = new Inflater();
        byte[] back = new byte[data.length];
        int at = 0;
        // In small pieces, as a stream brings them.
        for (int from = 0; from < size; from += 100) {
            opens.setInput(packed, from, Math.min(100, size - from));
            while (!opens.needsInput() && !opens.finished()) at += opens.inflate(back, at, Math.min(333, back.length - at));
        }
        say(opens.finished(), at, Arrays.equals(data, back), opens.getAdler(), opens.getRemaining());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
            zip.write(data);
        }
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            byte[] all = new byte[data.length + 10];
            int n, sum = 0;
            while ((n = in.read(all, sum, all.length - sum)) > 0) sum += n;
            say(sum, Arrays.equals(Arrays.copyOf(all, sum), data), in.read());
        }
        try {
            new Inflater().inflate(new byte[10]);
            Inflater wrong = new Inflater();
            wrong.setInput("this is not packed".getBytes());
            wrong.inflate(new byte[10]);
        } catch (Exception e) {
            say(e.getClass().getSimpleName());
        }
        File file = new File(folder, "all.zip");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("words.txt"));
            zip.write(data);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("folder/empty"));
            zip.closeEntry();
        }
        try (ZipFile zip = new ZipFile(file)) {
            CRC32 crc = new CRC32();
            crc.update(data);
            ZipEntry entry = zip.getEntry("words.txt");
            say(zip.size(), entry.getSize(), entry.getCrc() == crc.getValue(), entry.getCompressedSize() < 50000, zip.getEntry("nothing"));
            InputStream in = zip.getInputStream(entry);
            int sum = 0;
            for (int b; (b = in.read()) >= 0; ) sum += b;
            say(sum);
            say(zip.stream().map(ZipEntry::getName).collect(Collectors.joining(",")));
        }
    }

    private static void paths(File folder) throws Exception {
        for (String text : new String[] {"/a/b/../c/./d.txt", "a/b", "", "/", "../x", "a//b/"}) {
            Path path = Paths.get(text);
            say("[" + path + "]", path.getNameCount(), path.getFileName(), path.getParent(), "[" + path.normalize() + "]", path.isAbsolute(), path.getRoot());
        }
        Path a = Paths.get("/a/b/c"), b = Paths.get("/a/x");
        say(a.relativize(b), b.relativize(a), a.relativize(a).toString().isEmpty(), a.startsWith("/a/b"), a.startsWith("/a/bb"), a.endsWith("b/c"), a.resolve("d"), a.resolve("/d"), a.resolveSibling("z"), a.subpath(1, 3), a.compareTo(b) < 0);
        for (Path part : a) say(part);
        Path root = folder.toPath().resolve("tree");
        Files.createDirectories(root.resolve("one/two"));
        Files.write(root.resolve("one/two/deep.txt"), Arrays.asList("first", "second"));
        Files.write(root.resolve("one/flat.md"), "flat".getBytes());
        Files.write(root.resolve("one/flat.md"), " more".getBytes(), StandardOpenOption.APPEND);
        say(new String(Files.readAllBytes(root.resolve("one/flat.md"))), Files.size(root.resolve("one/flat.md")), Files.readAllLines(root.resolve("one/two/deep.txt")));
        for (String wrong : new String[] {"delete", "make", "copy", "read"}) {
            try {
                switch (wrong) {
                    case "delete": Files.delete(root.resolve("one")); break;
                    case "make": Files.createDirectory(root.resolve("one")); break;
                    case "copy": Files.copy(root.resolve("one/flat.md"), root.resolve("one/two/deep.txt")); break;
                    default: Files.newInputStream(root.resolve("nothing"));
                }
            } catch (IOException e) {
                say(wrong, e.getClass().getSimpleName(), e.getMessage().startsWith(root.toString()));
            }
        }
        Files.copy(root.resolve("one/flat.md"), root.resolve("one/two/deep.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.move(root.resolve("one/flat.md"), root.resolve("moved.md"));
        try (Stream<Path> all = Files.walk(root)) {
            say(all.map(one -> root.relativize(one).toString()).sorted().collect(Collectors.toList()));
        }
        try (DirectoryStream<Path> some = Files.newDirectoryStream(root, "*.{md,txt}")) {
            for (Path one : some) say(one.getFileName());
        }
        StringBuilder order = new StringBuilder();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path file, BasicFileAttributes about) throws IOException {
                order.append(file.getFileName()).append(about.size());
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            public FileVisitResult postVisitDirectory(Path one, IOException why) throws IOException {
                order.append("<").append(one.getFileName());
                Files.delete(one);
                return FileVisitResult.CONTINUE;
            }
        });
        say(order.length(), Files.exists(root), Files.notExists(root));
    }

    private static void streams() {
        IntSummaryStatistics about = IntStream.of(4, 8, 15, 16, 23, 42).summaryStatistics();
        say(about, about.getAverage());
        PrimitiveIterator.OfInt all = IntStream.range(0, 4).iterator();
        int sum = 0;
        while (all.hasNext()) sum += all.nextInt();
        say(sum, IntStream.range(0, 3).flatMap(i -> IntStream.rangeClosed(0, i)).boxed().collect(Collectors.toList()));
        say(Stream.of("b", "a", "c").flatMapToInt(String::chars).sum());
        Spliterator<String> split = Arrays.asList("x", "y", "z").spliterator();
        split.tryAdvance(Library::say);
        say(StreamSupport.stream(split, false).collect(Collectors.joining("-")));
        Iterator<Integer> endless = Stream.iterate(1, i -> i * 3).iterator();
        for (int i = 0; i < 9; i++) endless.next();
        say(endless.next(), Stream.iterate(1, i -> i + 1).filter(i -> i % 7 == 0).limit(3).collect(Collectors.toList()));
        StringBuilder digits = IntStream.rangeClosed(1, 5).collect(StringBuilder::new, (text, i) -> text.append(i), StringBuilder::append);
        say(digits);
        say(Math.IEEEremainder(5, 3), Math.IEEEremainder(-7.5, 2), Math.nextAfter(1.0, 2), Math.nextAfter(1f, 0.0), "a\ud83d\ude00b".codePoints().count());
        say(new String(Character.toChars(0x1f600)).length(), Character.toChars('x')[0], new StringBuilder("ad").insert(1, "xbcx", 1, 3));
    }

    private static class Thing implements java.io.Serializable {
        private static final long serialVersionUID = 5;
        private final String name;
        private transient int secret = 9;
        private Thing next;
        private final int[] numbers = {3, 1, 2};

        Thing(String name) { this.name = name; }
    }

    private static void objects() throws Exception {
        Thing one = new Thing("one");
        one.next = new Thing("two");
        one.next.next = one;
        LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        map.put("thing", one);
        map.put("list", Arrays.asList(1, 2L, 3.5, 'c', null, "text"));
        map.put("tree", new TreeMap<>(Collections.singletonMap(5, "five")));
        map.put("same", one);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ObjectOutputStream to = new ObjectOutputStream(bytes);
        to.writeObject(map);
        to.writeInt(77);
        to.close();
        ObjectInputStream from = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        HashMap<?, ?> back = (HashMap<?, ?>) from.readObject();
        Thing thing = (Thing) back.get("thing");
        say(back.keySet(), thing.name, thing.next.name, thing.next.next == thing, thing.secret, Arrays.toString(thing.numbers), back.get("list"), back.get("tree"), back.get("same") == thing, from.readInt());
    }

    public void run() {
        try {
            File folder = Files.createTempDirectory("library").toFile();
            packing(folder);
            paths(folder);
            streams();
            objects();
            new File(folder, "all.zip").delete();
            folder.delete();
        } catch (Exception e) {
            say("failed:", e);
        }
    }

    public String toString() { return out.toString(); }

    public static void main(String[] words) {
        Library library = new Library();
        library.run();
        System.out.print(library);
    }
}
