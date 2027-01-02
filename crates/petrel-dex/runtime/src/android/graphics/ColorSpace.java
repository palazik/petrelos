// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/** What the numbers of a colour mean. In between, every colour is as the eye sees it: XYZ. */
public abstract class ColorSpace {
    public static final float[] ILLUMINANT_A = {0.44757f, 0.40745f}, ILLUMINANT_B = {0.34842f, 0.35161f}, ILLUMINANT_C = {0.31006f, 0.31616f}, ILLUMINANT_D50 = {0.34567f, 0.35850f},
        ILLUMINANT_D55 = {0.33242f, 0.34743f}, ILLUMINANT_D60 = {0.32168f, 0.33767f}, ILLUMINANT_D65 = {0.31271f, 0.32902f}, ILLUMINANT_D75 = {0.29902f, 0.31485f}, ILLUMINANT_E = {0.33333f, 0.33333f};
    public static final int MIN_ID = -1, MAX_ID = 63;
    private static final ColorSpace[] KNOWN = new ColorSpace[Named.values().length];

    public enum Named {
        SRGB, LINEAR_SRGB, EXTENDED_SRGB, LINEAR_EXTENDED_SRGB, BT709, BT2020, DCI_P3, DISPLAY_P3, NTSC_1953, SMPTE_C, ADOBE_RGB, PRO_PHOTO_RGB, ACES, ACESCG, CIE_XYZ, CIE_LAB, BT2020_HLG, BT2020_PQ, OK_LAB,
        DISPLAY_BT2020
    }

    public enum RenderIntent { PERCEPTUAL, RELATIVE, SATURATION, ABSOLUTE }

    public enum Model {
        RGB(3), XYZ(3), LAB(3), CMYK(4);
        private final int count;
        Model(int count) { this.count = count; }
        public int getComponentCount() { return count; }
    }

    /** How eyes get used to another white. */
    public enum Adaptation {
        BRADFORD(0.8951f, -0.7502f, 0.0389f, 0.2664f, 1.7135f, -0.0685f, -0.1614f, 0.0367f, 1.0296f), VON_KRIES(0.40024f, -0.22630f, 0, 0.70760f, 1.16532f, 0, -0.08081f, 0.04570f, 0.91822f),
        CIECAT02(0.7328f, -0.7036f, 0.0030f, 0.4296f, 1.6975f, 0.0136f, -0.1624f, 0.0061f, 0.9834f);
        final float[] table;
        Adaptation(float... table) { this.table = table; }
    }

    private final String name;
    private final Model model;
    private final int id;

    ColorSpace(String name, Model model, int id) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("The name of a color space cannot be null and must contain at least 1 character");
        this.name = name;
        this.model = model;
        this.id = id;
    }

    public String getName() { return name; }
    public int getId() { return id; }
    public Model getModel() { return model; }
    public int getComponentCount() { return model.getComponentCount(); }
    public abstract boolean isWideGamut();
    public boolean isSrgb() { return false; }
    public abstract float getMinValue(int part);
    public abstract float getMaxValue(int part);
    public float[] toXyz(float a, float b, float c) { return toXyz(new float[] {a, b, c}); }
    public abstract float[] toXyz(float[] v);
    public float[] fromXyz(float x, float y, float z) { return fromXyz(new float[] {x, y, z, 0}.length == model.getComponentCount() ? new float[] {x, y, z, 0} : new float[] {x, y, z}); }
    public abstract float[] fromXyz(float[] v);
    float[] white() { return ILLUMINANT_D50; }
    public String toString() { return name + " (id=" + id + ", model=" + model + ")"; }

    public boolean equals(Object other) {
        return this == other || other != null && getClass() == other.getClass() && ((ColorSpace) other).id == id && ((ColorSpace) other).model == model && ((ColorSpace) other).name.equals(name);
    }

    public int hashCode() { return 31 * (31 * name.hashCode() + model.hashCode()) + id; }

    public static ColorSpace get(Named name) {
        synchronized (KNOWN) {
            int id = name.ordinal();
            if (KNOWN[id] == null) KNOWN[id] = made(name, id);
            return KNOWN[id];
        }
    }

    static ColorSpace get(int id) {
        if (id < 0 || id >= KNOWN.length) throw new IllegalArgumentException("Invalid ID, must be in the range [0.." + KNOWN.length + ")");
        return get(Named.values()[id]);
    }

    private static ColorSpace made(Named name, int id) {
        float[] srgb = {0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f}, wide = {0.708f, 0.292f, 0.170f, 0.797f, 0.131f, 0.046f}, p3 = {0.680f, 0.320f, 0.265f, 0.690f, 0.150f, 0.060f};
        Rgb.TransferParameters usual = new Rgb.TransferParameters(1 / 1.055, 0.055 / 1.055, 1 / 12.92, 0.04045, 2.4), film = new Rgb.TransferParameters(1 / 1.099, 0.099 / 1.099, 1 / 4.5, 0.081, 1 / 0.45),
            flat = new Rgb.TransferParameters(1, 0, 0, 0, 1);
        switch (name) {
            case SRGB: return new Rgb("sRGB IEC61966-2.1", srgb, ILLUMINANT_D65, usual, 0, 1, id);
            case LINEAR_SRGB: return new Rgb("sRGB IEC61966-2.1 (Linear)", srgb, ILLUMINANT_D65, flat, 0, 1, id);
            case EXTENDED_SRGB: return new Rgb("scRGB-nl IEC 61966-2-2:2003", srgb, ILLUMINANT_D65, usual, -0.799f, 2.399f, id);
            case LINEAR_EXTENDED_SRGB: return new Rgb("scRGB IEC 61966-2-2:2003", srgb, ILLUMINANT_D65, flat, -0.5f, 7.499f, id);
            case BT709: return new Rgb("Rec. ITU-R BT.709-5", srgb, ILLUMINANT_D65, film, 0, 1, id);
            case BT2020: return new Rgb("Rec. ITU-R BT.2020-1", wide, ILLUMINANT_D65, new Rgb.TransferParameters(1 / 1.0993, 0.0993 / 1.0993, 1 / 4.5, 0.08145, 1 / 0.45), 0, 1, id);
            case DCI_P3: return new Rgb("SMPTE RP 431-2-2007 DCI (P3)", p3, new float[] {0.314f, 0.351f}, new Rgb.TransferParameters(1, 0, 0, 0, 2.6), 0, 1, id);
            case DISPLAY_P3: return new Rgb("Display P3", p3, ILLUMINANT_D65, usual, 0, 1, id);
            case NTSC_1953: return new Rgb("NTSC (1953)", new float[] {0.67f, 0.33f, 0.21f, 0.71f, 0.14f, 0.08f}, ILLUMINANT_C, film, 0, 1, id);
            case SMPTE_C: return new Rgb("SMPTE-C RGB", new float[] {0.630f, 0.340f, 0.310f, 0.595f, 0.155f, 0.070f}, ILLUMINANT_D65, film, 0, 1, id);
            case ADOBE_RGB: return new Rgb("Adobe RGB (1998)", new float[] {0.64f, 0.33f, 0.21f, 0.71f, 0.15f, 0.06f}, ILLUMINANT_D65, new Rgb.TransferParameters(1, 0, 0, 0, 2.2), 0, 1, id);
            case PRO_PHOTO_RGB:
                return new Rgb("ROMM RGB ISO 22028-2:2013", new float[] {0.7347f, 0.2653f, 0.1596f, 0.8404f, 0.0366f, 0.0001f}, ILLUMINANT_D50, new Rgb.TransferParameters(1, 0, 1 / 16.0, 0.031248, 1.8), 0, 1, id);
            case ACES: return new Rgb("SMPTE ST 2065-1:2012 ACES", new float[] {0.73470f, 0.26530f, 0, 1, 0.00010f, -0.0770f}, ILLUMINANT_D60, flat, -65504, 65504, id);
            case ACESCG: return new Rgb("Academy S-2014-004 ACEScg", new float[] {0.713f, 0.293f, 0.165f, 0.830f, 0.128f, 0.044f}, ILLUMINANT_D60, flat, -65504, 65504, id);
            case CIE_XYZ: return new Xyz(id);
            case CIE_LAB: return new Lab(id);
            case BT2020_HLG: return new Rgb("Hybrid Log Gamma encoding", wide, ILLUMINANT_D65, null, ColorSpace::intoLog, ColorSpace::outOfLog, 0, 1, id);
            case BT2020_PQ: return new Rgb("Perceptual Quantizer encoding", wide, ILLUMINANT_D65, null, ColorSpace::intoSteps, ColorSpace::outOfSteps, 0, 1, id);
            case OK_LAB: return new OkLab(id);
            default: return new Rgb("BT 2020 with sRGB transfer function", wide, ILLUMINANT_D65, usual, 0, 1, id);
        }
    }

    /** The curve of ITU-R BT.2100 that older televisions can show too. */
    private static double intoLog(double x) {
        double v = Math.abs(x);
        return Math.copySign(v <= 1 / 12.0 ? Math.sqrt(3 * v) : 0.17883277 * Math.log(12 * v - 0.28466892) + 0.55991073, x);
    }

    private static double outOfLog(double x) {
        double v = Math.abs(x);
        return Math.copySign(v <= 0.5 ? v * v / 3 : (Math.exp((v - 0.55991073) / 0.17883277) + 0.28466892) / 12, x);
    }

    /** The curve of SMPTE ST 2084. */
    private static double intoSteps(double x) {
        double v = Math.pow(Math.abs(x), 0.1593017578125);
        return Math.copySign(Math.pow((0.8359375 + 18.8515625 * v) / (1 + 18.6875 * v), 78.84375), x);
    }

    private static double outOfSteps(double x) {
        double v = Math.pow(Math.abs(x), 1 / 78.84375);
        return Math.copySign(Math.pow(Math.max(v - 0.8359375, 0) / (18.8515625 - 18.6875 * v), 1 / 0.1593017578125), x);
    }

    public static ColorSpace match(float[] table, Rgb.TransferParameters curve) {
        for (Named name : Named.values()) {
            ColorSpace one = get(name);
            if (one.model != Model.RGB) continue;
            Rgb rgb = (Rgb) adapt(one, ILLUMINANT_D50);
            if (near(table, rgb.table, 0.001f) && curve.near(rgb.curve)) return one;
        }
        return null;
    }

    static boolean near(float[] a, float[] b, float most) {
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i] - b[i]) > most) return false;
        }
        return true;
    }

    // Tables of three by three, column after column.

    static float[] times(float[] a, float[] b) {
        float[] out = new float[9];
        for (int c = 0; c < 3; c++) {
            for (int r = 0; r < 3; r++) out[3 * c + r] = a[r] * b[3 * c] + a[3 + r] * b[3 * c + 1] + a[6 + r] * b[3 * c + 2];
        }
        return out;
    }

    static float[] on(float[] t, float[] v) {
        float a = v[0], b = v[1], c = v[2];
        v[0] = t[0] * a + t[3] * b + t[6] * c;
        v[1] = t[1] * a + t[4] * b + t[7] * c;
        v[2] = t[2] * a + t[5] * b + t[8] * c;
        return v;
    }

    static float[] back(float[] t) {
        float a = t[0], b = t[3], c = t[6], d = t[1], e = t[4], f = t[7], g = t[2], h = t[5], i = t[8];
        float x = e * i - f * h, y = f * g - d * i, z = d * h - e * g, whole = a * x + b * y + c * z;
        return new float[] {x / whole, y / whole, z / whole, (c * h - b * i) / whole, (a * i - c * g) / whole, (b * g - a * h) / whole, (b * f - c * e) / whole, (c * d - a * f) / whole, (a * e - b * d) / whole};
    }

    static float[] full(float[] white) { return white.length == 3 ? white.clone() : new float[] {white[0] / white[1], 1, (1 - white[0] - white[1]) / white[1]}; }

    public static float[] chromaticAdaptation(Adaptation how, float[] from, float[] to) {
        if (from.length != 2 && from.length != 3 || to.length != 2 && to.length != 3) throw new IllegalArgumentException("A white point array must have 2 or 3 floats");
        float[] a = on(how.table, full(from)), b = on(how.table, full(to));
        return times(back(how.table), times(new float[] {b[0] / a[0], 0, 0, 0, b[1] / a[1], 0, 0, 0, b[2] / a[2]}, how.table));
    }

    /** The white of something that glows at so many kelvin. */
    public static float[] cctToXyz(int kelvin) {
        if (kelvin < 1) throw new IllegalArgumentException("Temperature must be greater than 0");
        // Krystek's approximation for what glows.
        double t = kelvin, u = (0.860117757 + 1.54118254e-4 * t + 1.28641212e-7 * t * t) / (1 + 8.42420235e-4 * t + 7.08145163e-7 * t * t),
            v = (0.317398726 + 4.22806245e-5 * t + 4.20481691e-8 * t * t) / (1 - 2.89741816e-5 * t + 1.61456053e-7 * t * t), sum = 2 * u - 8 * v + 4;
        return full(new float[] {(float) (3 * u / sum), (float) (2 * v / sum)});
    }

    public static ColorSpace adapt(ColorSpace of, float[] white) { return adapt(of, white, Adaptation.BRADFORD); }

    public static ColorSpace adapt(ColorSpace of, float[] white, Adaptation how) {
        if (!(of instanceof Rgb)) return of;
        Rgb rgb = (Rgb) of;
        float[] to = white.length == 3 ? new float[] {white[0] / (white[0] + white[1] + white[2]), white[1] / (white[0] + white[1] + white[2])} : white;
        return near(rgb.white, to, 0.001f) ? of : new Rgb(rgb, times(chromaticAdaptation(how, rgb.white, to), rgb.table), to);
    }

    public static ColorSpace getFromDataSpace(int kind) { return kind == 142671872 ? get(Named.SRGB) : kind == 143261696 ? get(Named.DISPLAY_P3) : null; }
    public int getDataSpace() { return isSrgb() ? 142671872 : id == Named.DISPLAY_P3.ordinal() ? 143261696 : 0; }

    public static Connector connect(ColorSpace from, ColorSpace to) { return connect(from, to, RenderIntent.PERCEPTUAL); }
    public static Connector connect(ColorSpace from, ColorSpace to, RenderIntent intent) { return new Connector(from, to, intent); }
    public static Connector connect(ColorSpace from) { return connect(from, RenderIntent.PERCEPTUAL); }
    public static Connector connect(ColorSpace from, RenderIntent intent) { return connect(from, get(Named.SRGB), intent); }

    public static class Connector {
        private final ColorSpace from, to, first, last;
        private final RenderIntent intent;
        /** How one white looks where the other one is white, if that should stay. */
        private float[] white;

        Connector(ColorSpace from, ColorSpace to, RenderIntent intent) {
            this.from = from;
            this.to = to;
            this.intent = intent;
            boolean same = near(from.white(), to.white(), 0.001f);
            if (!same && intent == RenderIntent.ABSOLUTE) {
                // Android compares the whites as the eye has them, except for the one that needs no change.
                boolean both = from.model == Model.RGB && to.model == Model.RGB;
                float[] a = both ? seen(from.white()) : full(from.white()), b = both ? seen(to.white()) : full(to.white());
                white = new float[] {a[0] / b[0], a[1] / b[1], a[2] / b[2]};
            }
            first = same ? from : adapt(from, ILLUMINANT_D50);
            last = same ? to : adapt(to, ILLUMINANT_D50);
        }

        private static float[] seen(float[] white) { return near(white, ILLUMINANT_D50, 0.001f) ? full(white) : on(Adaptation.BRADFORD.table, full(white)); }

        public ColorSpace getSource() { return from; }
        public ColorSpace getDestination() { return to; }
        public RenderIntent getRenderIntent() { return intent; }
        public float[] transform(float r, float g, float b) { return transform(new float[] {r, g, b}); }
        public float[] transform(float[] v) {
            if (from.equals(to)) return v;
            float[] out = first.toXyz(v);
            if (white != null) for (int i = 0; i < 3; i++) out[i] *= white[i];
            return last.fromXyz(out);
        }
    }

    private static final class Xyz extends ColorSpace {
        Xyz(int id) { super("Generic XYZ", Model.XYZ, id); }
        public boolean isWideGamut() { return true; }
        public float getMinValue(int part) { return -2; }
        public float getMaxValue(int part) { return 2; }
        private static float[] held(float[] v) { for (int i = 0; i < 3; i++) v[i] = Math.max(-2, Math.min(v[i], 2)); return v; }
        public float[] toXyz(float[] v) { return held(v); }
        public float[] fromXyz(float[] v) { return held(v); }
    }

    private static final class Lab extends ColorSpace {
        private static final float[] WHITE = full(ILLUMINANT_D50);
        Lab(int id) { super("Generic L*a*b*", Model.LAB, id); }
        public boolean isWideGamut() { return true; }
        public float getMinValue(int part) { return part == 0 ? 0 : -128; }
        public float getMaxValue(int part) { return part == 0 ? 100 : 128; }
        private static float out(float x) { return x > 6 / 29f ? x * x * x : 108 / 841f * (x - 4 / 29f); }
        private static float in(float x) { return x > 216 / 24389f ? (float) Math.cbrt(x) : 841 / 108f * x + 4 / 29f; }

        public float[] toXyz(float[] v) {
            float y = (Math.max(0, Math.min(v[0], 100)) + 16) / 116, x = y + Math.max(-128, Math.min(v[1], 128)) * 0.002f, z = y - Math.max(-128, Math.min(v[2], 128)) * 0.005f;
            v[0] = out(x) * WHITE[0];
            v[1] = out(y) * WHITE[1];
            v[2] = out(z) * WHITE[2];
            return v;
        }

        public float[] fromXyz(float[] v) {
            float x = in(v[0] / WHITE[0]), y = in(v[1] / WHITE[1]), z = in(v[2] / WHITE[2]);
            v[0] = Math.max(0, Math.min(116 * y - 16, 100));
            v[1] = Math.max(-128, Math.min(500 * (x - y), 128));
            v[2] = Math.max(-128, Math.min(200 * (y - z), 128));
            return v;
        }
    }

    /** Björn Ottosson's space, with his numbers. */
    private static final class OkLab extends ColorSpace {
        private static final float[] EYES = times(new float[] {0.8189330101f, 0.0329845436f, 0.0482003018f, 0.3618667424f, 0.9293118715f, 0.2643662691f, -0.1288597137f, 0.0361456387f, 0.6338517070f},
            chromaticAdaptation(Adaptation.BRADFORD, ILLUMINANT_D50, ILLUMINANT_D65)),
            MIX = {0.2104542553f, 1.9779984951f, 0.0259040371f, 0.7936177850f, -2.4285922050f, 0.7827717662f, -0.0040720468f, 0.4505937099f, -0.8086757660f}, EYES_BACK = back(EYES), MIX_BACK = back(MIX);
        OkLab(int id) { super("Oklab", Model.LAB, id); }
        public boolean isWideGamut() { return true; }
        public float getMinValue(int part) { return part == 0 ? 0 : -0.5f; }
        public float getMaxValue(int part) { return part == 0 ? 1 : 0.5f; }

        public float[] toXyz(float[] v) {
            v[0] = Math.max(0, Math.min(v[0], 1));
            v[1] = Math.max(-0.5f, Math.min(v[1], 0.5f));
            v[2] = Math.max(-0.5f, Math.min(v[2], 0.5f));
            on(MIX_BACK, v);
            for (int i = 0; i < 3; i++) v[i] = v[i] * v[i] * v[i];
            return on(EYES_BACK, v);
        }

        public float[] fromXyz(float[] v) {
            on(EYES, v);
            for (int i = 0; i < 3; i++) v[i] = (float) Math.cbrt(v[i]);
            return on(MIX, v);
        }
    }

    public static class Rgb extends ColorSpace {
        /** A straight part below `d`, and a power above it. */
        public static class TransferParameters {
            public final double a, b, c, d, e, f, g;

            public TransferParameters(double a, double b, double c, double d, double g) { this(a, b, c, d, 0, 0, g); }

            public TransferParameters(double a, double b, double c, double d, double e, double f, double g) {
                if (Double.isNaN(a + b + c + d + e + f + g)) throw new IllegalArgumentException("Parameters cannot be NaN");
                if (d < 0 || d > 1) throw new IllegalArgumentException("Parameter d must be in the range [0..1], was " + d);
                if (d == 0 && (a == 0 || g == 0)) throw new IllegalArgumentException("Parameter a or g is zero, the transfer function is constant");
                if (d >= 1 && c == 0) throw new IllegalArgumentException("Parameter c is zero, the transfer function is constant");
                if ((a == 0 || g == 0) && c == 0) throw new IllegalArgumentException("Parameter a or g is zero, and c is zero, the transfer function is constant");
                if (c < 0) throw new IllegalArgumentException("The transfer function must be increasing");
                if (a < 0 || g < 0) throw new IllegalArgumentException("The transfer function must be positive or increasing");
                this.a = a;
                this.b = b;
                this.c = c;
                this.d = d;
                this.e = e;
                this.f = f;
                this.g = g;
            }

            boolean near(TransferParameters o) {
                return o != null && Math.abs(a - o.a) < 1e-3 && Math.abs(b - o.b) < 1e-3 && Math.abs(c - o.c) < 1e-3 && Math.abs(d - o.d) < 2e-3 && Math.abs(e - o.e) < 1e-3 && Math.abs(f - o.f) < 1e-3
                    && Math.abs(g - o.g) < 1e-3;
            }

            double out(double x) { return x >= d ? Math.pow(a * x + b, g) + e : c * x + f; }
            double in(double x) { return x >= (c == 0 ? 0 : d * c + f) ? (Math.pow(x - e, 1 / g) - b) / a : (x - f) / c; }

            public boolean equals(Object other) {
                if (!(other instanceof TransferParameters)) return false;
                TransferParameters o = (TransferParameters) other;
                return a == o.a && b == o.b && c == o.c && d == o.d && e == o.e && f == o.f && g == o.g;
            }

            public int hashCode() { return Arrays.hashCode(new double[] {a, b, c, d, e, f, g}); }
        }

        private final float[] white, primaries, table, inverse;
        private final DoubleUnaryOperator in, out;
        private final TransferParameters curve;
        private final float min, max;

        private static float[] table(float[] p, float[] white) {
            float[] all = {p[0] / p[1], 1, (1 - p[0] - p[1]) / p[1], p[2] / p[3], 1, (1 - p[2] - p[3]) / p[3], p[4] / p[5], 1, (1 - p[4] - p[5]) / p[5]}, share = on(back(all), full(white));
            for (int i = 0; i < 9; i++) all[i] *= share[i / 3];
            return all;
        }

        private static float[] corners(float[] given) {
            if (given == null || given.length != 6 && given.length != 9) throw new IllegalArgumentException("The color space's primaries must be defined as an array of 6 floats in xyY or 9 floats in XYZ");
            if (given.length == 6) return given.clone();
            float[] out = new float[6];
            for (int i = 0; i < 3; i++) {
                float sum = given[3 * i] + given[3 * i + 1] + given[3 * i + 2];
                out[2 * i] = given[3 * i] / sum;
                out[2 * i + 1] = given[3 * i + 1] / sum;
            }
            return out;
        }

        private static float[] point(float[] given) {
            if (given == null || given.length != 2 && given.length != 3) throw new IllegalArgumentException("The color space's white point must be defined as an array of 2 floats in xyY or 3 float in XYZ");
            float sum = given.length == 2 ? 1 : given[0] + given[1] + given[2];
            return new float[] {given[0] / sum, given[1] / sum};
        }

        Rgb(String name, float[] primaries, float[] white, TransferParameters curve, DoubleUnaryOperator in, DoubleUnaryOperator out, float min, float max, int id) {
            super(name, Model.RGB, id);
            this.primaries = corners(primaries);
            this.white = point(white);
            this.curve = curve;
            this.in = in;
            this.out = out;
            this.min = min;
            this.max = max;
            table = table(this.primaries, this.white);
            inverse = back(table);
        }

        Rgb(String name, float[] primaries, float[] white, TransferParameters curve, float min, float max, int id) {
            this(name, primaries, white, curve, x -> Math.copySign(curve.in(Math.abs(x)), x), x -> Math.copySign(curve.out(Math.abs(x)), x), min, max, id);
        }

        Rgb(Rgb other, float[] table, float[] white) {
            super(other.getName(), Model.RGB, MIN_ID);
            this.table = table;
            this.white = white;
            inverse = back(table);
            primaries = corners(table);
            curve = other.curve;
            in = other.in;
            out = other.out;
            min = other.min;
            max = other.max;
        }

        private static float[] whiteOf(float[] table) {
            if (table.length != 9) throw new IllegalArgumentException("Transform must have 9 entries! Has " + table.length);
            return point(on(table, new float[] {1, 1, 1}));
        }

        public Rgb(String name, float[] toXyz, DoubleUnaryOperator in, DoubleUnaryOperator out) { this(name, toXyz, whiteOf(toXyz), null, in, out, 0, 1, MIN_ID); }
        public Rgb(String name, float[] primaries, float[] white, DoubleUnaryOperator in, DoubleUnaryOperator out, float min, float max) { this(name, primaries, white, null, in, out, min, max, MIN_ID); }
        public Rgb(String name, float[] toXyz, TransferParameters curve) { this(name, toXyz, whiteOf(toXyz), curve, 0, 1, MIN_ID); }
        public Rgb(String name, float[] primaries, float[] white, TransferParameters curve) { this(name, primaries, white, curve, 0, 1, MIN_ID); }
        public Rgb(String name, float[] toXyz, double gamma) { this(name, toXyz, new TransferParameters(1, 0, 0, 0, gamma)); }
        public Rgb(String name, float[] primaries, float[] white, double gamma) { this(name, primaries, white, new TransferParameters(1, 0, 0, 0, gamma)); }

        private static float[] into(float[] out, float[] from) {
            System.arraycopy(from, 0, out, 0, from.length);
            return out;
        }

        float[] white() { return white; }
        public float[] getWhitePoint(float[] out) { return into(out, white); }
        public float[] getWhitePoint() { return white.clone(); }
        public float[] getPrimaries(float[] out) { return into(out, primaries); }
        public float[] getPrimaries() { return primaries.clone(); }
        public float[] getTransform(float[] out) { return into(out, table); }
        public float[] getTransform() { return table.clone(); }
        public float[] getInverseTransform(float[] out) { return into(out, inverse); }
        public float[] getInverseTransform() { return inverse.clone(); }
        public DoubleUnaryOperator getOetf() { return x -> held(in.applyAsDouble(x)); }
        public DoubleUnaryOperator getEotf() { return x -> out.applyAsDouble(held(x)); }
        public TransferParameters getTransferParameters() { return curve; }
        private double held(double x) { return Math.max(min, Math.min(x, max)); }

        public boolean isSrgb() {
            return getId() == 0 || near(primaries, new float[] {0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f}, 0.001f) && near(white, ILLUMINANT_D65, 0.001f) && min == 0 && max == 1 && curve != null
                && curve.near(((Rgb) get(Named.SRGB)).curve);
        }

        private static float area(float[] p) { return Math.abs(p[0] * (p[3] - p[5]) + p[2] * (p[5] - p[1]) + p[4] * (p[1] - p[3])) / 2; }
        /** More than most screens: nearly as much as the first colour television, and all of sRGB. */
        public boolean isWideGamut() { return min < 0 && max > 1 || area(primaries) / 0.1582f > 0.9f && around(primaries); }

        /** Whether the corners of sRGB are all within a triangle. */
        private static boolean around(float[] p) {
            float[] in = {0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f};
            for (int i = 0; i < 6; i += 2) {
                for (int k = 0; k < 6; k += 2) {
                    float x = p[k], y = p[k + 1], x2 = p[(k + 2) % 6], y2 = p[(k + 3) % 6];
                    if ((x2 - x) * (in[i + 1] - y) - (y2 - y) * (in[i] - x) < -1e-6f) return false;
                }
            }
            return true;
        }

        public float getMinValue(int part) { return min; }
        public float getMaxValue(int part) { return max; }
        public float[] toLinear(float r, float g, float b) { return toLinear(new float[] {r, g, b}); }
        public float[] toLinear(float[] v) { for (int i = 0; i < 3; i++) v[i] = (float) out.applyAsDouble(held(v[i])); return v; }
        public float[] fromLinear(float r, float g, float b) { return fromLinear(new float[] {r, g, b}); }
        public float[] fromLinear(float[] v) { for (int i = 0; i < 3; i++) v[i] = (float) held(in.applyAsDouble(v[i])); return v; }
        public float[] toXyz(float[] v) { return on(table, toLinear(v)); }
        public float[] fromXyz(float[] v) { return fromLinear(on(inverse, v)); }

        public boolean equals(Object other) {
            if (!super.equals(other)) return false;
            Rgb o = (Rgb) other;
            return min == o.min && max == o.max && Arrays.equals(white, o.white) && Arrays.equals(primaries, o.primaries) && (curve != null ? curve.equals(o.curve) : in.equals(o.in) && out.equals(o.out));
        }

        public int hashCode() { return 31 * super.hashCode() + Arrays.hashCode(primaries); }
    }
}
