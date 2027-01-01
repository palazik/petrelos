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
}
