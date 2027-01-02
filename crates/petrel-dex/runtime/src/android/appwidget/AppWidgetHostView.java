// SPDX-License-Identifier: GPL-3.0-or-later
package android.appwidget;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

/** The place of one widget. */
public class AppWidgetHostView extends FrameLayout {
    private int id;
    private AppWidgetProviderInfo info;

    public AppWidgetHostView(Context context) { super(context); }
    public AppWidgetHostView(Context context, int in, int out) { super(context); }

    public void setAppWidget(int id, AppWidgetProviderInfo info) { this.id = id; this.info = info; }
    public int getAppWidgetId() { return id; }
    public AppWidgetProviderInfo getAppWidgetInfo() { return info; }
    public void setExecutor(java.util.concurrent.Executor executor) {}
    public void setOnLightBackground(boolean light) {}
    public void updateAppWidgetSize(Bundle options, int minWidth, int minHeight, int maxWidth, int maxHeight) {}
    public void updateAppWidgetOptions(Bundle options) {}

    public static Rect getDefaultPaddingForWidget(Context context, ComponentName name, Rect out) {
        if (out == null) return new Rect();
        out.setEmpty();
        return out;
    }

    public void updateAppWidget(RemoteViews views) {
        View content;
        try {
            content = views == null ? getDefaultView() : views.apply(getContext(), this);
        } catch (RuntimeException e) {
            content = getErrorView();
        }
        removeAllViews();
        prepareView(content);
        addView(content);
    }

    protected void prepareView(View view) {
        LayoutParams params = view.getLayoutParams() instanceof LayoutParams ? (LayoutParams) view.getLayoutParams() : new LayoutParams(-1, -1);
        params.gravity = Gravity.CENTER;
        view.setLayoutParams(params);
    }

    protected View getDefaultView() { return getErrorView(); }

    protected View getErrorView() {
        TextView text = new TextView(getContext());
        text.setText("This widget cannot be shown");
        text.setGravity(Gravity.CENTER);
        return text;
    }
}
