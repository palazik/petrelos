// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;

/** The pictures that Android itself has, as we make them: by the names in `@petrel/…`. */
public final class Pictures {
    private static final String CIRCLE = "M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12Z";
    private static final String STAR = "M12 3.5L14.6 9L20.5 9.7L16.1 13.8L17.3 19.7L12 16.8L6.7 19.7L7.9 13.8L3.5 9.7L9.4 9Z";
    private static final String BACK = "M19 12H5M11 6L5 12L11 18", CLOSE = "M6 6L18 18M18 6L6 18", DOWN = "M6 9.5L12 15.5L18 9.5", UP = "M6 14.5L12 8.5L18 14.5";
    private static final String PLUS = "M12 5V19M5 12H19", MINUS = "M5 12H19", CHECK = "M5 12.5L10 17.5L19 7", TRASH = "M5 7H19M10 4H14M7 7L8 20H16L17 7M10.5 10.5V16.5M13.5 10.5V16.5";
    private static final String BATTERY = "M7 6H17V21H7ZM10 3.5H14", FLASH = "M13 3L6 13.5H12L11 21L18 10.5H12Z", LOCK = "M6 11H18V20H6ZM8.5 11V8A3.5 3.5 0 0 1 15.5 8V11";
    private static final String FAST = "M4 6L11 12L4 18ZM13 6L20 12L13 18Z", NEXT = "M6 6L14 12L6 18ZM18 6V18", PAUSE = "M8 5V19M16 5V19", PLAY = "M7 5L19 12L7 19Z";
    private static final String BEFORE = "M18 6L10 12L18 18ZM6 6V18", SLOW = "M20 6L13 12L20 18ZM11 6L4 12L11 18Z", ALERT = "M12 4L21 20H3ZM12 10V14.5M12 17.2V17.3";
    private static final String PHONE = "M6 4H9L10.5 8.5L8.5 10A11 11 0 0 0 14 15.5L15.5 13.5L20 15V18A2 2 0 0 1 18 20A14 14 0 0 1 4 6A2 2 0 0 1 6 4Z";
    private static final String MAIL = "M4 6H20V18H4ZM4 7L12 13L20 7", PIN = "M12 21C8 16.5 5.5 13.5 5.5 10A6.5 6.5 0 0 1 18.5 10C18.5 13.5 16 16.5 12 21ZM14.2 10A2.2 2.2 0 1 1 9.8 10A2.2 2.2 0 1 1 14.2 10Z";
    private static final String INFO = CIRCLE + "M12 11V16.5M12 7.6V7.7", HELP = CIRCLE + "M9.5 9.5A2.5 2.5 0 1 1 12 12.3V13.8M12 16.6V16.7", CLOCK = CIRCLE + "M12 7V12L15.5 14";
    private static final String POWER = "M12 3V11M7.5 6A8 8 0 1 0 16.5 6", SPEAKER = "M4 9.5H8L13 5.5V18.5L8 14.5H4Z", QUIET = SPEAKER + "M17 9.5L21 14.5M21 9.5L17 14.5";
    private static final String LOUD = SPEAKER + "M16 9.5A4 4 0 0 1 16 14.5M18.5 7A7.5 7.5 0 0 1 18.5 17", LIST = "M9 6H20M9 12H20M9 18H20M4.5 6H4.6M4.5 12H4.6M4.5 18H4.6";
    private static final String TURN = "M20 12A8 8 0 1 1 17.5 6.2M18 2.8V6.5H14.3", CAMERA = "M4 8H8L9.5 5.5H14.5L16 8H20V19H4ZM15.2 13.3A3.2 3.2 0 1 1 8.8 13.3A3.2 3.2 0 1 1 15.2 13.3Z";
    private static final String COMPASS = CIRCLE + "M15.5 8.5L13.5 13.5L8.5 15.5L10.5 10.5Z", CROP = "M7 3V17H21M3 7H17V21", DAYS = "M4 6H20V20H4ZM4 10.5H20M8.5 3.5V7M15.5 3.5V7";
    private static final String WAY = "M12 3L21 12L12 21L3 12ZM9.5 14V11.5H14.5M12.7 9.5L14.7 11.5L12.7 13.5", EDIT = "M4 20L5 15.5L16 4.5L19.5 8L8.5 19ZM14 6.5L17.5 10";
    private static final String GALLERY = "M4 5H20V19H4ZM4 16L9 11L13.5 15.5L16 13L20 17M15.5 9H15.6", SLIDERS = "M4 8H12M16 8H20M4 16H8M12 16H20M16 8A2 2 0 1 1 12 8A2 2 0 1 1 16 8ZM12 16A2 2 0 1 1 8 16A2 2 0 1 1 12 16Z";
    private static final String MORE = "M12 5.5V5.6M12 12V12.1M12 18.5V18.6", HERE = "M18 12A6 6 0 1 1 6 12A6 6 0 1 1 18 12ZM12 3V6M12 18V21M3 12H6M18 12H21M12 12V12.1", MARK = "M7 4H17V20L12 16L7 20Z";
    private static final String FLAG = "M6 21V4H18L15.5 8L18 12H6", UNDO = "M9 5L4.5 9.5L9 14M4.5 9.5H14.5A5 5 0 0 1 14.5 19.5H9", SAVE = "M4 4H16L20 8V20H4ZM8 4V9H15V4M8 20V14H16V20";
    private static final String SEARCH = "M16.5 10.5A6 6 0 1 1 4.5 10.5A6 6 0 1 1 16.5 10.5ZM15 15L20 20", SEND = "M4 4.5L20.5 12L4 19.5L6.5 12ZM6.5 12H13";
    private static final String SHARE = "M19.3 5.5A2.3 2.3 0 1 1 14.7 5.5A2.3 2.3 0 1 1 19.3 5.5ZM8.8 12A2.3 2.3 0 1 1 4.2 12A2.3 2.3 0 1 1 8.8 12ZM19.3 18.5A2.3 2.3 0 1 1 14.7 18.5A2.3 2.3 0 1 1 19.3 18.5ZM8.5 10.8L15 6.7M8.5 13.2L15 17.3";
    private static final String SHOW = "M4 5H20V17H4ZM10.5 8.5V13.5L14.5 11ZM9 20.5H15", UPLOAD = "M12 16V5M7.5 9.5L12 5L16.5 9.5M5 19.5H19", DOWNLOAD = "M12 4.5V15.5M7.5 11L12 15.5L16.5 11M5 19.5H19";
    private static final String EYE = "M2.5 12C6 6.5 18 6.5 21.5 12C18 17.5 6 17.5 2.5 12ZM14.8 12A2.8 2.8 0 1 1 9.2 12A2.8 2.8 0 1 1 14.8 12Z", ZOOM = SEARCH + "M10.5 8V13M8 10.5H13";
    private static final String BELL = "M6 17V11A6 6 0 0 1 18 11V17L19.5 18.5H4.5ZM10.5 21H13.5", SYNC = "M19.5 11A7.6 7.6 0 0 0 6 7M4.5 13A7.6 7.6 0 0 0 18 17M6 3.5V7H9.5M18 20.5V17H14.5";
    private static final String CARD = "M7 3.5H14L18 7.5V20.5H7ZM10.5 6.5V9M13.5 7.5V9", CHAT = "M4 5H20V16H11L7 20V16H4Z", TOOTH = "M7 7.5L17 16.5L12 21V3L17 7.5L7 16.5";
    private static final String HEADSET = "M4 15V12A8 8 0 0 1 20 12V15M4 14H7.5V20H4ZM16.5 14H20V20H16.5Z", VOICE = "M10.5 12A3.5 3.5 0 1 1 3.5 12A3.5 3.5 0 1 1 10.5 12ZM20.5 12A3.5 3.5 0 1 1 13.5 12A3.5 3.5 0 1 1 20.5 12ZM7 15.5H17";
    private static final String IN = "M18 6L6 18M6 9V18H15", OUT = "M6 18L18 6M9 6H18V15", MISSED = "M3 8L12 16L21 8M21 14V8H15", PERSON = "M16 8A4 4 0 1 1 8 8A4 4 0 1 1 16 8ZM4.5 20C5.5 14.5 18.5 14.5 19.5 20";
    private static final String MIC = "M12 3.5A3 3 0 0 1 15 6.5V11.5A3 3 0 0 1 9 11.5V6.5A3 3 0 0 1 12 3.5ZM5.5 11.5A6.5 6.5 0 0 0 18.5 11.5M12 18V21";
    private static final String LETTERS = "M4.5 18L8 6L11.5 18M5.7 14H10.3M14 6H20L14 18H20", SIZES = "M5 6H19M5 12H15M5 18H11", BIRD = "M3 13C6.5 7.5 10.5 9.5 12 13.5C13.5 9.5 17.5 7.5 21 13";
    private static final String SHIELD = "M12 3.5L19 6.5V12C19 16.5 16 19.5 12 21C8 19.5 5 16.5 5 12V6.5ZM9 12L11.3 14.3L15.2 9.8";

    private Pictures() {}

    public static Drawable make(String name, Resources res, Resources.Theme theme) {
        if (name.startsWith("@petrel/")) name = name.substring(8);
        Kit kit = new Kit(res, theme);
        if (name.startsWith("picture/")) return kit.numbered(Integer.parseInt(name.substring(8)));
        Drawable out = kit.named(name);
        if (out == null) throw new Resources.NotFoundException("Drawable @petrel/" + name);
        return out;
    }

    /** The colours and sizes that all of them are made with. */
    private static final class Kit {
        final float density;
        final Resources.Theme theme;

        Kit(Resources res, Resources.Theme theme) {
            density = res.getDisplayMetrics().density;
            this.theme = theme;
        }

        int color(int attribute, int or) {
            if (theme == null) return or;
            TypedArray a = theme.obtainStyledAttributes(new int[] {attribute});
            try {
                return a.getColor(0, or);
            } catch (RuntimeException e) {
                return or;
            } finally {
                a.recycle();
            }
        }

        int accent() { return color(android.R.attr.colorAccent, 0xff2f7f86); }
        int plain() { return color(android.R.attr.colorControlNormal, 0xff5c6370); }
        int soft() { return color(android.R.attr.colorControlHighlight, 0x1f000000); }
        int px(float points) { return Math.round(points * density); }
        Sign sign(String lines) { return new Sign(lines, plain(), 24, density, false); }
        static int part(int color, float part) { return color & 0xffffff | Math.round((color >>> 24) * part) << 24; }

        GradientDrawable box(int color, float corner) {
            GradientDrawable out = new GradientDrawable();
            out.setColor(color);
            out.setCornerRadius(corner * density);
            return out;
        }

        Drawable line() {
            GradientDrawable out = box(soft(), 0);
            out.setSize(Math.max(1, (int) density), Math.max(1, (int) density));
            return out;
        }

        Drawable panel(float corner) { return box(color(android.R.attr.panelColorBackground, 0xffffffff), corner); }

        /** Something that lights up where it is touched. */
        Drawable touched(Drawable over) { return new RippleDrawable(ColorStateList.valueOf(soft()), over, over != null ? null : new Touch(density)); }

        Drawable field() {
            StateListDrawable out = new StateListDrawable();
            int[][] states = {{-android.R.attr.state_enabled}, {android.R.attr.state_focused}, {}};
            for (int i = 0; i < 3; i++) {
                GradientDrawable one = box(part(plain(), i == 0 ? 0.03f : 0.07f), 12);
                one.setStroke(px(i == 1 ? 1.6f : 1), i == 1 ? accent() : part(plain(), i == 0 ? 0.15f : 0.35f));
                one.setPadding(px(12), px(10), px(12), px(10));
                out.addState(states[i], new InsetDrawable(one, px(2), px(3), px(2), px(3)));
            }
            return out;
        }

        Drawable button() {
            StateListDrawable out = new StateListDrawable();
            int color = color(android.R.attr.colorButtonNormal, 0xffe1e7f0);
            for (int i = 0; i < 2; i++) {
                GradientDrawable one = box(i == 0 ? part(color, 0.5f) : color, 12);
                one.setPadding(px(14), px(6), px(14), px(6));
                out.addState(i == 0 ? new int[] {-android.R.attr.state_enabled} : new int[0], one);
            }
            // Apps put buttons next to each other and count on some room around the picture.
            return new InsetDrawable(touched(out), px(3), px(4), px(3), px(4));
        }

        /** With an arrow that says that there is more to choose from. */
        Drawable spinner() {
            LayerDrawable out = new LayerDrawable(new Drawable[] {box(part(plain(), 0.07f), 12), sign(DOWN)});
            out.setLayerSize(1, px(20), px(20));
            out.setLayerGravity(1, Gravity.END | Gravity.CENTER_VERTICAL);
            out.setLayerInsetRelative(1, 0, 0, px(10), 0);
            out.setPaddingRelative(px(12), px(8), px(36), px(8));
            return touched(out);
        }

        Drawable bar() {
            int[] ids = {android.R.id.background, android.R.id.secondaryProgress, android.R.id.progress};
            Drawable[] parts = {box(part(plain(), 0.2f), 2), new ClipDrawable(box(part(accent(), 0.35f), 2), Gravity.START, ClipDrawable.HORIZONTAL),
                new ClipDrawable(box(accent(), 2), Gravity.START, ClipDrawable.HORIZONTAL)};
            LayerDrawable out = new LayerDrawable(parts);
            for (int i = 0; i < 3; i++) {
                out.setId(i, ids[i]);
                out.setLayerHeight(i, px(4));
                out.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
            }
            return out;
        }

        Drawable named(String name) {
            switch (name) {
                case "pressed": return touched(null);
                case "chosen": {
                    StateListDrawable out = new StateListDrawable();
                    out.addState(new int[] {android.R.attr.state_activated}, new ColorDrawable(part(accent(), 0.2f)));
                    out.addState(new int[0], new ColorDrawable(0));
                    return out;
                }
                case "radio": return new Choice(true, plain(), accent(), density, 0);
                case "check": return new Choice(false, plain(), accent(), density, 0);
                case "edit": return field();
                case "button": return button();
                case "spinner": return spinner();
                case "divider": return line();
                case "nothing": return new ColorDrawable(0);
                case "back": return sign(BACK).mirrored();
                case "close": return sign(CLOSE);
                case "cursor": {
                    GradientDrawable out = box(accent(), 1);
                    out.setSize(px(2), px(16));
                    return out;
                }
                case "dialog": return new InsetDrawable(panel(20), px(16));
                case "panel": return panel(16);
                case "progress": return bar();
                case "wait": return new Waiting(true, accent(), 48, density);
                case "wait-bar": return new Waiting(false, accent(), 0, density);
                default: return null;
            }
        }

        private Drawable star(boolean full, float size) { return new Sign(STAR, full ? accent() : plain(), size, density, full); }

        /** Whether somebody is there. */
        private Drawable dot(int color) {
            GradientDrawable out = box(color, 0);
            out.setShape(GradientDrawable.OVAL);
            out.setSize(px(12), px(12));
            return out;
        }

        private Drawable stripe(boolean on) {
            GradientDrawable out = box(on ? accent() : part(plain(), 0.3f), 2);
            out.setSize(px(24), px(4));
            return out;
        }

        Drawable numbered(int number) {
            switch (number) {
                case 0x00: case 0x01: case 0x11: case 0xb2: case 0xb3: return named("dialog");
                case 0x02: return sign(DOWN);
                case 0x03: return sign(UP);
                case 0x04: case 0x05: case 0x17: return button();
                case 0x06: case 0x70: return spinner();
                case 0x07: return sign(MINUS);
                case 0x08: case 0x2b: case 0x33: return sign(PLUS);
                case 0x09: return named("radio");
                case 0x0a: {
                    StateListDrawable out = new StateListDrawable();
                    out.addState(new int[] {android.R.attr.state_checked}, star(true, 32));
                    out.addState(new int[0], star(false, 32));
                    return out;
                }
                case 0x0b: case 0x73: return star(false, 32);
                case 0x0c: case 0x72: return star(true, 32);
                case 0x74: return star(true, 20);
                case 0x75: return star(false, 20);
                case 0x0d: return stripe(true);
                case 0x0e: return stripe(false);
                case 0x0f: return new Choice(false, plain(), accent(), density, -1);
                case 0x10: return new Choice(false, plain(), accent(), density, 1);
                case 0x6e: return new Choice(true, plain(), accent(), density, -1);
                case 0x6f: return new Choice(true, plain(), accent(), density, 1);
                case 0x12: case 0x13: case 0x14: case 0x15: return line();
                case 0x16: case 0x18: case 0x19: return field();
                case 0x1a: case 0x1b: case 0x63: case 0x64: case 0x71: case 0x1c: case 0x66: case 0x97: return panel(16);
                case 0x62: case 0x65: case 0x8b: case 0x8c: return touched(null);
                case 0x6c: return bar();
                case 0x6d: return named("wait-bar");
                case 0x67: case 0xac: case 0xaf: return dot(0xffe0a030);
                case 0x68: case 0xad: case 0xb0: return dot(0xffc0392b);
                case 0x69: case 0x6a: return dot(part(plain(), 0.5f));
                case 0x6b: case 0xae: case 0xb1: return dot(0xff3f9d5a);
                case 0x95: case 0x9a: case 0xa5: case 0xa6: return new ColorDrawable(color(android.R.attr.colorPrimary, 0xfff1f3f6));
                case 0x96: {
                    GradientDrawable out = box(0xf02a2d33, 20);
                    out.setPadding(px(18), px(10), px(18), px(10));
                    return out;
                }
                case 0x98: return new ColorDrawable(0xff101113);
                case 0x99: return new ColorDrawable(0xfff6f7f9);
                case 0xa9: return new ColorDrawable(0xc0101113);
                case 0xaa: return new ColorDrawable(0xc0f6f7f9);
                case 0x93: {
                    LayerDrawable out = new LayerDrawable(new Drawable[] {box(accent(), 12), new Sign(BIRD, 0xffffffff, 48, density, false)});
                    out.setLayerInset(1, px(6), px(6), px(6), px(6));
                    out.setLayerSize(0, px(48), px(48));
                    return out;
                }
                case 0x7c: case 0x5f: return sign(SYNC);
                default: {
                    String lines = lines(number);
                    return number >= 0x76 && number <= 0x92 || number >= 0xa7 && number <= 0xab ? new Sign(lines, 0xffffffff, 24, density, false) : sign(lines);
                }
            }
        }

        private static String lines(int number) {
            switch (number) {
                case 0x1d: case 0x3c: return TRASH;
                case 0x1e: return FLASH;
                case 0x1f: case 0x2f: case 0x5c: case 0x61: return LOCK;
                case 0x20: return BATTERY;
                case 0x21: return FAST;
                case 0x22: return NEXT;
                case 0x23: return PAUSE;
                case 0x24: return PLAY;
                case 0x25: return BEFORE;
                case 0x26: return SLOW;
                case 0x27: case 0x78: case 0x8a: return ALERT;
                case 0x28: case 0x36: case 0x84: case 0x8d: case 0xa7: return PHONE;
                case 0x29: case 0x8f: return MAIL;
                case 0x2a: case 0x43: return PIN;
                case 0x2c: case 0x38: case 0x5a: return CLOSE;
                case 0x2d: return DOWN;
                case 0x2e: case 0x4a: return CLOCK;
                case 0x30: return POWER;
                case 0x31: case 0x76: return QUIET;
                case 0x32: case 0x87: return LOUD;
                case 0x34: return LIST;
                case 0x37: return CAMERA;
                case 0x39: return COMPASS;
                case 0x3a: return CROP;
                case 0x3b: case 0x44: case 0x46: case 0x54: case 0x58: return DAYS;
                case 0x3d: return WAY;
                case 0x3e: return EDIT;
                case 0x3f: return GALLERY;
                case 0x40: return HELP;
                case 0x41: case 0x9b: case 0xb4: return INFO;
                case 0x42: case 0x49: return SLIDERS;
                case 0x45: case 0x79: return MORE;
                case 0x47: return HERE;
                case 0x48: return MARK;
                case 0x4b: return FLAG;
                case 0x4c: return UNDO;
                case 0x35: case 0x4d: return TURN;
                case 0x4e: return SAVE;
                case 0x4f: case 0x60: return SEARCH;
                case 0x50: return SEND;
                case 0x51: return CHECK;
                case 0x52: return SHARE;
                case 0x53: case 0x56: return SHOW;
                case 0x55: case 0x88: case 0x89: return UPLOAD;
                case 0x57: return EYE;
                case 0x59: return ZOOM;
                case 0x5b: case 0x5e: return BELL;
                case 0x5d: case 0x7a: case 0x7b: case 0xab: return CARD;
                case 0x77: case 0x8e: return CHAT;
                case 0x7d: return SYNC;
                case 0x7e: return VOICE;
                case 0x7f: case 0x91: return MISSED;
                case 0x80: return TOOTH;
                case 0x81: case 0x82: return DOWNLOAD;
                case 0x83: return HEADSET;
                case 0x85: case 0x92: return OUT;
                case 0x86: case 0xa8: return PAUSE;
                case 0x90: return IN;
                case 0x94: return PERSON;
                case 0x9c: return LETTERS;
                case 0x9d: return SIZES;
                case 0xa4: return MIC;
                case 0xb5: return SHIELD;
                default: return INFO;
            }
        }
    }
}
