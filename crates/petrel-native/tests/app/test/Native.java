// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.nio.*;
import java.util.*;

/** Calls between Java and a library, in both directions. It says the same on a real JDK. */
public class Native implements Runnable {
    static { System.loadLibrary("native"); }

    private final StringBuilder out = new StringBuilder();

    private void say(Object what) {
        synchronized (out) {
            out.append(what).append('\n');
        }
    }

    private interface Step { Object get() throws Exception; }

    private void step(Step what) {
        try {
            say(what.get());
        } catch (StringIndexOutOfBoundsException | NoSuchMethodError | NoSuchFieldError e) {
            say(e.getClass().getName());
        } catch (Throwable e) {
            say(e.getClass().getName() + ": " + e.getMessage());
        }
    }

    // What the library looks for.
    private int count = 3;
    private String name = "first";
    static long total = 1L << 40;
    static double half = 0.5;

    public Native() {}
    private Native(int count, String name, double more) {
        this.count = count;
        this.name = name + more;
    }

    String greet(String who, int times, long big, float f, double d, boolean yes, char c, byte b, short s) {
        return "hello " + who + " " + times + " " + big + " " + f + " " + d + " " + yes + " " + c + " " + b + " " + s;
    }

    static int twice(int value) { return value * 2; }
    static float third(float value) { return value / 3; }
    static Object fails(String why) { throw new IllegalStateException(why); }
    long deeper(int depth) { return depth == 0 ? 1 : depth * down(depth - 1); }
    String show() { return "Native " + count + " " + name; }

    static class Other extends Native {
        String greet(String who, int times, long big, float f, double d, boolean yes, char c, byte b, short s) { return "other"; }
    }

    static native int add(int a, int b);
    static native double mix(byte a, short b, char c, int d, long e, float f, double g, boolean h, long i, int j, float k, double l, double m, float n, float o, double p, double q, float r, double s);
    native String members();
    native String calls(Native on);
    native long down(int depth);
    static native String letters(String text);
    static native String cut(String text, int from, int count);
    static native int[] sorted(int[] values);
    static native double sum(double[] values, float[] more, boolean[] which);
    static native String region(byte[] values, int from, int count);
    static native Object[] words(String... parts);
    static native String throwing(int how);
    static native String kinds(Object what);
    static native ByteBuffer shared(int size);
    static native int seen(ByteBuffer buffer);
    static native String texts(int number, double real, String text);
    static native String caught(int value);
    static native long threads(int count, Runnable each);
    static native String keep(Object what);
    static native int overloaded(int a);
    static native int overloaded(String a);
    static native int registered(long a, int b);
    static native void missing();
    native synchronized int locked();
    static native int perThread();
    static native String refs(Object[] many);
    static native String library();
    static native String files(String folder);

    public void run() {
        step(() -> add(40, 2));
        step(() -> mix((byte) -1, (short) -2, 'a', 4, 5, 6.5f, 7.25, true, 9, 10, 11.5f, 12, 13, 14, 15, 16, 17, 18, 19));
        step(() -> members() + " " + show() + " " + total + " " + half);
        step(() -> calls(this));
        step(() -> calls(new Other()));
        step(() -> down(10));
        step(() -> letters("aß€\uD83D\uDE00\0z"));
        step(() -> letters(""));
        step(() -> cut("0123456789", 2, 5));
        step(() -> cut("0123456789", 8, 5));
        step(() -> Arrays.toString(sorted(new int[] {5, -1, 3, 1 << 30, 0})));
        step(() -> sum(new double[] {1, 2.5}, new float[] {0.25f, 4}, new boolean[] {true, false}));
        step(() -> region(new byte[] {1, 2, 3, -4}, 1, 3));
        step(() -> region(new byte[] {1, 2, 3, -4}, 2, 3));
        step(() -> Arrays.toString(words("one", null, "three")));
        for (int i = 0; i < 6; i++) {
            int how = i;
            step(() -> throwing(how));
        }
        step(() -> kinds("text") + kinds(7) + kinds(new int[0]) + kinds(null) + kinds(new ArrayList<>()));
        step(() -> {
            ByteBuffer shared = shared(16).order(ByteOrder.nativeOrder());
            shared.putInt(0, 77).putDouble(8, 1.5);
            shared.position(4);
            shared.put(new byte[] {1, 2, 3});
            return shared + " " + seen(shared) + " " + shared.get(7) + " " + shared.slice().get(0) + " " + shared.isDirect() + " " + shared.hasArray();
        });
        step(() -> {
            ByteBuffer own = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder());
            own.putInt(0, 5);
            return seen(own) + " " + own.get(7) + " " + seen(ByteBuffer.allocate(8));
        });
        step(() -> texts(-42, 3.14159, "text"));
        step(() -> caught(3) + " " + caught(-3));
        step(() -> {
            int[] sum = new int[1];
            long found = threads(8, () -> {
                synchronized (sum) {
                    sum[0]++;
                }
            });
            return found + " " + sum[0];
        });
        step(() -> keep(new StringBuilder("kept")));
        step(() -> { System.gc(); return keep(null); });
        step(() -> overloaded(1) + " " + overloaded("four"));
        step(() -> registered(1L << 33, 4));
        step(() -> { try { missing(); return "no"; } catch (UnsatisfiedLinkError e) { return "nobody has it"; } });
        step(() -> locked());
        step(() -> {
            int[] found = new int[3];
            Thread[] all = new Thread[3];
            for (int i = 0; i < 3; i++) {
                int at = i;
                all[i] = new Thread(() -> { for (int j = 0; j <= at; j++) found[at] = perThread(); });
                all[i].start();
            }
            for (Thread one : all) one.join();
            return Arrays.toString(found);
        });
        step(() -> { Object[] many = new Object[5000]; Arrays.fill(many, "x"); return refs(many); });
        step(() -> library());
        step(() -> {
            java.io.File folder = java.io.File.createTempFile("native", "");
            folder.delete();
            folder.mkdir();
            String said = files(folder.getPath());
            java.io.File left = new java.io.File(folder, "a/two");
            said += "|" + new String(java.nio.file.Files.readAllBytes(left.toPath())) + "|" + Arrays.toString(folder.list());
            left.delete();
            new java.io.File(folder, "a").delete();
            folder.delete();
            return said;
        });
        step(() -> { System.loadLibrary("nowhere"); return "found"; });
        step(() -> { System.loadLibrary("native"); return "once more"; });
    }

    public String toString() { return out.toString().replaceAll("no nowhere in .*|dlopen failed: .*", "not there"); }

    public static void main(String[] args) {
        Native all = new Native();
        all.run();
        System.out.print(all);
    }
}
