// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.ArrayList;
import java.util.Arrays;

/** Chooses a text by the size of a number: `0#none|1#one|1<many`. */
public class ChoiceFormat extends NumberFormat {
    private double[] limits;
    private String[] texts;

    public ChoiceFormat(String pattern) { applyPattern(pattern); }
    public ChoiceFormat(double[] limits, String[] texts) { setChoices(limits, texts); }

    public void setChoices(double[] limits, String[] texts) {
        if (limits.length != texts.length) throw new IllegalArgumentException("Input arrays must be of the same length.");
        this.limits = limits.clone();
        this.texts = texts.clone();
    }

    public double[] getLimits() { return limits.clone(); }
    public Object[] getFormats() { return texts.clone(); }

    public void applyPattern(String pattern) {
        ArrayList<Double> limits = new ArrayList<>();
        ArrayList<String> texts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        boolean quoted = false, inText = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') {
                if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '\'') part.append(pattern.charAt(i++));
                else quoted = !quoted;
            } else if (quoted) {
                part.append(c);
            } else if (!inText && (c == '#' || c == '<' || c == '\u2264')) {
                String number = part.toString().trim();
                if (number.isEmpty()) throw new IllegalArgumentException("Each interval must contain a number before a format");
                double limit = number.equals("\u221e") ? Double.POSITIVE_INFINITY : number.equals("-\u221e") ? Double.NEGATIVE_INFINITY : Double.parseDouble(number);
                if (c == '<') limit = nextDouble(limit);
                if (!limits.isEmpty() && limit <= limits.get(limits.size() - 1)) throw new IllegalArgumentException("Incorrect order of intervals, must be in ascending order");
                limits.add(limit);
                part.setLength(0);
                inText = true;
            } else if (inText && c == '|') {
                texts.add(part.toString());
                part.setLength(0);
                inText = false;
            } else {
                part.append(c);
            }
        }
        if (inText) texts.add(part.toString());
        this.limits = new double[texts.size()];
        for (int i = 0; i < this.limits.length; i++) this.limits[i] = limits.get(i);
        this.texts = texts.toArray(new String[0]);
    }

    public String toPattern() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < limits.length; i++) {
            if (i > 0) out.append('|');
            double before = previousDouble(limits[i]);
            boolean whole = limits[i] == Math.rint(limits[i]) || before != Math.rint(before);
            double shown = whole ? limits[i] : before;
            out.append(Double.isInfinite(shown) ? shown > 0 ? "\u221e" : "-\u221e" : String.valueOf(shown)).append(whole ? '#' : '<');
            boolean quote = false;
            for (char c : "<#\u2264|".toCharArray()) quote |= texts[i].indexOf(c) >= 0;
            out.append(quote ? "'" : "").append(texts[i].replace("'", "''")).append(quote ? "'" : "");
        }
        return out.toString();
    }

    public StringBuffer format(long number, StringBuffer out, FieldPosition place) { return format((double) number, out, place); }

    public StringBuffer format(double number, StringBuffer out, FieldPosition place) {
        int at = 0;
        while (at + 1 < limits.length && number >= limits[at + 1]) at++;
        return out.append(texts[at]);
    }

    public Number parse(String text, ParsePosition place) {
        int start = place.getIndex(), best = -1;
        for (int i = 0; i < texts.length; i++) if (text.startsWith(texts[i], start) && (best < 0 || texts[i].length() > texts[best].length())) best = i;
        if (best < 0 || texts[best].isEmpty()) {
            place.setErrorIndex(start);
            return Double.NaN;
        }
        place.setIndex(start + texts[best].length());
        return limits[best];
    }

    public static final double nextDouble(double d) { return Math.nextUp(d); }
    public static final double previousDouble(double d) { return Math.nextDown(d); }
    public static double nextDouble(double d, boolean up) { return up ? nextDouble(d) : previousDouble(d); }
    public boolean equals(Object other) { return other instanceof ChoiceFormat && Arrays.equals(limits, ((ChoiceFormat) other).limits) && Arrays.equals(texts, ((ChoiceFormat) other).texts); }
    public int hashCode() { return limits.length == 0 ? 0 : limits.length ^ texts[texts.length - 1].hashCode(); }
}
