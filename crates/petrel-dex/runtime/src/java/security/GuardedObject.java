// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** A thing that one gets only if its guard agrees. */
public class GuardedObject implements java.io.Serializable {
    private final Object thing;
    private final Guard guard;
    public GuardedObject(Object thing, Guard guard) { this.thing = thing; this.guard = guard; }

    public Object getObject() throws SecurityException {
        if (guard != null) guard.checkGuard(thing);
        return thing;
    }
}
