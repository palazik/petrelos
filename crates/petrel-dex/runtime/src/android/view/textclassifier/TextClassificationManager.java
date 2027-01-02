// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

public final class TextClassificationManager {
    private TextClassifier own = TextClassifier.NO_OP;

    public TextClassifier getTextClassifier() { return own; }
    public void setTextClassifier(TextClassifier one) { own = one == null ? TextClassifier.NO_OP : one; }

    /** The same classifier, until somebody has destroyed it. */
    public TextClassifier createTextClassificationSession(TextClassificationContext context) {
        java.util.Objects.requireNonNull(context);
        TextClassifier inner = own;
        return new TextClassifier() {
            private boolean over;
            private void check() { if (over) throw new IllegalStateException("This TextClassification session has been destroyed"); }
            public TextSelection suggestSelection(TextSelection.Request request) { check(); return inner.suggestSelection(request); }
            public TextClassification classifyText(TextClassification.Request request) { check(); return inner.classifyText(request); }
            public void destroy() { over = true; }
            public boolean isDestroyed() { return over; }
        };
    }
}
