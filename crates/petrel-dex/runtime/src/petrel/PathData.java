// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.graphics.Path;

/** The commands of a path in an XML file, for going from one path to another one. */
public final class PathData {
    private final char[] commands;
    private final float[][] values;

    private PathData(char[] commands, float[][] values) {
        this.commands = commands;
        this.values = values;
    }

    /** How many numbers a command takes each time. */
    private static int width(char command) {
        switch (command | 32) {
            case 'm': case 'l': case 't': return 2;
            case 'h': case 'v': return 1;
            case 'c': return 6;
            case 's': case 'q': return 4;
            case 'a': return 7;
            default: return 0;
        }
    }

    public static PathData parse(String text) {
        int n = text.length(), count = 0, size = 0;
        char[] commands = new char[16];
        float[][] values = new float[16][];
        float[] now = new float[64];
        for (int i = 0; i < n; ) {
            char c = text.charAt(i);
            if ((c | 32) >= 'a' && (c | 32) <= 'z') {
                if (count > 0) values[count - 1] = java.util.Arrays.copyOf(now, size);
                if (count == commands.length) {
                    commands = java.util.Arrays.copyOf(commands, count * 2);
                    values = java.util.Arrays.copyOf(values, count * 2);
                }
                commands[count++] = c;
                size = 0;
                i++;
            } else if (c <= ' ' || c == ',') {
                i++;
            } else {
                int from = i;
                boolean dot = false;
                // The two flags of an arc may stand right before the next number.
                int part = count > 0 && (commands[count - 1] | 32) == 'a' ? size % 7 : -1;
                if (part == 3 || part == 4) {
                    i++;
                } else {
                    for (; i < n; i++) {
                        char d = text.charAt(i);
                        boolean after = i > from && (text.charAt(i - 1) | 32) == 'e';
                        if (d >= '0' && d <= '9' || (d | 32) == 'e' && i > from) continue;
                        if ((d == '-' || d == '+') && (i == from || after)) continue;
                        if (d == '.' && !dot) {
                            dot = true;
                            continue;
                        }
                        break;
                    }
                }
                if (i == from) throw new IllegalArgumentException("error in parsing \"" + text + "\"");
                if (size == now.length) now = java.util.Arrays.copyOf(now, size * 2);
                now[size++] = Float.parseFloat(text.substring(from, i));
            }
        }
        if (count > 0) values[count - 1] = java.util.Arrays.copyOf(now, size);
        return new PathData(java.util.Arrays.copyOf(commands, count), java.util.Arrays.copyOf(values, count));
    }

    /** Whether one can become the other: the same commands with as many numbers. */
    public boolean fits(PathData other) {
        if (!java.util.Arrays.equals(commands, other.commands)) return false;
        for (int i = 0; i < values.length; i++) if (values[i].length != other.values[i].length) return false;
        return true;
    }

    public PathData to(PathData other, float part) {
        float[][] out = new float[values.length][];
        for (int i = 0; i < out.length; i++) {
            float[] a = values[i], b = other.values[i], c = out[i] = new float[a.length];
            for (int k = 0; k < c.length; k++) c[k] = a[k] + (b[k] - a[k]) * part;
        }
        return new PathData(commands, out);
    }

    public Path path() {
        for (char command : commands) if ((command | 32) == 'a') return Path.petrelParse(toString());
        Path out = new Path();
        float x = 0, y = 0, startX = 0, startY = 0, turnX = 0, turnY = 0;
        char before = 'm';
        for (int i = 0; i < commands.length; i++) {
            char full = commands[i], command = (char) (full | 32);
            boolean relative = full == command;
            int width = width(full);
            float[] v = values[i];
            if (width == 0) {
                out.close();
                x = startX;
                y = startY;
                before = 'z';
                continue;
            }
            for (int at = 0; at + width <= v.length; at += width) {
                float dx = relative ? x : 0, dy = relative ? y : 0;
                // What comes after the first point of a move are lines.
                char now = command == 'm' && at > 0 ? 'l' : command;
                switch (now) {
                    case 'm':
                        out.moveTo(x = startX = v[at] + dx, y = startY = v[at + 1] + dy);
                        break;
                    case 'l':
                        out.lineTo(x = v[at] + dx, y = v[at + 1] + dy);
                        break;
                    case 'h':
                        out.lineTo(x = v[at] + dx, y);
                        break;
                    case 'v':
                        out.lineTo(x, y = v[at] + dy);
                        break;
                    case 'c':
                        out.cubicTo(v[at] + dx, v[at + 1] + dy, turnX = v[at + 2] + dx, turnY = v[at + 3] + dy, x = v[at + 4] + dx, y = v[at + 5] + dy);
                        break;
                    case 's': {
                        boolean goes = before == 'c' || before == 's';
                        float ax = goes ? 2 * x - turnX : x, ay = goes ? 2 * y - turnY : y;
                        out.cubicTo(ax, ay, turnX = v[at] + dx, turnY = v[at + 1] + dy, x = v[at + 2] + dx, y = v[at + 3] + dy);
                        break;
                    }
                    case 'q':
                        out.quadTo(turnX = v[at] + dx, turnY = v[at + 1] + dy, x = v[at + 2] + dx, y = v[at + 3] + dy);
                        break;
                    default: {
                        boolean goes = before == 'q' || before == 't';
                        turnX = goes ? 2 * x - turnX : x;
                        turnY = goes ? 2 * y - turnY : y;
                        out.quadTo(turnX, turnY, x = v[at] + dx, y = v[at + 1] + dy);
                    }
                }
                before = now;
            }
        }
        return out;
    }

    public String toString() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < commands.length; i++) {
            out.append(commands[i]);
            boolean arc = (commands[i] | 32) == 'a';
            float[] v = values[i];
            for (int k = 0; k < v.length; k++) {
                if (k > 0) out.append(' ');
                if (arc && (k % 7 == 3 || k % 7 == 4)) out.append(v[k] != 0 ? '1' : '0');
                else out.append(v[k]);
            }
        }
        return out.toString();
    }
}
