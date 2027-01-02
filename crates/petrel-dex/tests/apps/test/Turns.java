// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;

/** Pools that are told how to work, locks that are asked who waits, threads in groups, and chance. */
public class Turns implements Runnable {
    private final StringBuffer out = new StringBuffer();

    private void say(Object what) { out.append(String.valueOf(what).replaceAll("@[0-9a-f]+", "@").replaceAll("Turns[$][^@ ]*@", "Turns@").replaceAll("#[0-9]+,", "")).append('\n'); }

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

    /** Waits until a thread stands still. */
    private static Thread still(Thread thread) {
        for (int i = 0; i < 2000 && thread.getState() != Thread.State.WAITING && thread.getState() != Thread.State.TIMED_WAITING && thread.getState() != Thread.State.BLOCKED; i++) rest(1);
        return thread;
    }

    private static Thread go(String name, Runnable what) {
        Thread thread = new Thread(what, name);
        thread.start();
        return thread;
    }

    private static class Open extends ReentrantReadWriteLock {
        Open(boolean fair) { super(fair); }
        Thread who() { return getOwner(); }
        String queue() { return names(getQueuedThreads()) + names(getQueuedReaderThreads()) + names(getQueuedWriterThreads()); }
        String waiting(Condition c) { return names(getWaitingThreads(c)); }
    }

    private static String names(Collection<Thread> all) { return all.stream().map(Thread::getName).sorted().collect(Collectors.toList()).toString(); }

    private void locks() {
        step("rw", () -> {
            Open lock = new Open(false);
            StringBuilder s = new StringBuilder(lock + " " + lock.isFair() + " " + lock.who());
            lock.writeLock().lock();
            lock.writeLock().lock();
            lock.readLock().lock();
            s.append("\n" + lock + " " + lock.readLock() + " " + lock.writeLock() + " " + lock.getWriteHoldCount() + lock.getReadHoldCount() + lock.getReadLockCount() + lock.isWriteLocked() + lock.isWriteLockedByCurrentThread());
            Thread a = still(go("reader", () -> { lock.readLock().lock(); lock.readLock().unlock(); }));
            Thread b = still(go("writer", () -> { lock.writeLock().lock(); lock.writeLock().unlock(); }));
            s.append("\n" + lock.hasQueuedThreads() + lock.getQueueLength() + lock.hasQueuedThread(a) + lock.hasQueuedThread(Thread.currentThread()) + lock.queue() + lock.who().getName());
            lock.writeLock().unlock();
            lock.writeLock().unlock();
            s.append("\n" + lock + lock.writeLock().isHeldByCurrentThread() + lock.writeLock().getHoldCount());
            lock.readLock().unlock();
            a.join();
            b.join();
            return s + "\n" + lock + lock.hasQueuedThreads();
        });
        step("rw upgrade", () -> { ReentrantReadWriteLock l = new ReentrantReadWriteLock(); l.readLock().lock(); return l.writeLock().tryLock() + " " + l.writeLock().tryLock(3, TimeUnit.MILLISECONDS) + l.readLock().tryLock() + l.getReadHoldCount(); });
        step("rw unlock w", () -> { new ReentrantReadWriteLock().writeLock().unlock(); return 0; });
        step("rw unlock r", () -> { new ReentrantReadWriteLock().readLock().unlock(); return 0; });
        step("rw condition r", () -> new ReentrantReadWriteLock().readLock().newCondition());
        step("rw condition", () -> {
            Open lock = new Open(true);
            Condition c = lock.writeLock().newCondition();
            Thread t = go("waits", () -> { lock.writeLock().lock(); try { c.awaitUninterruptibly(); } finally { lock.writeLock().unlock(); } });
            still(t);
            lock.writeLock().lock();
            String s = lock.hasWaiters(c) + " " + lock.getWaitQueueLength(c) + lock.waiting(c) + lock.isFair();
            c.signal();
            s += lock.hasWaiters(c);
            lock.writeLock().unlock();
            t.join();
            return s;
        });
        step("rw not mine", () -> { ReentrantReadWriteLock l = new ReentrantReadWriteLock(); l.writeLock().lock(); return l.hasWaiters(new ReentrantReadWriteLock().writeLock().newCondition()); });
        step("rw not held", () -> { ReentrantReadWriteLock l = new ReentrantReadWriteLock(); return l.hasWaiters(l.writeLock().newCondition()); });
        step("readers together", () -> {
            ReentrantReadWriteLock l = new ReentrantReadWriteLock();
            CountDownLatch in = new CountDownLatch(3);
            List<Thread> all = new ArrayList<>();
            for (int i = 0; i < 3; i++) all.add(go("r" + i, () -> { l.readLock().lock(); in.countDown(); try { in.await(); } catch (InterruptedException e) { say(e); } l.readLock().unlock(); }));
            for (Thread t : all) t.join();
            return l.getReadLockCount();
        });
        step("interrupted", () -> {
            ReentrantReadWriteLock l = new ReentrantReadWriteLock();
            l.writeLock().lock();
            StringBuffer s = new StringBuffer();
            Thread t = still(go("i", () -> { try { l.readLock().lockInterruptibly(); } catch (InterruptedException e) { s.append(e).append(Thread.currentThread().isInterrupted()); } }));
            t.interrupt();
            t.join();
            return s + " " + l.getQueueLength();
        });
        step("blocker", () -> {
            Object why = "why";
            Thread t = still(go("parked", () -> LockSupport.park(why)));
            String s = LockSupport.getBlocker(t) + " " + t.getState();
            LockSupport.unpark(t);
            t.join();
            LockSupport.unpark(Thread.currentThread());
            LockSupport.park();
            LockSupport.parkNanos("x", 1000000);
            LockSupport.parkNanos("x", -5);
            LockSupport.parkUntil("x", System.currentTimeMillis() + 2);
            return s + LockSupport.getBlocker(t) + LockSupport.getBlocker(Thread.currentThread());
        });
    }

    private void pools() {
        step("pool", () -> {
            CountDownLatch go = new CountDownLatch(1);
            ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 2, 5, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1));
            StringBuilder s = new StringBuilder(pool + " " + pool.getKeepAliveTime(TimeUnit.MILLISECONDS));
            Runnable wait = () -> { try { go.await(); } catch (InterruptedException e) { say(e); } };
            for (int i = 0; i < 3; i++) pool.execute(wait);
            rest(30);
            s.append("\n" + pool + pool.getLargestPoolSize() + pool.getTaskCount() + pool.getCompletedTaskCount() + pool.getActiveCount() + pool.getPoolSize());
            try { pool.execute(new Runnable() { public void run() {} public String toString() { return "fourth"; } }); } catch (RejectedExecutionException e) { s.append("\n" + e.getMessage()); }
            pool.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardOldestPolicy());
            FutureTask<String> f = new FutureTask<>(() -> "late");
            pool.execute(f);
            pool.shutdown();
            s.append("\n" + pool + pool.isShutdown() + pool.isTerminating() + pool.isTerminated());
            go.countDown();
            s.append("\n" + pool.awaitTermination(1, TimeUnit.SECONDS) + f.get() + pool + pool.isTerminating() + pool.isTerminated() + pool.getLargestPoolSize());
            return s;
        });
        step("prestart", () -> { ThreadPoolExecutor p = new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()); String s = p.prestartCoreThread() + " " + p.prestartAllCoreThreads() + p.prestartCoreThread() + p.getPoolSize() + p.allowsCoreThreadTimeOut(); p.shutdown(); return s + p.awaitTermination(1, TimeUnit.SECONDS) + p.getPoolSize(); });
        step("no rest", () -> { ThreadPoolExecutor p = new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()); p.allowCoreThreadTimeOut(true); return p; });
        step("bad rest", () -> { new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()).setKeepAliveTime(-1, TimeUnit.DAYS); return 0; });
        step("bad core", () -> { new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()).setCorePoolSize(4); return 0; });
        step("bad most", () -> { new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()).setMaximumPoolSize(2); return 0; });
        step("bad pool", () -> new ThreadPoolExecutor(3, 2, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>()));
        step("shrinks", () -> {
            ThreadPoolExecutor p = new ThreadPoolExecutor(2, 2, 3, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>());
            p.allowCoreThreadTimeOut(true);
            for (int i = 0; i < 5; i++) p.execute(() -> {});
            for (int i = 0; i < 200 && p.getPoolSize() > 0; i++) rest(2);
            return p.getPoolSize() + " " + p.getCompletedTaskCount() + " " + p.getLargestPoolSize() + p.getTaskCount();
        });
        step("grows", () -> {
            CountDownLatch go = new CountDownLatch(1);
            ThreadPoolExecutor p = new ThreadPoolExecutor(1, 4, 3, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
            for (int i = 0; i < 4; i++) p.execute(() -> { try { go.await(); } catch (InterruptedException e) { say(e); } });
            int before = p.getPoolSize();
            p.setCorePoolSize(3);
            rest(25);
            int after = p.getPoolSize(), left = p.getQueue().size();
            go.countDown();
            p.shutdown();
            return before + " " + after + " " + left + p.awaitTermination(1, TimeUnit.SECONDS);
        });
        step("goes on after a failure", () -> {
            StringBuffer s = new StringBuffer();
            ThreadPoolExecutor p = new ThreadPoolExecutor(1, 1, 3, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), run -> { Thread t = new Thread(run); t.setUncaughtExceptionHandler((a, e) -> s.append("caught ").append(e.getMessage()).append("; ")); return t; }) {
                protected void beforeExecute(Thread t, Runnable r) { s.append("before; "); }
                protected void afterExecute(Runnable r, Throwable e) { s.append("after ").append(e).append("; "); }
                protected void terminated() { s.append("terminated ").append(isTerminated()); }
            };
            p.execute(() -> { throw new IllegalStateException("bad"); });
            p.execute(() -> s.append("second; "));
            rest(30);
            p.shutdown();
            p.awaitTermination(1, TimeUnit.SECONDS);
            return s;
        });
        step("shutdown leaves the busy alone", () -> {
            StringBuffer s = new StringBuffer();
            ExecutorService p = Executors.newFixedThreadPool(2);
            p.submit(() -> { rest(60); s.append(Thread.currentThread().isInterrupted()); });
            p.submit(() -> {});
            rest(25);
            p.shutdown();
            return p.awaitTermination(1, TimeUnit.SECONDS) + " " + s;
        });
        step("now", () -> {
            ThreadPoolExecutor p = (ThreadPoolExecutor) Executors.newFixedThreadPool(1);
            StringBuffer s = new StringBuffer();
            p.execute(() -> { try { Thread.sleep(3000); } catch (InterruptedException e) { s.append(e.getMessage()); } });
            FutureTask<Integer> left = new FutureTask<>(() -> 1);
            p.execute(left);
            rest(25);
            boolean same = p.shutdownNow().get(0) == left;
            p.awaitTermination(1, TimeUnit.SECONDS);
            p.execute(() -> {});
            return s + " " + same;
        });
        step("purge", () -> {
            CountDownLatch go = new CountDownLatch(1);
            ThreadPoolExecutor p = (ThreadPoolExecutor) Executors.newFixedThreadPool(1);
            p.submit(() -> go.await(1, TimeUnit.SECONDS));
            Future<?> a = p.submit(() -> {});
            p.submit(() -> {});
            a.cancel(false);
            int before = p.getQueue().size();
            p.purge();
            int after = p.getQueue().size();
            boolean gone = p.remove(p.getQueue().peek());
            go.countDown();
            p.shutdown();
            return before + " " + after + gone + p.getQueue().size();
        });
        step("one", () -> { ExecutorService p = Executors.newSingleThreadExecutor(); p.shutdown(); return p instanceof ThreadPoolExecutor; });
        step("cached", () -> { ExecutorService p = Executors.newCachedThreadPool(); List<Future<String>> all = new ArrayList<>(); for (int i = 0; i < 4; i++) { int k = i; all.add(p.submit(() -> { rest(25); return "t" + k; })); } String s = ""; for (Future<String> f : all) s += f.get(); int size = ((ThreadPoolExecutor) p).getPoolSize(); p.submit(() -> 1).get(); s += size + " " + ((ThreadPoolExecutor) p).getPoolSize(); p.shutdown(); return s; });
        step("stealing", () -> { ExecutorService p = Executors.newWorkStealingPool(3); Object o = p.submit(() -> Thread.currentThread() instanceof ForkJoinWorkerThread).get(); p.shutdown(); return p instanceof ForkJoinPool && ((ForkJoinPool) p).getAsyncMode() ? o + " " + ((ForkJoinPool) p).getParallelism() : p; });
        step("callable", () -> Executors.callable(new Runnable() { public void run() {} public String toString() { return "me"; } }));
    }

    private void schedules() {
        step("timer", () -> {
            ScheduledThreadPoolExecutor p = new ScheduledThreadPoolExecutor(1);
            StringBuffer s = new StringBuffer();
            s.append(p.getContinueExistingPeriodicTasksAfterShutdownPolicy()).append(p.getExecuteExistingDelayedTasksAfterShutdownPolicy()).append(p.getRemoveOnCancelPolicy());
            ScheduledFuture<?> b = p.schedule(() -> s.append("b"), 90, TimeUnit.MILLISECONDS);
            ScheduledFuture<?> a = p.schedule(() -> s.append("a"), 60, TimeUnit.MILLISECONDS);
            ScheduledFuture<String> c = p.schedule(() -> "c", 120, TimeUnit.MILLISECONDS);
            s.append(a.compareTo(b)).append(b.compareTo(a)).append(c.getDelay(TimeUnit.SECONDS)).append(p.getQueue().size());
            p.shutdown();
            s.append(c.get()).append(a.isDone()).append(((RunnableScheduledFuture<?>) c).isPeriodic());
            p.awaitTermination(1, TimeUnit.SECONDS);
            return s;
        });
        step("timer again", () -> {
            ScheduledThreadPoolExecutor p = new ScheduledThreadPoolExecutor(2);
            AtomicInteger n = new AtomicInteger(), m = new AtomicInteger();
            CountDownLatch three = new CountDownLatch(6);
            ScheduledFuture<?> f = p.scheduleAtFixedRate(() -> { n.incrementAndGet(); three.countDown(); }, 0, 2, TimeUnit.MILLISECONDS);
            ScheduledFuture<?> g = p.scheduleWithFixedDelay(() -> { if (m.incrementAndGet() == 3) throw new IllegalStateException("third"); }, 1, 1, TimeUnit.MILLISECONDS);
            three.await();
            String why;
            try { why = "" + g.get(); } catch (ExecutionException e) { why = e.getMessage() + m; }
            p.shutdown();
            return why + p.awaitTermination(1, TimeUnit.SECONDS) + f.isCancelled() + f.isDone() + g.isCancelled() + g.isDone();
        });
        step("timer cancels", () -> {
            ScheduledThreadPoolExecutor p = new ScheduledThreadPoolExecutor(1);
            Future<?> a = p.schedule(() -> {}, 1, TimeUnit.HOURS);
            a.cancel(false);
            int before = p.getQueue().size();
            p.setRemoveOnCancelPolicy(true);
            Future<?> b = p.schedule(() -> {}, 1, TimeUnit.HOURS), c = p.schedule(() -> {}, 2, TimeUnit.HOURS);
            b.cancel(false);
            int after = p.getQueue().size();
            p.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
            p.shutdown();
            return before + " " + after + p.awaitTermination(1, TimeUnit.SECONDS) + c.isCancelled() + p.getQueue().size();
        });
        step("timer dresses", () -> {
            StringBuffer s = new StringBuffer();
            ScheduledThreadPoolExecutor p = new ScheduledThreadPoolExecutor(1, new ThreadPoolExecutor.DiscardPolicy()) {
                protected <V> RunnableScheduledFuture<V> decorateTask(Runnable r, RunnableScheduledFuture<V> f) { s.append("runnable "); return f; }
                protected <V> RunnableScheduledFuture<V> decorateTask(Callable<V> r, RunnableScheduledFuture<V> f) { s.append("callable "); return f; }
            };
            p.submit(() -> 5).get();
            p.submit(() -> {}).get();
            p.execute(() -> {});
            rest(30);
            p.scheduleAtFixedRate(() -> {}, 1, 1, TimeUnit.HOURS);
            List<Runnable> left = p.shutdownNow();
            return s + "" + left.size() + p.schedule(() -> 1, 1, TimeUnit.SECONDS).isDone();
        });
        step("timer over", () -> { ScheduledExecutorService p = Executors.newSingleThreadScheduledExecutor(); p.shutdown(); try { p.schedule(() -> 1, 1, TimeUnit.SECONDS); return "ran"; } catch (RejectedExecutionException e) { return p instanceof ScheduledThreadPoolExecutor; } });
        step("timer never", () -> new ScheduledThreadPoolExecutor(1).scheduleAtFixedRate(() -> {}, 1, 0, TimeUnit.SECONDS));
    }

    private void futures() {
        step("waits", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); return f.state() + " " + f; });
        step("waits result", () -> new FutureTask<>(() -> "v").resultNow());
        step("waits error", () -> new FutureTask<>(() -> "v").exceptionNow());
        step("has", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); f.run(); return f.state() + f.resultNow() + f + f.cancel(true); });
        step("has error", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); f.run(); return f.exceptionNow(); });
        step("fails", () -> { FutureTask<String> f = new FutureTask<>(() -> { throw new java.io.IOException("x"); }); f.run(); return f.state() + " " + f.exceptionNow() + f; });
        step("fails result", () -> { FutureTask<String> f = new FutureTask<>(() -> { throw new java.io.IOException("x"); }); f.run(); return f.resultNow(); });
        step("gone", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); boolean b = f.cancel(false); f.run(); return b + " " + f.state() + f + f.isDone(); });
        step("gone result", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); f.cancel(false); return f.resultNow(); });
        step("gone error", () -> { FutureTask<String> f = new FutureTask<>(() -> "v"); f.cancel(false); return f.exceptionNow(); });
        step("completable", () -> { CompletableFuture<String> f = new CompletableFuture<>(); String s = "" + f.state(); f.completeExceptionally(new IllegalStateException("x")); return s + f.state() + f.exceptionNow() + CompletableFuture.completedFuture(1).state() + CompletableFuture.completedFuture(1).resultNow(); });
        step("fork", () -> { ForkJoinTask<Integer> t = ForkJoinTask.adapt(() -> 5); String s = "" + t.state(); t.fork(); s += t.quietlyJoin(1, TimeUnit.SECONDS); return s + t.state() + t.resultNow(); });
        step("fork late", () -> { ForkJoinTask<Integer> t = ForkJoinTask.adapt(() -> 5); return t.quietlyJoin(2, TimeUnit.MILLISECONDS) + " " + t.quietlyJoinUninterruptibly(2, TimeUnit.MILLISECONDS) + t.state(); });
        step("fork size", () -> { ForkJoinPool p = new ForkJoinPool(12); String s = p.getParallelism() + " " + p.setParallelism(2) + p.getParallelism() + p.externalSubmit(ForkJoinTask.adapt(() -> 3)).get(); p.shutdown(); return s; });
    }

    private void handover() {
        step("nobody", () -> { SynchronousQueue<String> q = new SynchronousQueue<>(); return q.offer("a") + " " + q.poll() + q.size() + q.isEmpty() + q.remainingCapacity() + q.peek() + q.iterator().hasNext() + q + q.offer("a", 2, TimeUnit.MILLISECONDS) + q.poll(2, TimeUnit.MILLISECONDS) + q.contains("a"); });
        step("full", () -> new SynchronousQueue<String>().add("a"));
        step("hands", () -> {
            SynchronousQueue<Integer> q = new SynchronousQueue<>(true);
            List<Thread> all = new ArrayList<>();
            for (int i = 0; i < 3; i++) { int k = i; all.add(still(go("g" + i, () -> { try { q.put(k); } catch (InterruptedException e) { say(e); } }))); }
            List<Integer> got = new ArrayList<>();
            got.add(q.take());
            q.drainTo(got);
            for (Thread t : all) t.join();
            return got;
        });
        step("takes", () -> { SynchronousQueue<Integer> q = new SynchronousQueue<>(); AtomicInteger n = new AtomicInteger(); Thread t = still(go("t", () -> { try { n.set(q.take()); } catch (InterruptedException e) { say(e); } })); boolean b = q.offer(9); t.join(); return b + " " + n; });
        step("stops", () -> { SynchronousQueue<Integer> q = new SynchronousQueue<>(); StringBuffer s = new StringBuffer(); Thread t = still(go("t", () -> { try { q.take(); } catch (InterruptedException e) { s.append(e); } })); t.interrupt(); t.join(); return s + " " + q.offer(1); });
    }

    private void groups() {
        step("group", () -> {
            ThreadGroup g = new ThreadGroup("mine"), h = new ThreadGroup(g, "inner");
            h.setMaxPriority(3);
            Thread t = new Thread(h, () -> rest(2000), "in");
            t.setPriority(7);
            String s = g + " " + h + t + g.getParent().getName() + g.getParent().getParent().getName() + g.getParent().getParent().getParent() + g.parentOf(h) + h.parentOf(g) + t.getState() + t.isAlive();
            t.start();
            still(t);
            Thread[] some = new Thread[3];
            s += t.getState() + "" + g.activeCount() + g.activeGroupCount() + g.enumerate(some) + some[0].getName() + g.enumerate(some, false);
            g.interrupt();
            t.join();
            return s + t.getState() + t.getThreadGroup() + t + g.activeCount();
        });
        step("states", () -> {
            Object lock = new Object();
            Thread t;
            String s;
            synchronized (lock) { t = go("blocked", () -> { synchronized (lock) { } }); s = "" + still(t).getState(); }
            t.join();
            StackTraceElement[] none = t.getStackTrace();
            Thread u = still(go("sleeps", () -> rest(3000)));
            boolean there = false, known = Thread.getAllStackTraces().containsKey(u);
            for (StackTraceElement e : u.getStackTrace()) there |= e.getMethodName().equals("rest");
            u.interrupt();
            return s + none.length + there + known + (u.getId() > t.getId()) + Thread.currentThread().getId();
        });
        step("priority", () -> { new Thread().setPriority(11); return 0; });
        step("name", () -> { new Thread().setName(null); return 0; });
        step("twice", () -> { Thread t = go("x", () -> {}); t.join(); t.start(); return 0; });
        step("daemon", () -> { Thread t = new Thread(() -> {}); t.setDaemon(true); boolean[] b = {false}; Thread u = new Thread(() -> b[0] = new Thread().isDaemon()); u.setDaemon(true); u.start(); u.join(); return t.isDaemon() + " " + b[0]; });
        step("handler", () -> { StringBuffer s = new StringBuffer(); ThreadGroup g = new ThreadGroup("g") { public void uncaughtException(Thread t, Throwable e) { s.append(t.getName()).append(e.getMessage()); } }; Thread t = new Thread(g, () -> { throw new IllegalStateException("x"); }, "t"); t.start(); t.join(); return s; });
    }

    private void chance() {
        step("seeded", () -> { Random r = new Random(42); return r.nextInt(5, 50) + " " + r.nextInt(-8, 8) + " " + r.nextLong(100) + " " + r.nextLong(-5, 1L << 40) + " " + r.nextDouble(3) + " " + r.nextDouble(-1, 1) + " " + r.nextFloat(2) + " " + r.nextFloat(5, 6) + " " + r.nextInt(Integer.MIN_VALUE, Integer.MAX_VALUE); });
        step("seeded many", () -> { Random r = new Random(42); return r.ints(4, 0, 10).boxed().collect(Collectors.toList()) + "" + r.longs(2).boxed().collect(Collectors.toList()) + r.doubles(2, 1, 2).boxed().collect(Collectors.toList()) + r.ints(1, 7).limit(5).sum(); });
        step("split", () -> { SplittableRandom r = new SplittableRandom(42); SplittableRandom s = r.split(); byte[] b = new byte[11]; r.nextBytes(b); return r.nextInt() + " " + r.nextLong() + " " + s.nextInt(100) + " " + s.nextLong(1000) + " " + s.nextDouble() + " " + s.nextBoolean() + s.nextFloat() + " " + r.nextInt(-5, 5) + " " + Arrays.toString(b) + r.ints(3, 0, 100).boxed().collect(Collectors.toList()); });
        ThreadLocalRandom t = ThreadLocalRandom.current();
        step("mine", () -> t.ints(1000, 3, 9).allMatch(i -> i >= 3 && i < 9) + " " + t.longs(100, -5, 5).allMatch(i -> i >= -5 && i < 5) + t.doubles(100, 1, 2).allMatch(d -> d >= 1 && d < 2) + t.doubles().limit(50).allMatch(d -> d >= 0 && d < 1) + (t.nextFloat(2) < 2) + (t.nextDouble(5, 6) >= 5) + (t.nextInt(4) < 4));
        step("mine seed", () -> { t.setSeed(3); return 0; });
        step("bad int", () -> t.nextInt(0));
        step("bad int range", () -> t.nextInt(5, 5));
        step("bad long", () -> t.nextLong(-1));
        step("bad double", () -> t.nextDouble(-1));
        step("bad double range", () -> t.nextDouble(2, 1));
        step("bad float", () -> t.nextFloat(Float.NaN));
        step("bad many", () -> t.ints(-1));
        step("bad many range", () -> t.ints(5, 3, 3));
        step("bad spread", () -> new Random().nextGaussian(1, -1));
    }

    public void run() {
        locks();
        pools();
        schedules();
        futures();
        handover();
        groups();
        chance();
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Turns all = new Turns();
        all.run();
        System.out.print(all);
        System.exit(0);
    }
}
