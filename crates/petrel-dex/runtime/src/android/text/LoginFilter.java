// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

@Deprecated
public abstract class LoginFilter implements InputFilter {
    private final boolean append;

    LoginFilter(boolean append) {
        this.append = append;
    }

    public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
        onStart();
        for (int i = 0; i < dstart; i++) if (!isAllowed(dest.charAt(i))) onInvalidCharacter(dest.charAt(i));
        SpannableStringBuilder out = null;
        int done = 0;
        for (int i = start; i < end; i++) {
            char c = source.charAt(i);
            if (isAllowed(c)) {
                done++;
                continue;
            }
            if (append) {
                done++;
            } else {
                if (out == null) out = new SpannableStringBuilder(source, start, end);
                out.delete(done, done + 1);
            }
            onInvalidCharacter(c);
        }
        for (int i = dend; i < dest.length(); i++) if (!isAllowed(dest.charAt(i))) onInvalidCharacter(dest.charAt(i));
        onStop();
        return out;
    }

    public void onStart() {}
    public void onInvalidCharacter(char c) {}
    public void onStop() {}
    public abstract boolean isAllowed(char c);

    private static boolean plain(char c) { return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }

    public static class UsernameFilterGMail extends LoginFilter {
        public UsernameFilterGMail() {
            super(false);
        }

        public UsernameFilterGMail(boolean append) {
            super(append);
        }

        public boolean isAllowed(char c) { return plain(c) || c == '.'; }
    }

    public static class UsernameFilterGeneric extends LoginFilter {
        public UsernameFilterGeneric() {
            super(false);
        }

        public UsernameFilterGeneric(boolean append) {
            super(append);
        }

        public boolean isAllowed(char c) { return plain(c) || " _-+.@".indexOf(c) >= 0; }
    }

    public static class PasswordFilterGMail extends LoginFilter {
        public PasswordFilterGMail() {
            super(false);
        }

        public PasswordFilterGMail(boolean append) {
            super(append);
        }

        public boolean isAllowed(char c) { return c >= 32 && c <= 127 || c >= 160 && c <= 255; }
    }
}
