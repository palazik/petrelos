// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.text.Bidi;
import java.util.*;
import java.util.logging.*;

/** Texts in both directions, and logs. A real JDK runs the same code for the text to compare with. */
public class Scripts implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(Object text) { out.append(text).append('\n'); }

    private static String about(Bidi all) {
        StringBuilder out = new StringBuilder();
        out.append(all.getBaseLevel()).append(all.isMixed() ? " mixed" : all.isLeftToRight() ? " right" : " left");
        for (int i = 0; i < all.getRunCount(); i++) out.append(' ').append(all.getRunStart(i)).append('-').append(all.getRunLimit(i)).append(':').append(all.getRunLevel(i));
        return out.toString();
    }

    private void directions() {
        String[] texts = {"", "plain", "\u05e9\u05dc\u05d5\u05dd", "car \u05e9\u05dc\u05d5\u05dd 12, (x)", "\u0645\u0631\u062d\u0628\u0627 10:30 abc", "\u0661\u0662 + 3%", "a\n\u05d0 b", "\u2067abc\u2069 \u05d0"};
        for (String text : texts) {
            for (int flags = -2; flags < 2; flags++) say(text.length() + " " + flags + " " + about(new Bidi(text, flags)));
        }
        say(about(new Bidi(texts[3], 0).createLineBidi(2, 9)));
        say(Bidi.requiresBidi(texts[1].toCharArray(), 0, 5) + " " + Bidi.requiresBidi(texts[3].toCharArray(), 0, 8));
        Object[] order = {"a", "b", "c", "d", "e"};
        Bidi.reorderVisually(new byte[] {0, 1, 2, 2, 1}, 0, order, 0, 5);
        say(Arrays.toString(order));
        // Many more of them. The numbers come from a generator that is the same everywhere.
        String letters = "ab \u05d0\u05d1 \u0627\u0628 12 \u0661+-,.$%()[]{}!\u2067\u2069";
        Random random = new Random(5);
        int sum = 0;
        for (int n = 0; n < 1500; n++) {
            StringBuilder text = new StringBuilder("x\u05d0");
            for (int i = random.nextInt(14); i >= 0; i--) text.append(letters.charAt(random.nextInt(letters.length())));
            sum = sum * 31 + about(new Bidi(text.toString(), random.nextInt(4) - 2)).hashCode();
        }
        say(sum);
        int kinds = 0;
        for (int point = 0; point < 0x700; point = point == 0x52f ? 0x600 : point + 1) kinds = kinds * 31 + Character.getDirectionality(point);
        say(kinds);
    }

    private void logs() {
        Logger above = Logger.getLogger("test.logs"), one = Logger.getLogger("test.logs.deep.one");
        above.setUseParentHandlers(false);
        above.addHandler(new Handler() {
            public void publish(LogRecord record) {
                if (isLoggable(record)) say(record.getLevel() + " " + record.getLoggerName() + " " + new SimpleFormatter().formatMessage(record) + " " + record.getThrown());
            }

            public void flush() {}
            public void close() {}
        });
        say(one.getParent() == above);
        Logger between = Logger.getLogger("test.logs.deep");
        say((one.getParent() == between) + " " + (between.getParent() == above) + " " + (Logger.getLogger("test.logs.deep") == between));
        one.info("first");
        one.fine("not seen");
        between.setLevel(Level.FINE);
        one.fine(() -> "seen now");
        one.log(Level.WARNING, "{0} and {1}", new Object[] {"this", 5});
        one.log(Level.SEVERE, "bad {0}", new IllegalStateException("why"));
        one.setFilter(record -> record.getMessage().startsWith("yes"));
        one.warning("no");
        one.warning("yes");
        say(one.isLoggable(Level.FINE) + " " + one.isLoggable(Level.FINER) + " " + one.getLevel());
        say(Level.parse("800") + " " + Level.parse("CONFIG") + " " + Level.parse("12").intValue());
        try {
            Level.parse("loud");
        } catch (IllegalArgumentException e) {
            say(e.getMessage());
        }
    }

    private void handlers() throws InterruptedException {
        Thread thread = new Thread(() -> { throw new IllegalStateException("thrown"); }, "falls");
        say(thread.getUncaughtExceptionHandler() == null);
        thread.setUncaughtExceptionHandler((who, error) -> say(who.getName() + " " + error.getMessage()));
        thread.start();
        thread.join();
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((who, error) -> say("any " + error.getMessage()));
        thread = new Thread(() -> { throw new IllegalStateException("again"); });
        thread.start();
        thread.join();
        Thread.setDefaultUncaughtExceptionHandler(before);
    }

    public void run() {
        try {
            directions();
            logs();
            handlers();
        } catch (Exception e) {
            say(e);
        }
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Scripts scripts = new Scripts();
        scripts.run();
        System.out.print(scripts);
    }
}
