// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Parcelable;
import android.view.View;
import java.util.List;
import java.util.Map;

public abstract class SharedElementCallback {
    public interface OnSharedElementsReadyListener {
        void onSharedElementsReady();
    }

    public void onSharedElementStart(List<String> names, List<View> views, List<View> snapshots) {}
    public void onSharedElementEnd(List<String> names, List<View> views, List<View> snapshots) {}
    public void onRejectSharedElements(List<View> rejected) {}
    public void onMapSharedElements(List<String> names, Map<String, View> views) {}
    public Parcelable onCaptureSharedElementSnapshot(View view, Matrix matrix, RectF bounds) { return null; }
    public View onCreateSnapshotView(Context context, Parcelable snapshot) { return null; }
    public void onSharedElementsArrived(List<String> names, List<View> views, OnSharedElementsReadyListener listener) { listener.onSharedElementsReady(); }
}
