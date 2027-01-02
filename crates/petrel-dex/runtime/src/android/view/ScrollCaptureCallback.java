// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;
import android.os.CancellationSignal;
import java.util.function.Consumer;

/** A view that can be photographed in its whole length. Pictures of the screen here show only what is on it, so nobody asks. */
public interface ScrollCaptureCallback {
    void onScrollCaptureSearch(CancellationSignal signal, Consumer<Rect> ready);
    void onScrollCaptureStart(ScrollCaptureSession session, CancellationSignal signal, Runnable ready);
    void onScrollCaptureImageRequest(ScrollCaptureSession session, CancellationSignal signal, Rect area, Consumer<Rect> done);
    void onScrollCaptureEnd(Runnable ready);
}
