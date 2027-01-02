// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

/** Collections of every kind, seen from both ends, and the small things next to them. */
public class Heaps implements Runnable {
    private static final StringBuilder out = new StringBuilder();

    private static void say(Object what) { out.append(what).append('\n'); }

    private static void step(String what, Callable<?> act) {
        try {
            say(what + ": " + act.call());
        } catch (Throwable e) {
            // Every machine has its own words for these three.
            say(what + ": " + (e instanceof NullPointerException || e instanceof ClassCastException && e.getMessage().startsWith("class") || e instanceof ClassCastException && e.getMessage().startsWith("java.lang") || e instanceof ArrayIndexOutOfBoundsException ? e.getClass() : e));
        }
    }

    private interface Act { void run() throws Exception; }
    private static void act(String what, Act act) { step(what, () -> { act.run(); return "done"; }); }
    private static List<Integer> some() { return new ArrayList<>(Arrays.asList(3, 1, 2)); }

    @SuppressWarnings({"unchecked", "rawtypes"}) private static void both(String name, SequencedCollection<Integer> all) {
        step(name, () -> all + " " + all.reversed() + " " + all.getFirst() + all.getLast() + " " + all.reversed().getFirst() + all.reversed().getLast());
        act(name + " add first", () -> all.addFirst(7));
        act(name + " add last", () -> all.addLast(8));
        act(name + " turned add first", () -> all.reversed().addFirst(9));
        act(name + " turned add", () -> all.reversed().add(6));
        step(name + " now", () -> all + " " + all.reversed() + all.reversed().size() + all.reversed().contains(7) + " " + all.reversed().reversed());
        step(name + " remove", () -> all.removeFirst() + " " + all.removeLast() + " " + all.reversed().removeFirst() + " " + all.reversed().remove(1) + " " + all);
        step(name + " walk", () -> {
            Iterator<Integer> it = all.reversed().iterator();
            it.next();
            it.remove();
            return all + " " + Arrays.toString(all.reversed().toArray()) + all.reversed().equals(all) + all.reversed().stream().count();
        });
        act(name + " clear", () -> all.reversed().clear());
        step(name + " first of none", () -> all.getFirst());
        step(name + " last of none", () -> all.getLast());
        step(name + " no first", () -> all.removeFirst());
        step(name + " no last", () -> all.removeLast());
    }

    private static void maps(String name, SequencedMap<Integer, String> all) {
        for (int i = 1; i < 5; i++) all.put(i, "v" + i);
        step(name, () -> all + " " + all.reversed() + all.firstEntry() + all.lastEntry() + all.sequencedKeySet().reversed() + all.sequencedValues().reversed() + all.sequencedEntrySet().reversed() + all.sequencedKeySet().getLast());
        step(name + " put first", () -> all.putFirst(3, "x") + " " + all + all.putLast(1, "y") + all + all.reversed().putFirst(9, "z") + all + all.reversed().put(10, "w") + all);
        step(name + " poll", () -> all.pollFirstEntry() + " " + all.pollLastEntry() + " " + all.reversed().pollFirstEntry() + all + all.reversed().size() + all.reversed().get(1) + all.reversed().containsKey(77));
        step(name + " entry", () -> all.firstEntry().setValue("no"));
        act(name + " turned clear", () -> all.reversed().clear());
        step(name + " none", () -> all.firstEntry() + " " + all.pollLastEntry() + all.isEmpty());
    }

    private static String xml(Properties p) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        p.storeToXML(out, "a <b>");
        return out.toString("UTF-8");
    }

    @SuppressWarnings({"unchecked", "rawtypes", "deprecation"}) public void run() {
        both("ArrayList", new ArrayList<>(some()));
        both("LinkedList", new LinkedList<>(some()));
        both("ArrayDeque", new ArrayDeque<>(some()));
        both("LinkedHashSet", new LinkedHashSet<>(some()));
        both("TreeSet", new TreeSet<>(some()));
        both("fixed", Collections.unmodifiableSequencedCollection(new ArrayList<>(some())));
        both("fixed set", Collections.unmodifiableSequencedSet(new LinkedHashSet<>(some())));
        both("Vector", new Vector<>(some()));
        maps("LinkedHashMap", new LinkedHashMap<>());
        maps("TreeMap", new TreeMap<>());
        step("set from a map", () -> {
            SequencedSet<Integer> all = Collections.newSequencedSetFromMap(new LinkedHashMap<>());
            all.addAll(some());
            all.addFirst(2);
            return all + " " + all.reversed();
        });
        step("set from a full map", () -> Collections.newSetFromMap(new HashMap<>(Collections.singletonMap(1, true))));

        HashMap<String, Integer> order = new HashMap<>();
        for (int i = 0; i < 60; i++) order.put("key" + i * 7919 + "x", i);
        step("order", () -> order);
        HashMap<Object, Object> few = new HashMap<>(3);
        for (Object one : new Object[] {"Aa", "BB", 17, 1, 33, null, 65, 'c', 2.5, "zz"}) few.put(one, "v");
        step("order of few", () -> few.keySet());
        step("order of sets", () -> new HashSet<>(Arrays.asList("one", "two", "three", "four", "five", "six", "seven")) + " " + new HashSet<>(Arrays.asList(100, 50, 3, 16, 32, 48)));
        Hashtable<String, Integer> table = new Hashtable<>();
        for (int i = 0; i < 30; i++) table.put("k" + i * 31, i);
        step("Hashtable", () -> table + " " + Collections.list(table.keys()) + Collections.list(table.elements()) + table.clone().equals(table) + table.hashCode());
        step("Hashtable clone", () -> table.clone());
        step("Hashtable null", () -> table.put("a", null));
        step("Hashtable null key", () -> table.get(null));
        step("Hashtable walk", () -> { for (String key : table.keySet()) table.remove(key); return table; });
        step("bad load", () -> new HashMap<>(1, -1f));
        step("bad size", () -> new HashMap<>(-1));
        step("bad table", () -> new Hashtable<>(-1));
        step("new ones", () -> HashMap.newHashMap(5) + "" + HashSet.newHashSet(5) + LinkedHashMap.newLinkedHashMap(5) + LinkedHashSet.newLinkedHashSet(5) + WeakHashMap.newWeakHashMap(5));
        step("bad new one", () -> HashMap.newHashMap(-1));
        step("entry copy", () -> Map.Entry.copyOf(new AbstractMap.SimpleEntry<>("a", 1)));
        step("entry copy of null", () -> Map.Entry.copyOf(new AbstractMap.SimpleEntry<>("a", null)));

        EnumMap<TimeUnit, Integer> enums = new EnumMap<>(TimeUnit.class);
        step("EnumMap", () -> enums.put(TimeUnit.DAYS, 1) + " " + enums.put(TimeUnit.SECONDS, null) + enums.put(TimeUnit.DAYS, 2) + enums + enums.size() + enums.containsKey(TimeUnit.SECONDS) + enums.containsKey("x") + enums.containsValue(null) + enums.get(null) + enums.remove(TimeUnit.DAYS) + enums.equals(Collections.singletonMap(TimeUnit.SECONDS, null)) + enums.clone());
        step("EnumMap null", () -> enums.put(null, 1));
        step("EnumMap wrong", () -> ((Map) enums).put(Thread.State.NEW, 1));
        step("EnumMap of none", () -> new EnumMap<TimeUnit, Integer>(new HashMap<>()));
        EnumSet<TimeUnit> set = EnumSet.of(TimeUnit.DAYS, TimeUnit.SECONDS, TimeUnit.HOURS, TimeUnit.NANOSECONDS, TimeUnit.MINUTES);
        step("EnumSet", () -> set + " " + EnumSet.complementOf(set) + EnumSet.allOf(TimeUnit.class) + EnumSet.range(TimeUnit.SECONDS, TimeUnit.DAYS) + set.contains(null) + set.remove("a") + set.containsAll(EnumSet.noneOf(Thread.State.class)) + EnumSet.copyOf(Arrays.asList(TimeUnit.DAYS, TimeUnit.DAYS)) + set.equals(EnumSet.copyOf(set)));
        step("EnumSet null", () -> set.add(null));
        step("EnumSet wrong", () -> ((Set) set).add(Thread.State.NEW));
        step("EnumSet of none", () -> EnumSet.copyOf(new ArrayList<TimeUnit>()));
        step("EnumSet range", () -> EnumSet.range(TimeUnit.DAYS, TimeUnit.SECONDS));
        step("EnumSet walk", () -> { Iterator<TimeUnit> it = set.iterator(); it.next(); it.remove(); return set + " " + it.next(); });

        Vector<Integer> v = new Vector<>(3, 2);
        step("Vector sizes", () -> { StringBuilder out = new StringBuilder(); for (int i = 0; i < 9; i++) { v.add(i); out.append(v.capacity()).append(' '); } v.trimToSize(); return out.append(v.capacity()); });
        step("Vector more", () -> v.indexOf(3, 4) + " " + v.indexOf(5, 2) + v.lastIndexOf(2, 8) + v.firstElement() + v.lastElement() + v.elementAt(4) + v.removeElement(4) + v + Collections.list(v.elements()));
        for (int i : new int[] {-1, 99}) {
            step("Vector get " + i, () -> v.get(i));
            step("Vector elementAt " + i, () -> v.elementAt(i));
            step("Vector remove " + i, () -> v.remove(i));
            act("Vector insert " + i, () -> v.insertElementAt(1, i));
            act("Vector removeElementAt " + i, () -> v.removeElementAt(i));
            step("Vector set " + i, () -> v.set(i, 1));
        }
        step("Vector size", () -> { v.setSize(3); v.setSize(5); return v + " " + v.size(); });
        step("Vector none", () -> new Vector<>().firstElement());
        step("Vector bad", () -> new Vector<>(-1));

        List checked = Collections.checkedList(new ArrayList<>(some()), Integer.class);
        step("checked", () -> checked + " " + checked.add(5) + checked.set(0, 9) + checked + (checked instanceof RandomAccess));
        step("checked wrong", () -> checked.add("x"));
        step("checked wrong all", () -> checked.addAll(Arrays.asList(1, "x")));
        act("checked change", () -> checked.replaceAll(x -> "y"));
        Map checkedMap = Collections.checkedMap(new HashMap<String, Integer>(), String.class, Integer.class);
        step("checked map", () -> checkedMap.put("a", 1) + " " + checkedMap);
        step("checked key", () -> checkedMap.put(1, 1));
        step("checked value", () -> checkedMap.put("b", "c"));
        step("checked entry", () -> ((Map.Entry) checkedMap.entrySet().iterator().next()).setValue("no"));
        step("checked sets", () -> ((Set) Collections.checkedNavigableSet(new TreeSet<>(some()), Integer.class).descendingSet()).add("x"));
        step("checked queue", () -> ((Queue) Collections.checkedQueue(new ArrayDeque<>(some()), Integer.class)).offer("x"));

        act("fixed add none", () -> Collections.unmodifiableList(some()).addAll(new ArrayList<>()));
        act("fixed remove if", () -> Collections.unmodifiableSet(new HashSet<>()).removeIf(x -> true));
        act("fixed put if", () -> Collections.unmodifiableMap(new HashMap<>(Collections.singletonMap(1, 2))).putIfAbsent(1, 3));
        act("fixed retain", () -> Collections.unmodifiableCollection(some()).retainAll(some()));
        act("fixed compute", () -> Collections.unmodifiableMap(new HashMap<>()).computeIfPresent(1, (a, b) -> b));
        step("copies", () -> Collections.nCopies(-1, 1));
        act("copy", () -> Collections.copy(new ArrayList<>(), some()));
        step("shuffle", () -> { List<Integer> l = new ArrayList<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8)); Collections.shuffle(l, new Random(5)); String one = l.toString(); Collections.shuffle(l, (java.util.random.RandomGenerator) new SplittableRandom(5)); return one + l; });

        int[] a = {1, 2, 3, 4}, b = {1, 2, 4};
        step("mismatch", () -> Arrays.mismatch(a, b) + " " + Arrays.mismatch(a, a) + Arrays.mismatch(a, 0, 2, b, 0, 3) + Arrays.mismatch(new double[] {0.0, Double.NaN}, new double[] {0.0, Double.NaN}) + Arrays.mismatch(new double[] {0.0}, new double[] {-0.0}) + Arrays.mismatch(new String[] {"a", null}, new String[] {"a", null, "b"}));
        step("compare", () -> Arrays.compare(a, b) + " " + Arrays.compare(b, a) + Arrays.compare((int[]) null, a) + Arrays.compare(a, null) + Arrays.compare(new byte[] {-1}, new byte[] {1}) + Arrays.compareUnsigned(new byte[] {-1}, new byte[] {1}) + Arrays.compare(new String[] {"a", null}, new String[] {"a", "b"}) + Arrays.compare(new boolean[] {true}, new boolean[] {false}) + Arrays.compare(new char[] {'a'}, new char[] {'c'}) + Arrays.compare(new String[] {"b"}, new String[] {"a"}, Comparator.reverseOrder()));
        step("equals", () -> Arrays.equals(a, 0, 2, b, 0, 2) + " " + Arrays.equals(a, 0, 3, b, 0, 3) + Arrays.equals(new String[] {"A"}, new String[] {"a"}, String.CASE_INSENSITIVE_ORDER));
        step("equals outside", () -> Arrays.equals(a, 0, 9, b, 0, 2));
        step("equals turned", () -> Arrays.equals(a, 3, 1, b, 0, 2));
        step("mismatch null", () -> Arrays.mismatch(a, (int[]) null));
        step("streams", () -> Arrays.stream(a, 1, 3).sum() + " " + Arrays.stream(new long[] {1, 2}).sum() + Arrays.stream(new double[] {1, 2}).sum() + Arrays.stream(new long[] {1, 2, 3}, 1, 2).sum());
        step("stream outside", () -> Arrays.stream(a, 2, 9));
        step("set all", () -> { long[] l = new long[3]; Arrays.setAll(l, i -> i * 2L); double[] d = new double[2]; Arrays.parallelSetAll(d, i -> i / 2.0); int[] n = new int[3]; Arrays.parallelSetAll(n, i -> -i); return Arrays.toString(l) + Arrays.toString(d) + Arrays.toString(n); });

        Properties p = new Properties(new Properties());
        act("load", () -> p.load(new StringReader("# no\n! no\n  a = 1 \nb:2\nc 3\nd\\ e=f\\u0041\\n\\\n   more\n\nlast\r\nx\\=y = = z\r\nkey\\:a : b\ntab\tt\\tt\ne=\\\n")));
        step("loaded", () -> new TreeMap<>(p));
        step("bad escape", () -> { new Properties().load(new StringReader("a=\\u00g0")); return 0; });
        step("null load", () -> { new Properties().load((java.io.Reader) null); return 0; });
        step("store", () -> { Properties one = new Properties(); one.setProperty(" a b", "  c=\u00e9\u4e2d\n"); StringWriter w = new StringWriter(); one.store(w, "x\ny\r\n#z"); ByteArrayOutputStream o = new ByteArrayOutputStream(); one.store(o, "\u4e2d"); return (w + "|" + o).replaceAll("#\\w{3} \\w{3} \\d\\d .*", "#date"); });
        step("store wrong", () -> { Properties one = new Properties(); one.put("a", 1); one.store(new StringWriter(), null); return 0; });
        step("xml", () -> { Properties one = new Properties(); one.setProperty("a\"<", "b & c"); String text = xml(one); Properties two = new Properties(); two.loadFromXML(new ByteArrayInputStream(text.getBytes("UTF-8"))); return text + two; });
        step("defaults", () -> { Properties one = new Properties(); one.setProperty("a", "1"); Properties two = new Properties(one); two.setProperty("b", "2"); two.put("c", 3); return two.getProperty("a") + two.getProperty("c") + two.getProperty("z", "no") + two + two.stringPropertyNames() + two.size() + two.containsKey("a"); });
        step("names", () -> { Properties one = new Properties(); one.put(1, "1"); return one.propertyNames(); });
        step("list", () -> { Properties one = new Properties(); one.setProperty("a", "0123456789012345678901234567890123456789x"); ByteArrayOutputStream o = new ByteArrayOutputStream(); one.list(new PrintStream(o)); return o; });
        step("null property", () -> p.setProperty("a", null));

        for (String text : new String[] {"Sat, 12 Aug 1995 13:30:00 GMT", "Sat, 12 Aug 1995 13:30:00 GMT+0430", "12 Aug 1995 1:30 pm", "8/12/1995", "8/12/95 13:30:15 EST", "Aug 12, 1995 (a (nested) word) 12:00 am", "1995/8/12", "Tue Jan 02 15:04:05 -0700 2006", "12 aug 2030 10:00 -3",
            "", "nothing", "32", "1 2 3 4", "Aug 1995", "12 Aug 1995 13:30:00:00", "13 pm Aug 1 1995", "12 Foo 1995", "12 Aug 1995 UTC"}) step("date " + text, () -> Date.parse(text));
        step("date null", () -> Date.parse(null));
        step("date", () -> new Date("1 Jan 2000 00:00 UTC").toGMTString() + " " + Date.UTC(100, 1, 30, 25, 61, 61));
        step("statistics", () -> new IntSummaryStatistics(2, 1, 5, 6) + " " + new LongSummaryStatistics(0, 5, 1, 7));
        step("bad statistics", () -> new IntSummaryStatistics(2, 5, 1, 6));
        step("bad count", () -> new LongSummaryStatistics(-2, 1, 5, 6));
        step("hex", () -> HexFormat.of().toHexDigits(new StringBuilder("x"), (byte) 0xab));
        step("formatter", () -> { ByteArrayOutputStream o = new ByteArrayOutputStream(); new Formatter(o, java.nio.charset.StandardCharsets.UTF_16BE, Locale.GERMANY).format("%.1f", 1.5).flush(); return Arrays.toString(o.toByteArray()); });
        step("bad charset", () -> new Formatter("/nowhere/x", "no-such"));
        step("flags", () -> new UnknownFormatFlagsException("x").getMessage() + FormattableFlags.ALTERNATE);
        step("permission", () -> new PropertyPermission("a.*", "write, read") + " " + new PropertyPermission("a.*", "read,write").implies(new PropertyPermission("a.b", "read")) + new PropertyPermission("a.*", "read").implies(new PropertyPermission("a.b", "write")) + new RuntimePermission("x"));
        step("bad permission", () -> new PropertyPermission("a", "eat"));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Heaps all = new Heaps();
        all.run();
        System.out.print(all);
    }
}
