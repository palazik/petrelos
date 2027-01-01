// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/**
 * What the main thread does. Activities are not there yet: so far this runs programs, which are classes with
 * a `run` and, in `toString`, what came of it.
 */
public final class Main {
    private Main() {}

    static void loop() {
        try {
            Object program = Class.forName(Host.info(Host.ACTIVITY)).newInstance();
            if (program instanceof Runnable) {
                ((Runnable) program).run();
                Host.problem(program.toString());
                // What it drew stays on the screen.
                for (;;) Host.park(-1);
            }
            Host.problem("Android apps cannot run on this machine yet");
            Host.finish();
        } catch (Throwable error) {
            failed(error, true);
        }
    }

    /** What nobody caught, in any thread. */
    public static void failed(Throwable error, boolean main) {
        Host.problem(Host.describe(error));
        if (main) Host.finish();
    }
}
