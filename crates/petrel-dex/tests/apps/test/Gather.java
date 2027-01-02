// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** Collectors and streams beyond the common ones. */
public class Gather implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(Object what) { out.append(what).append('\n'); }

    private void fails(Runnable what) {
        try {
            what.run();
            say("no error");
        } catch (RuntimeException e) {
            say(e.getClass().getName() + ": " + e.getMessage());
        }
    }

    public void run() {
        List<String> birds = Arrays.asList("petrel", "gull", "tern", "auk", "puffin", "skua", "gannet");
        say(birds.stream().collect(Collectors.collectingAndThen(Collectors.toList(), List::size)));
        say(birds.stream().collect(Collectors.toUnmodifiableList()));
        say(new TreeSet<>(birds.stream().collect(Collectors.toUnmodifiableSet())));
        say(new TreeMap<>(birds.stream().collect(Collectors.toUnmodifiableMap(b -> b, String::length))));
        fails(() -> birds.stream().collect(Collectors.toUnmodifiableList()).add("owl"));
        fails(() -> birds.stream().collect(Collectors.toMap(String::length, b -> b)));
        say(birds.stream().collect(Collectors.minBy(Comparator.naturalOrder())));
        say(birds.stream().collect(Collectors.maxBy(Comparator.comparing(String::length))));
        say(birds.stream().collect(Collectors.summingInt(String::length)));
        say(birds.stream().collect(Collectors.summingLong(String::length)));
        say(birds.stream().collect(Collectors.summingDouble(String::length)));
        say(birds.stream().collect(Collectors.averagingInt(String::length)));
        say(birds.stream().collect(Collectors.averagingDouble(String::length)));
        say(Stream.<String>empty().collect(Collectors.averagingLong(String::length)));
        say(birds.stream().collect(Collectors.summarizingInt(String::length)));
        say(birds.stream().collect(Collectors.summarizingLong(String::length)));
        say(birds.stream().collect(Collectors.summarizingDouble(String::length)));
        say(birds.stream().collect(Collectors.reducing("", (a, b) -> a + b.charAt(0))));
        say(birds.stream().collect(Collectors.reducing((a, b) -> a + "-" + b)));
        say(birds.stream().collect(Collectors.reducing(0, String::length, Integer::sum)));
        say(birds.stream().collect(Collectors.partitioningBy(b -> b.length() > 4)));
        say(birds.stream().collect(Collectors.partitioningBy(b -> b.length() > 9, Collectors.counting())));
        say(birds.stream().collect(Collectors.groupingBy(String::length, TreeMap::new, Collectors.mapping(b -> b.charAt(0), Collectors.toList()))));
        say(birds.stream().collect(Collectors.groupingBy(String::length, TreeMap::new, Collectors.filtering(b -> b.startsWith("g"), Collectors.toList()))));
        say(birds.stream().collect(Collectors.groupingBy(String::length, TreeMap::new, Collectors.flatMapping(b -> Stream.of(b, b.toUpperCase()), Collectors.joining("/")))));
        say(new TreeMap<>(birds.stream().collect(Collectors.groupingByConcurrent(String::length, Collectors.counting()))));
        say(new TreeMap<>(birds.stream().collect(Collectors.toConcurrentMap(String::length, b -> b, (a, b) -> a + "+" + b))));
        say(birds.stream().collect(Collectors.teeing(Collectors.counting(), Collectors.joining(","), (n, all) -> n + ":" + all)));
        fails(() -> birds.stream().collect(Collectors.groupingBy(b -> null)));

        say(Stream.iterate(1, n -> n < 100, n -> n * 3).collect(Collectors.toList()));
        say(Stream.ofNullable(null).count() + " " + Stream.ofNullable("x").count());
        say(Stream.of(1, 2, 3).<Object>mapMulti((n, to) -> { for (int i = 0; i < n; i++) to.accept(n); }).collect(Collectors.toList()));
        say(Arrays.toString(Stream.of(1, 2, 3).mapMultiToInt((n, to) -> { to.accept(n); to.accept(-n); }).toArray()));
        say(Arrays.toString(IntStream.iterate(1, n -> n < 50, n -> n * 2).toArray()));
        say(Arrays.toString(IntStream.rangeClosed(1, 9).takeWhile(n -> n < 5).toArray()));
        say(Arrays.toString(LongStream.rangeClosed(1, 9).dropWhile(n -> n < 5).toArray()));
        say(Arrays.toString(IntStream.rangeClosed(1, 3).mapMulti((n, to) -> { if (n != 2) to.accept(n * 10); }).toArray()));
        say(Arrays.toString(IntStream.builder().add(4).add(2).build().sorted().toArray()));
        say(Arrays.toString(DoubleStream.builder().add(4).add(2.5).build().toArray()));
        say(IntStream.rangeClosed(Integer.MAX_VALUE - 1, Integer.MAX_VALUE).count());
        double[] tenths = new double[1000];
        Arrays.fill(tenths, 0.1);
        say(DoubleStream.of(tenths).sum());
        say(DoubleStream.of(tenths).average());
        say(DoubleStream.of(1e100, 1, -1e100).sum());
        say(DoubleStream.of(Double.MAX_VALUE, Double.MAX_VALUE).sum());
        say(DoubleStream.of(tenths).boxed().collect(Collectors.summingDouble(d -> d)));
        say(StreamSupport.intStream(Arrays.spliterator(new int[] {3, 1, 2}), false).sorted().boxed().collect(Collectors.toList()));
        say(Stream.of(5, 3, 9).sorted(Collections.reverseOrder()).map(String::valueOf).collect(Collectors.joining(" ", "<", ">")));

        IntUnaryOperator twice = n -> n * 2, more = n -> n + 1;
        say(twice.andThen(more).applyAsInt(5) + " " + twice.compose(more).applyAsInt(5) + " " + IntUnaryOperator.identity().applyAsInt(5));
        StringBuilder closed = new StringBuilder();
        try (Stream<String> all = birds.stream().onClose(() -> closed.append("a")).filter(b -> b.length() == 3).onClose(() -> closed.append("b"))) { say(all.count()); }
        say(closed);
        Stream<String> once = birds.stream();
        once.count();
        fails(() -> once.count());

        say(new TreeMap<>(Map.of("a", 1, "b", 2, "c", 3)) + " " + Map.entry("k", "v"));
        say(new TreeMap<>(Map.ofEntries(Map.entry("x", 1), Map.entry("y", 2))));
        say(Map.copyOf(new TreeMap<>(Map.of("q", 1))));
        fails(() -> Map.of("a", 1, "a", 2));
        fails(() -> Set.of("a", "a"));
        fails(() -> Map.of("a", null));
        fails(() -> List.of(1, 2, 3, 4, 5, 6, 7).set(0, 9));
        say(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Gather all = new Gather();
        all.run();
        System.out.print(all);
    }
}
