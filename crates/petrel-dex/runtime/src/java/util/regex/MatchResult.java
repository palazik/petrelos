// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

public interface MatchResult {
    int start();
    int start(int group);
    int end();
    int end(int group);
    String group();
    String group(int group);
    int groupCount();
    default java.util.Map<String, Integer> namedGroups() { throw new UnsupportedOperationException(); }
    default int start(String name) { return start(petrelNamed(name)); }
    default int end(String name) { return end(petrelNamed(name)); }
    default String group(String name) { return group(petrelNamed(name)); }

    default int petrelNamed(String name) {
        java.util.Objects.requireNonNull(name, "Group name");
        Integer number = namedGroups().get(name);
        if (number == null) throw new IllegalArgumentException("No group with name <" + name + ">");
        return number;
    }

    default boolean hasMatch() { throw new UnsupportedOperationException(); }
}
