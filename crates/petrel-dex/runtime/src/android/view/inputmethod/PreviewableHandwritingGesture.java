// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

/** One that an editor can show before it is done. */
public abstract class PreviewableHandwritingGesture extends HandwritingGesture {
    PreviewableHandwritingGesture(int type, String text) { super(type, text); }
}
