// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

/** Nobody looks for addresses and numbers in what somebody writes. */
public interface TextClassifier {
    TextClassifier NO_OP = new TextClassifier() {};
}
