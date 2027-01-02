// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

public class Level implements java.io.Serializable {
    public static final Level OFF = new Level("OFF", Integer.MAX_VALUE), SEVERE = new Level("SEVERE", 1000), WARNING = new Level("WARNING", 900),
        INFO = new Level("INFO", 800), CONFIG = new Level("CONFIG", 700), FINE = new Level("FINE", 500), FINER = new Level("FINER", 400),
        FINEST = new Level("FINEST", 300), ALL = new Level("ALL", Integer.MIN_VALUE);
    private static final Level[] KNOWN = {OFF, SEVERE, WARNING, INFO, CONFIG, FINE, FINER, FINEST, ALL};

    private final String name, bundle;
    private final int value;

    protected Level(String name, int value) {
        this(name, value, null);
    }

    protected Level(String name, int value, String bundle) {
        if (name == null) throw new NullPointerException();
        this.name = name;
        this.value = value;
        this.bundle = bundle;
    }

    public String getResourceBundleName() { return bundle; }
    public String getName() { return name; }
    public String getLocalizedName() { return name; }
    public final String toString() { return name; }
    public final int intValue() { return value; }

    public static synchronized Level parse(String text) {
        for (Level one : KNOWN) if (one.name.equals(text)) return one;
        try {
            int value = Integer.parseInt(text);
            for (Level one : KNOWN) if (one.value == value) return one;
            return new Level(text, value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad level \"" + text + "\"");
        }
    }

    public boolean equals(Object other) { return other instanceof Level && ((Level) other).value == value; }
    public int hashCode() { return value; }
}
