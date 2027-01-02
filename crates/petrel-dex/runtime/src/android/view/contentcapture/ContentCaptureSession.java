// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.contentcapture;

import android.view.View;
import android.view.ViewStructure;
import android.view.autofill.AutofillId;

/** Nobody reads along here, so no view ever has one of these. */
public abstract class ContentCaptureSession implements AutoCloseable {
    ContentCaptureSession() {}
    public final void destroy() {}
    public void close() {}
    public final void notifyViewAppeared(ViewStructure node) {}
    public final void notifyViewDisappeared(AutofillId id) {}
    public final void notifyViewsAppeared(java.util.List<ViewStructure> nodes) {}
    public final void notifyViewsDisappeared(AutofillId parent, long[] ids) {}
    public final void notifyViewTextChanged(AutofillId id, CharSequence text) {}
    public final ViewStructure newViewStructure(View view) { return null; }
    public final ViewStructure newVirtualViewStructure(AutofillId parent, long id) { return null; }
    public AutofillId newAutofillId(AutofillId parent, long id) { return AutofillId.create(new View(petrel.AppContext.app()), (int) id); }
}
