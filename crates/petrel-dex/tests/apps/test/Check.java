// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/** Uses a bit of everything from `java.*`. A real JDK runs the same code for the text to compare with. */
public class Check implements Runnable {
    enum Color {
        RED, GREEN { int x() { return 7; } }, BLUE;

        int x() { return ordinal(); }
    }

    private final StringBuilder out = new StringBuilder();

    public static void main(String[] args) {
        Check check = new Check();
        check.run();
        System.out.print(check);
    }

    private void say(Object what) { out.append(what).append('\n'); }
    public String toString() { return out.toString(); }
    private static int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }

    public void run() {
        try {
            numbers();
            lists();
            texts();
            dates();
            threads();
            others();
        } catch (Exception e) {
            say("failed: " + e);
        }
    }

    private void numbers() {
        say(fib(20));
        say(1.0f / 3 + " " + 1e10 + " " + 100.0 + " " + 1e-5 + " " + (long) 1e18 + " " + 5 % -3 + " " + (-5 >> 1) + " " + (-5 >>> 28));
        say((int) Double.NaN + " " + (int) 1e20 + " " + (byte) 200 + " " + (char) 66 + " " + Long.MIN_VALUE / -1 + " " + -7.5 % 2);
        say(Integer.toBinaryString(42) + " " + Integer.toHexString(-1) + " " + Long.parseLong("-123456789012") + " " + Integer.parseInt("zz", 36));
        say(Integer.reverse(1) + " " + Long.bitCount(255L) + " " + Integer.highestOneBit(100) + " " + Integer.numberOfTrailingZeros(8));
        say(Math.round(-2.5) + " " + Math.round(2.5f) + " " + Math.floorMod(-7, 3) + " " + Math.sqrt(2) + " " + Math.atan2(1, 2) + " " + Math.pow(2, 0.5));
        say(new BigInteger("123456789012345678901234567890").pow(3).divide(new BigInteger("987654321987654321")));
        say(new BigInteger("65537").modPow(new BigInteger("12345678901234567890"), new BigInteger("1000000007")));
        say(new BigDecimal("10").divide(new BigDecimal("3"), new MathContext(20)) + " " + new BigDecimal("1.10").add(new BigDecimal("2.205")));
        say(new Random(42).nextInt(100) + " " + Math.round(new Random(42).nextGaussian() * 1e12) + " " + new Random(7).nextLong());
    }

    private void lists() {
        List<String> a = new ArrayList<>(Arrays.asList("pear", "apple", "fig", "plum"));
        Collections.sort(a);
        say(a + " " + Collections.binarySearch(a, "fig") + " " + a.subList(1, 3));
        Collections.sort(a, Comparator.comparing(String::length).thenComparing(Comparator.reverseOrder()));
        say(a);
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < 100; i++) m.put("k" + i, i * i);
        say(m.get("k12") + " " + m.size() + " " + m.hashCode() + " " + new TreeMap<>(m).headMap("k11"));
        Map<String, Integer> kept = new LinkedHashMap<>();
        for (String word : "a b a c b a".split(" ")) kept.merge(word, 1, Integer::sum);
        say(kept);
        PriorityQueue<Integer> queue = new PriorityQueue<>(Arrays.asList(5, 1, 4, 2, 3));
        say(queue.poll() + " " + queue.poll() + " " + new ArrayDeque<>(a).peekLast());
        int[] numbers = {5, 3, 9, 1};
        Arrays.sort(numbers);
        say(Arrays.toString(numbers) + Arrays.hashCode(numbers) + EnumSet.complementOf(EnumSet.of(Color.RED)));
        say(a.stream().map(String::length).filter(n -> n > 3).collect(Collectors.toList()));
        try {
            for (String one : a) a.remove(one);
        } catch (ConcurrentModificationException e) {
            say("changed while it was read");
        }
    }

    private void texts() {
        say(String.format("%05d|%-6s|%.3f|%,d|%x|%08.2f|%e|%b|%c", 42, "ab", 3.14159, 1234567, 255, -3.14159, 12345.678, true, 'x'));
        say("a1b22c333".replaceAll("([a-z])(\\d+)", "$2$1") + Arrays.asList("x, y,z".split(",\\s*")));
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\w+)@(\\w+)\\.com").matcher("to ann@site.com, bob@work.com");
        while (matcher.find()) say(matcher.group(1) + " at " + matcher.group(2) + " " + matcher.start());
        say(new DecimalFormat("#,##0.00").format(-1234567.891) + " " + new DecimalFormat("0.###E0").format(12345));
        say("Straße".toUpperCase(Locale.ROOT) + " " + "  x ".trim() + "|" + "abc".compareTo("abd") + " " + "hello".hashCode() + " " + "a,b,,".split(",").length);
        say(new StringBuilder("hello").reverse().insert(2, 42).deleteCharAt(0) + " " + String.join("-", "a", "b"));
    }

    private void dates() throws Exception {
        say(new SimpleDateFormat("yyyy-MM-dd EEE HH:mm:ss.SSS Z").format(new Date(1_700_000_000_123L)));
        say(new SimpleDateFormat("dd.MM.yyyy").parse("24.12.2026").getTime());
        Calendar c = new GregorianCalendar(2024, 1, 29);
        c.add(Calendar.YEAR, 1);
        say(c.getTime() + " " + c.get(Calendar.WEEK_OF_YEAR) + " " + c.get(Calendar.DAY_OF_YEAR));
    }

    private void threads() throws Exception {
        int[] sum = {0};
        Thread[] all = new Thread[4];
        for (int k = 0; k < all.length; k++) {
            all[k] = new Thread(() -> {
                for (int i = 0; i < 1000; i++) synchronized (sum) { sum[0] += i; }
            });
            all[k].start();
        }
        for (Thread one : all) one.join();
        say(sum[0]);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int n = i;
            results.add(pool.submit(() -> fib(n + 10)));
        }
        int whole = 0;
        for (Future<Integer> one : results) whole += one.get();
        pool.shutdown();
        say(whole + " " + pool.awaitTermination(1, TimeUnit.SECONDS));
    }

    private void others() throws Exception {
        say(Color.GREEN.x() + " " + Color.valueOf("BLUE") + Arrays.toString(Color.values()));
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest("abc".getBytes("UTF-8"));
        say(new BigInteger(1, digest).toString(16));
        Class<?> list = Class.forName("java.util.ArrayList");
        say(list.getMethod("size").invoke(new ArrayList<>(Arrays.asList(1, 2))) + " " + list.getSimpleName());
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update("petrel".getBytes("UTF-8"));
        say(crc.getValue());
        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(
            new java.io.ByteArrayInputStream("hällo\nwörld €".getBytes("UTF-8")), "UTF-8"));
        say(in.readLine() + "/" + in.readLine() + "/" + in.readLine());
        int[] two = new int[2];
        try {
            two[2] = 1;
        } catch (ArrayIndexOutOfBoundsException e) {
            say("outside");
        } finally {
            say("at last");
        }
    }
}
