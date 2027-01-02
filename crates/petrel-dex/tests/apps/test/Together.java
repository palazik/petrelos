// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;

/** Futures, locks, barriers and the other tools for threads. */
public class Together implements Runnable {
    private final StringBuffer out = new StringBuffer();

    private void say(Object what) { out.append(what).append('\n'); }

    private interface Step { Object get() throws Throwable; }

    private void step(String name, Step what) {
        try {
            say(name + ": " + what.get());
        } catch (Throwable e) {
            say(name + ": " + e.getClass().getName() + ": " + e.getMessage() + (e.getCause() == null ? "" : " < " + e.getCause()));
        }
    }

    private static void rest(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void run() {
        step("then", () -> CompletableFuture.supplyAsync(() -> 20).thenApply(n -> n + 1).thenCombine(CompletableFuture.supplyAsync(() -> { rest(10); return 2; }), (a, b) -> a * b).get());
        step("compose", () -> CompletableFuture.completedFuture("a").thenCompose(s -> CompletableFuture.supplyAsync(() -> s + "b")).join());
        step("fails", () -> CompletableFuture.supplyAsync(() -> { throw new IllegalStateException("bad"); }).join());
        step("fails get", () -> CompletableFuture.supplyAsync(() -> { throw new IllegalStateException("bad"); }).get());
        step("handle", () -> CompletableFuture.supplyAsync(() -> { if (true) throw new IllegalStateException("bad"); return 1; }).handle((v, e) -> v + " " + e).join());
        step("exceptionally", () -> CompletableFuture.supplyAsync(() -> { if (true) throw new IllegalStateException("bad"); return 1; }).thenApply(n -> n + 1).exceptionally(e -> -1).join());
        step("all", () -> {
            List<CompletableFuture<Integer>> all = IntStream.range(0, 5).mapToObj(i -> CompletableFuture.supplyAsync(() -> { rest(5 * (5 - i)); return i * i; })).collect(Collectors.toList());
            return CompletableFuture.allOf(all.toArray(new CompletableFuture[0])).thenApply(v -> all.stream().map(CompletableFuture::join).collect(Collectors.toList())).get();
        });
        step("any", () -> CompletableFuture.anyOf(new CompletableFuture<>(), CompletableFuture.supplyAsync(() -> "first")).get());
        step("late", () -> new CompletableFuture<String>().get(5, TimeUnit.MILLISECONDS));
        step("timeout", () -> new CompletableFuture<String>().completeOnTimeout("gave up", 5, TimeUnit.MILLISECONDS).get());
        step("orTimeout", () -> new CompletableFuture<String>().orTimeout(5, TimeUnit.MILLISECONDS).get());
        step("cancel", () -> { CompletableFuture<String> f = new CompletableFuture<>(); f.cancel(true); return f.isCancelled() + " " + f.isCompletedExceptionally() + " " + f.get(); });
        step("whenComplete", () -> { StringBuffer seen = new StringBuffer(); CompletableFuture.completedFuture(4).whenComplete((v, e) -> seen.append(v).append(e)).join(); return seen; });

        step("fork", () -> new ForkJoinPool(3).invoke(new Sum(1, 2000)));
        step("common", () -> ForkJoinPool.commonPool().submit(new Sum(1, 100)).get());
        step("phaser", () -> {
            Phaser phaser = new Phaser(1);
            AtomicInteger sum = new AtomicInteger();
            for (int i = 0; i < 3; i++) {
                phaser.register();
                new Thread(() -> { sum.addAndGet(5); phaser.arriveAndAwaitAdvance(); sum.addAndGet(100); phaser.arriveAndDeregister(); }).start();
            }
            phaser.arriveAndAwaitAdvance();
            phaser.arriveAndAwaitAdvance();
            return sum + " " + phaser.getPhase() + " " + phaser.getRegisteredParties();
        });
        step("barrier", () -> {
            AtomicInteger rounds = new AtomicInteger();
            CyclicBarrier barrier = new CyclicBarrier(3, rounds::incrementAndGet);
            List<Thread> all = new ArrayList<>();
            for (int i = 0; i < 2; i++) all.add(new Thread(() -> { try { barrier.await(); barrier.await(); } catch (Exception e) { say(e); } }));
            for (Thread t : all) t.start();
            barrier.await();
            barrier.await(1, TimeUnit.SECONDS);
            for (Thread t : all) t.join();
            return rounds + " " + barrier.getParties() + " " + barrier.isBroken() + " " + barrier.getNumberWaiting();
        });
        step("barrier late", () -> new CyclicBarrier(2).await(5, TimeUnit.MILLISECONDS));
        step("exchanger", () -> {
            Exchanger<String> swap = new Exchanger<>();
            StringBuffer other = new StringBuffer();
            Thread t = new Thread(() -> { try { other.append(swap.exchange("from other")); } catch (InterruptedException e) { other.append(e); } });
            t.start();
            String got = swap.exchange("from main");
            t.join();
            return got + ", " + other;
        });
        step("semaphore", () -> {
            Semaphore s = new Semaphore(3, true);
            s.acquire(2);
            return s.tryAcquire(2) + " " + s.tryAcquire() + " " + s.tryAcquire(1, 5, TimeUnit.MILLISECONDS) + " " + s.availablePermits() + " " + s.isFair();
        });
        step("lock", () -> {
            ReentrantLock lock = new ReentrantLock();
            lock.lock();
            lock.lock();
            StringBuffer other = new StringBuffer();
            Thread t = new Thread(() -> { other.append(lock.tryLock()).append(lock.isLocked()).append(lock.isHeldByCurrentThread()); try { lock.unlock(); } catch (IllegalMonitorStateException e) { other.append(" ").append(e.getMessage()); } });
            t.start();
            t.join();
            return lock.getHoldCount() + " " + other + " " + lock.hasQueuedThreads();
        });
        step("condition", () -> {
            ReentrantLock lock = new ReentrantLock(true);
            Condition ready = lock.newCondition();
            List<Integer> box = new ArrayList<>();
            Thread t = new Thread(() -> { rest(5); lock.lock(); try { box.add(7); ready.signalAll(); } finally { lock.unlock(); } });
            t.start();
            lock.lock();
            try { while (box.isEmpty()) ready.await(); return box + " " + ready.await(2, TimeUnit.MILLISECONDS) + " " + lock.isHeldByCurrentThread(); } finally { lock.unlock(); }
        });
        step("stamped", () -> {
            StampedLock lock = new StampedLock();
            long seen = lock.tryOptimisticRead();
            boolean before = lock.validate(seen);
            long write = lock.writeLock();
            boolean during = lock.validate(seen);
            lock.unlockWrite(write);
            long read = lock.readLock();
            return before + " " + during + " " + lock.isReadLocked() + " " + (lock.tryWriteLock() == 0);
        });
        step("any of", () -> { ExecutorService pool = Executors.newFixedThreadPool(2); try { return pool.invokeAny(Arrays.asList(() -> { rest(200); return "slow"; }, () -> "fast")); } finally { pool.shutdownNow(); } });
        step("none of", () -> { ExecutorService pool = Executors.newCachedThreadPool(); try { return pool.invokeAny(Arrays.<Callable<String>>asList(() -> { throw new java.io.IOException("x"); })); } finally { pool.shutdown(); } });
        step("all in time", () -> {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            List<Callable<Integer>> tasks = Arrays.asList(() -> 1, () -> { Thread.sleep(3000); return 2; });
            StringBuilder seen = new StringBuilder();
            for (Future<Integer> f : pool.invokeAll(tasks, 60, TimeUnit.MILLISECONDS)) seen.append(f.isDone()).append(f.isCancelled()).append(' ');
            pool.shutdown();
            return seen + "" + pool.awaitTermination(1, TimeUnit.SECONDS);
        });
        step("completion", () -> {
            ExecutorService pool = Executors.newFixedThreadPool(3);
            CompletionService<Integer> done = new ExecutorCompletionService<>(pool);
            for (int ms : new int[] {60, 5, 30}) done.submit(() -> { rest(ms); return ms; });
            String order = done.take().get() + " " + done.take().get() + " " + done.take().get() + " " + done.poll();
            pool.shutdown();
            return order;
        });
        step("atomics", () -> {
            AtomicInteger n = new AtomicInteger(5);
            AtomicReference<String> r = new AtomicReference<>("a");
            AtomicIntegerArray a = new AtomicIntegerArray(3);
            LongAdder adder = new LongAdder();
            LongAccumulator most = new LongAccumulator(Long::max, Long.MIN_VALUE);
            for (int i = 0; i < 10; i++) { adder.add(i); most.accumulate(i * 3 % 7); }
            AtomicStampedReference<String> stamp = new AtomicStampedReference<>("x", 1);
            return n.compareAndExchange(5, 6) + " " + n.compareAndExchange(5, 7) + " " + n.getPlain() + " " + r.getAndAccumulate("b", String::concat) + r + " " + a.accumulateAndGet(1, 4, Integer::sum) + a.getAndUpdate(1, v -> v * 2) + a
                + " " + adder + " " + most + " " + stamp.compareAndSet("x", "y", 1, 2) + stamp.getStamp() + stamp.getReference();
        });
        step("map", () -> {
            ConcurrentHashMap<String, Integer> map = new ConcurrentHashMap<>();
            for (String s : "a b c a b a".split(" ")) map.merge(s, 1, Integer::sum);
            Set<String> keys = ConcurrentHashMap.newKeySet();
            keys.add("z");
            return map + " " + map.mappingCount() + " " + map.reduceValues(1, Integer::sum) + " " + map.search(1, (k, v) -> v == 2 ? k : null) + " " + map.reduceKeys(1, (x, y) -> x.compareTo(y) > 0 ? x : y) + " " + map.reduceValuesToInt(1, v -> v, 0, Integer::max) + " " + keys + " " + map.keySet("q".length()).add("new") + map.get("new");
        });
        step("skip map", () -> {
            ConcurrentSkipListMap<Integer, String> map = new ConcurrentSkipListMap<>();
            for (int i = 0; i < 10; i++) map.put(i * 2, "v" + i);
            ConcurrentNavigableMap<Integer, String> part = map.subMap(4, 12);
            part.put(5, "five");
            for (Integer key : map.keySet()) if (key % 3 == 0) map.remove(key);
            return map + " " + part + " " + part.descendingMap() + " " + map.floorKey(13) + " " + map.headMap(5).size() + " " + map.descendingKeySet().first() + " " + part.firstEntry();
        });
        step("skip set", () -> {
            ConcurrentSkipListSet<String> set = new ConcurrentSkipListSet<>(Arrays.asList("c", "a", "d", "b"));
            return set + " " + set.headSet("c") + " " + set.descendingSet() + " " + set.pollFirst() + " " + set.ceiling("bb") + " " + set.equals(new TreeSet<>(Arrays.asList("b", "c", "d")));
        });
        step("delay", () -> {
            DelayQueue<Late> queue = new DelayQueue<>();
            queue.add(new Late("second", 20));
            queue.add(new Late("first", 5));
            return queue.poll() + " " + queue.take() + " " + queue.take() + " " + queue.size();
        });
        step("transfer", () -> {
            LinkedTransferQueue<String> queue = new LinkedTransferQueue<>();
            StringBuffer got = new StringBuffer();
            Thread t = new Thread(() -> { try { got.append(queue.take()); } catch (InterruptedException e) { got.append(e); } });
            t.start();
            queue.transfer("handed");
            t.join();
            return got + " " + queue.tryTransfer("no") + " " + queue.size();
        });
        step("units", () -> TimeUnit.SECONDS.convert(java.time.Duration.ofMinutes(3)) + " " + TimeUnit.HOURS.toChronoUnit() + " " + TimeUnit.of(java.time.temporal.ChronoUnit.DAYS));
        step("deque", () -> {
            LinkedBlockingDeque<Integer> deque = new LinkedBlockingDeque<>(3);
            deque.addAll(Arrays.asList(1, 2, 3));
            boolean fit = deque.offerFirst(0, 2, TimeUnit.MILLISECONDS);
            for (Iterator<Integer> i = deque.iterator(); i.hasNext();) if (i.next() == 2) i.remove();
            return fit + " " + deque;
        });
    }

    private static final class Late implements Delayed {
        private final String name;
        private final long at;

        Late(String name, int ms) {
            this.name = name;
            at = System.nanoTime() + ms * 1000000L;
        }

        public long getDelay(TimeUnit unit) { return unit.convert(at - System.nanoTime(), TimeUnit.NANOSECONDS); }
        public int compareTo(Delayed other) { return Long.compare(at, ((Late) other).at); }
        public String toString() { return name; }
    }

    private static final class Sum extends RecursiveTask<Long> {
        private final int from, to;

        Sum(int from, int to) {
            this.from = from;
            this.to = to;
        }

        protected Long compute() {
            if (to - from < 100) return LongStream.rangeClosed(from, to).sum();
            int middle = (from + to) / 2;
            Sum left = new Sum(from, middle), right = new Sum(middle + 1, to);
            left.fork();
            return right.compute() + left.join();
        }
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Together all = new Together();
        all.run();
        System.out.print(all);
    }
}
