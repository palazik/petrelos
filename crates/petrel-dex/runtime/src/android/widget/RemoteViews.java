// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Log;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** A layout and a list of things to do with it. */
public class RemoteViews implements Parcelable, LayoutInflater.Filter {
    /** Marks the views that other apps may use in such a layout. */
    @Target({ElementType.TYPE})
    @Retention(RetentionPolicy.RUNTIME)
    public @interface RemoteView {
    }

    public static class ActionException extends RuntimeException {
        public ActionException(Exception ex) { super(ex); }
        public ActionException(String message) { super(message); }
    }

    public interface InteractionHandler {
        boolean onInteraction(View view, PendingIntent pendingIntent, RemoteResponse response);
    }

    /** What happens at a touch: something to send, perhaps with more to tell. */
    public static class RemoteResponse {
        private PendingIntent pending;
        private Intent more;

        public static RemoteResponse fromPendingIntent(PendingIntent pendingIntent) {
            RemoteResponse out = new RemoteResponse();
            out.pending = pendingIntent;
            return out;
        }

        public static RemoteResponse fromFillInIntent(Intent fillIntent) {
            RemoteResponse out = new RemoteResponse();
            out.more = fillIntent;
            return out;
        }

        public RemoteResponse addSharedElement(int viewId, String sharedElementName) { return this; }
    }

    /** The things of a list, made beforehand. */
    public static final class RemoteCollectionItems implements Parcelable {
        private final long[] ids;
        private final RemoteViews[] views;
        private final boolean stable;
        private final int types;

        private RemoteCollectionItems(long[] ids, RemoteViews[] views, boolean stable, int types) {
            this.ids = ids;
            this.views = views;
            this.stable = stable;
            this.types = types;
        }

        public int getItemCount() { return ids.length; }
        public long getItemId(int position) { return ids[position]; }
        public RemoteViews getItemView(int position) { return views[position]; }
        public boolean hasStableIds() { return stable; }
        public int getViewTypeCount() { return types; }
        @Override public int describeContents() { return 0; }

        @Override public void writeToParcel(Parcel dest, int flags) {
            dest.writeLongArray(ids);
            dest.writeTypedArray(views, flags);
            dest.writeInt(stable ? 1 : 0);
            dest.writeInt(types);
        }

        public static final Creator<RemoteCollectionItems> CREATOR = new Creator<RemoteCollectionItems>() {
            @Override public RemoteCollectionItems createFromParcel(Parcel in) {
                return new RemoteCollectionItems(in.createLongArray(), in.createTypedArray(RemoteViews.CREATOR), in.readInt() != 0, in.readInt());
            }

            @Override public RemoteCollectionItems[] newArray(int size) { return new RemoteCollectionItems[size]; }
        };

        public static final class Builder {
            private final ArrayList<Long> ids = new ArrayList<>();
            private final ArrayList<RemoteViews> views = new ArrayList<>();
            private boolean stable;
            private int types;

            public Builder addItem(long id, RemoteViews view) {
                ids.add(id);
                views.add(view);
                return this;
            }

            public Builder setHasStableIds(boolean hasStableIds) { stable = hasStableIds; return this; }
            public Builder setViewTypeCount(int viewTypeCount) { types = viewTypeCount; return this; }

            public RemoteCollectionItems build() {
                long[] all = new long[ids.size()];
                ArrayList<Integer> kinds = new ArrayList<>();
                for (int i = 0; i < all.length; i++) {
                    all[i] = ids.get(i);
                    if (!kinds.contains(views.get(i).layout)) kinds.add(views.get(i).layout);
                }
                return new RemoteCollectionItems(all, views.toArray(new RemoteViews[0]), stable, Math.max(1, Math.max(types, kinds.size())));
            }
        }
    }

    public static final String EXTRA_CHECKED = "android.widget.extra.CHECKED", EXTRA_SHARED_ELEMENT_BOUNDS = "android.widget.extra.SHARED_ELEMENT_BOUNDS";
    public static final int MARGIN_LEFT = 0, MARGIN_TOP = 1, MARGIN_RIGHT = 2, MARGIN_BOTTOM = 3, MARGIN_START = 4, MARGIN_END = 5;

    /** Keys for tags on the views, outside of what an app has. */
    private static final int LAYOUT = 0x7e0f0001, TEMPLATE = 0x7e0f0002, MORE = 0x7e0f0003;

    /** One step: which view, what, and with which values. All of them can be written into a parcel. */
    private static final class Step {
        final int view;
        final String what;
        final Object[] with;

        Step(int view, String what, Object... with) {
            this.view = view;
            this.what = what;
            this.with = with;
        }
    }

    private static final HashMap<String, Class<?>> KINDS = new HashMap<>();
    static {
        for (Class<?> one : new Class<?>[] {boolean.class, byte.class, short.class, int.class, long.class, float.class, double.class, char.class,
                String.class, CharSequence.class, Uri.class, Bitmap.class, Bundle.class, Intent.class, Icon.class, ColorStateList.class, BlendMode.class}) {
            KINDS.put(one.getSimpleName(), one);
        }
    }

    private String pack;
    private int layout, root = View.NO_ID, light;
    private RemoteViews wide;
    private ArrayList<SizeF> sizes;
    private ArrayList<RemoteViews> sized;
    private final ArrayList<Step> steps = new ArrayList<>();

    public RemoteViews(String packageName, int layoutId) {
        pack = packageName;
        layout = layoutId;
    }

    public RemoteViews(String packageName, int layoutId, int viewId) {
        this(packageName, layoutId);
        root = viewId;
    }

    protected RemoteViews(ApplicationInfo application, int layoutId) { this(application.packageName, layoutId); }

    /** One for the phone held sideways and one for upright. */
    public RemoteViews(RemoteViews landscape, RemoteViews portrait) {
        this(portrait);
        wide = landscape;
    }

    public RemoteViews(Map<SizeF, RemoteViews> remoteViews) {
        if (remoteViews.isEmpty()) throw new IllegalArgumentException("Trying to set an empty map of sizes");
        sizes = new ArrayList<>(remoteViews.keySet());
        sized = new ArrayList<>();
        int smallest = 0;
        for (int i = 0; i < sizes.size(); i++) {
            sized.add(remoteViews.get(sizes.get(i)));
            if (area(sizes.get(i)) < area(sizes.get(smallest))) smallest = i;
        }
        take(sized.get(smallest));
    }

    public RemoteViews(RemoteViews src) {
        take(src);
        wide = src.wide;
        sizes = src.sizes;
        sized = src.sized;
    }

    private void take(RemoteViews from) {
        pack = from.pack;
        layout = from.layout;
        root = from.root;
        light = from.light;
        steps.addAll(from.steps);
    }

    private static float area(SizeF size) { return size.getWidth() * size.getHeight(); }

    public RemoteViews(Parcel parcel) {
        pack = parcel.readString();
        layout = parcel.readInt();
        root = parcel.readInt();
        light = parcel.readInt();
        for (int i = parcel.readInt(); i > 0; i--) {
            int view = parcel.readInt();
            String what = parcel.readString();
            Object[] with = new Object[parcel.readInt()];
            for (int j = 0; j < with.length; j++) with[j] = parcel.readValue(RemoteViews.class.getClassLoader());
            steps.add(new Step(view, what, with));
        }
        if (parcel.readInt() != 0) wide = new RemoteViews(parcel);
        int count = parcel.readInt();
        if (count == 0) return;
        sizes = new ArrayList<>();
        sized = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            sizes.add(new SizeF(parcel.readFloat(), parcel.readFloat()));
            sized.add(new RemoteViews(parcel));
        }
    }

    public static final Creator<RemoteViews> CREATOR = new Creator<RemoteViews>() {
        @Override public RemoteViews createFromParcel(Parcel parcel) { return new RemoteViews(parcel); }
        @Override public RemoteViews[] newArray(int size) { return new RemoteViews[size]; }
    };

    @Override public int describeContents() { return 0; }

    @Override public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(pack);
        dest.writeInt(layout);
        dest.writeInt(root);
        dest.writeInt(light);
        dest.writeInt(steps.size());
        for (Step one : steps) {
            dest.writeInt(one.view);
            dest.writeString(one.what);
            dest.writeInt(one.with.length);
            for (Object value : one.with) dest.writeValue(value);
        }
        dest.writeInt(wide != null ? 1 : 0);
        if (wide != null) wide.writeToParcel(dest, flags);
        dest.writeInt(sizes == null ? 0 : sizes.size());
        if (sizes == null) return;
        for (int i = 0; i < sizes.size(); i++) {
            dest.writeFloat(sizes.get(i).getWidth());
            dest.writeFloat(sizes.get(i).getHeight());
            sized.get(i).writeToParcel(dest, flags);
        }
    }

    @Override public RemoteViews clone() { return new RemoteViews(this); }
    public String getPackage() { return pack; }
    public int getLayoutId() { return layout; }
    public int getViewId() { return root; }

    private void add(int view, String what, Object... with) { steps.add(new Step(view, what, with)); }

    // ---- What apps ask for

    public void addView(int viewId, RemoteViews nestedView) { add(viewId, ":add", nestedView, -1); }
    public void addView(int viewId, RemoteViews nestedView, int index) { add(viewId, ":add", nestedView, index); }
    public void addStableView(int viewId, RemoteViews nestedView, int stableId) { addView(viewId, nestedView); }
    public void removeAllViews(int viewId) { add(viewId, ":clear"); }
    public void removeAllViewsExceptId(int viewId, int viewIdToKeep) { add(viewId, ":clearBut", viewIdToKeep); }
    public void removeFromParent(int viewId) { add(viewId, ":remove"); }
    public void showNext(int viewId) { add(viewId, ":next"); }
    public void showPrevious(int viewId) { add(viewId, ":previous"); }
    public void setDisplayedChild(int viewId, int childIndex) { setInt(viewId, "setDisplayedChild", childIndex); }
    public void setViewVisibility(int viewId, int visibility) { setInt(viewId, "setVisibility", visibility); }
    public void setTextViewText(int viewId, CharSequence text) { setCharSequence(viewId, "setText", text); }
    public void setTextViewTextSize(int viewId, int units, float size) { add(viewId, ":textSize", units, size); }
    public void setTextViewCompoundDrawables(int viewId, int left, int top, int right, int bottom) { add(viewId, ":sides", left, top, right, bottom); }
    public void setTextViewCompoundDrawablesRelative(int viewId, int start, int top, int end, int bottom) { add(viewId, ":sides", start, top, end, bottom); }
    public void setTextViewCompoundDrawables(int viewId, Icon left, Icon top, Icon right, Icon bottom) { add(viewId, ":icons", left, top, right, bottom); }
    public void setTextViewCompoundDrawablesRelative(int viewId, Icon start, Icon top, Icon end, Icon bottom) { add(viewId, ":icons", start, top, end, bottom); }
    public void setImageViewResource(int viewId, int srcId) { setInt(viewId, "setImageResource", srcId); }
    public void setImageViewUri(int viewId, Uri uri) { setUri(viewId, "setImageURI", uri); }
    public void setImageViewBitmap(int viewId, Bitmap bitmap) { setBitmap(viewId, "setImageBitmap", bitmap); }
    public void setImageViewIcon(int viewId, Icon icon) { setIcon(viewId, "setImageIcon", icon); }
    public void setEmptyView(int viewId, int emptyViewId) { add(viewId, ":empty", emptyViewId); }

    public void setChronometer(int viewId, long base, String format, boolean started) {
        setLong(viewId, "setBase", base);
        setString(viewId, "setFormat", format);
        setBoolean(viewId, "setStarted", started);
    }

    public void setChronometerCountDown(int viewId, boolean isCountDown) { setBoolean(viewId, "setCountDown", isCountDown); }

    public void setProgressBar(int viewId, int max, int progress, boolean indeterminate) {
        setBoolean(viewId, "setIndeterminate", indeterminate);
        if (indeterminate) return;
        setInt(viewId, "setMax", max);
        setInt(viewId, "setProgress", progress);
    }

    public void setOnClickPendingIntent(int viewId, PendingIntent pendingIntent) { add(viewId, ":click", pendingIntent, null); }
    public void setOnClickResponse(int viewId, RemoteResponse response) { add(viewId, ":click", response.pending, response.more); }
    public void setPendingIntentTemplate(int viewId, PendingIntent pendingIntentTemplate) { add(viewId, ":template", pendingIntentTemplate); }
    public void setOnClickFillInIntent(int viewId, Intent fillInIntent) { add(viewId, ":click", null, fillInIntent); }
    public void setOnCheckedChangeResponse(int viewId, RemoteResponse response) { add(viewId, ":checked", response.pending, response.more); }

    public void setDrawableTint(int viewId, boolean targetBackground, int colorFilter, PorterDuff.Mode mode) {
        add(viewId, ":tint", targetBackground, colorFilter, mode.name());
    }

    public void setProgressTintList(int viewId, ColorStateList tint) { setColorStateList(viewId, "setProgressTintList", tint); }
    public void setProgressBackgroundTintList(int viewId, ColorStateList tint) { setColorStateList(viewId, "setProgressBackgroundTintList", tint); }
    public void setProgressIndeterminateTintList(int viewId, ColorStateList tint) { setColorStateList(viewId, "setIndeterminateTintList", tint); }
    public void setTextColor(int viewId, int color) { setInt(viewId, "setTextColor", color); }
    public void setTextColor(int viewId, ColorStateList colors) { setColorStateList(viewId, "setTextColor", colors); }

    /** A list that a service fills stays empty: nobody here asks that service. */
    public void setRemoteAdapter(int viewId, Intent intent) {}
    public void setRemoteAdapter(int appWidgetId, int viewId, Intent intent) {}
    public void setRemoteAdapter(int viewId, RemoteCollectionItems items) { add(viewId, ":items", items); }

    public void setRemoteAdapter(int viewId, ArrayList<RemoteViews> list, int viewTypeCount) {
        RemoteCollectionItems.Builder all = new RemoteCollectionItems.Builder().setViewTypeCount(viewTypeCount);
        for (int i = 0; i < list.size(); i++) all.addItem(i, list.get(i));
        setRemoteAdapter(viewId, all.build());
    }

    public void setScrollPosition(int viewId, int position) { setInt(viewId, "smoothScrollToPosition", position); }
    public void setRelativeScrollPosition(int viewId, int offset) { setInt(viewId, "smoothScrollByOffset", offset); }
    public void setViewPadding(int viewId, int left, int top, int right, int bottom) { add(viewId, ":padding", left, top, right, bottom); }
    public void setViewLayoutMargin(int viewId, int type, float value, int units) { add(viewId, ":margin", type, value, units); }
    public void setViewLayoutMarginDimen(int viewId, int type, int dimen) { add(viewId, ":marginDimen", type, dimen); }
    public void setViewLayoutWidth(int viewId, float width, int units) { add(viewId, ":size", true, width, units); }
    public void setViewLayoutWidthDimen(int viewId, int widthDimen) { add(viewId, ":sizeDimen", true, widthDimen); }
    public void setViewLayoutHeight(int viewId, float height, int units) { add(viewId, ":size", false, height, units); }
    public void setViewLayoutHeightDimen(int viewId, int heightDimen) { add(viewId, ":sizeDimen", false, heightDimen); }

    private void call(int viewId, String method, Class<?> kind, Object value) { add(viewId, method, kind.getSimpleName(), value); }

    public void setBoolean(int viewId, String methodName, boolean value) { call(viewId, methodName, boolean.class, value); }
    public void setByte(int viewId, String methodName, byte value) { call(viewId, methodName, byte.class, value); }
    public void setShort(int viewId, String methodName, short value) { call(viewId, methodName, short.class, value); }
    public void setInt(int viewId, String methodName, int value) { call(viewId, methodName, int.class, value); }
    public void setLong(int viewId, String methodName, long value) { call(viewId, methodName, long.class, value); }
    public void setFloat(int viewId, String methodName, float value) { call(viewId, methodName, float.class, value); }
    public void setDouble(int viewId, String methodName, double value) { call(viewId, methodName, double.class, value); }
    public void setChar(int viewId, String methodName, char value) { call(viewId, methodName, char.class, String.valueOf(value)); }
    public void setString(int viewId, String methodName, String value) { call(viewId, methodName, String.class, value); }
    public void setCharSequence(int viewId, String methodName, CharSequence value) { call(viewId, methodName, CharSequence.class, value); }
    public void setUri(int viewId, String methodName, Uri value) { call(viewId, methodName, Uri.class, value); }
    public void setBitmap(int viewId, String methodName, Bitmap value) { call(viewId, methodName, Bitmap.class, value); }
    public void setBundle(int viewId, String methodName, Bundle value) { call(viewId, methodName, Bundle.class, value); }
    public void setIntent(int viewId, String methodName, Intent value) { call(viewId, methodName, Intent.class, value); }
    public void setIcon(int viewId, String methodName, Icon value) { call(viewId, methodName, Icon.class, value); }
    public void setIcon(int viewId, String methodName, Icon notNight, Icon night) { setIcon(viewId, methodName, petrel.Host.dark() ? night : notNight); }
    public void setColorStateList(int viewId, String methodName, ColorStateList value) { call(viewId, methodName, ColorStateList.class, value); }

    public void setColorStateList(int viewId, String methodName, ColorStateList notNight, ColorStateList night) {
        setColorStateList(viewId, methodName, petrel.Host.dark() ? night : notNight);
    }

    public void setColorInt(int viewId, String methodName, int notNight, int night) { setInt(viewId, methodName, petrel.Host.dark() ? night : notNight); }
    private void find(int viewId, String method, String kind, int id) { add(viewId, ":resource", method, kind, id, false); }
    private void theme(int viewId, String method, String kind, int id) { add(viewId, ":resource", method, kind, id, true); }
    public void setColorAttr(int viewId, String methodName, int colorAttribute) { theme(viewId, methodName, "color", colorAttribute); }
    public void setColorStateListAttr(int viewId, String methodName, int colorAttribute) { theme(viewId, methodName, "colors", colorAttribute); }
    public void setCharSequenceAttr(int viewId, String methodName, int stringAttribute) { theme(viewId, methodName, "text", stringAttribute); }
    public void setIntDimenAttr(int viewId, String methodName, int dimenAttr) { theme(viewId, methodName, "pixels", dimenAttr); }
    public void setFloatDimenAttr(int viewId, String methodName, int dimenAttr) { theme(viewId, methodName, "size", dimenAttr); }
    public void setIntDimen(int viewId, String methodName, float value, int unit) { add(viewId, ":units", methodName, true, value, unit); }
    public void setFloatDimen(int viewId, String methodName, float value, int unit) { add(viewId, ":units", methodName, false, value, unit); }
    public void setColor(int viewId, String methodName, int colorResource) { find(viewId, methodName, "color", colorResource); }
    public void setColorStateList(int viewId, String methodName, int colorResource) { find(viewId, methodName, "colors", colorResource); }
    public void setCharSequence(int viewId, String methodName, int stringResource) { find(viewId, methodName, "text", stringResource); }
    public void setIntDimen(int viewId, String methodName, int dimenResource) { find(viewId, methodName, "pixels", dimenResource); }
    public void setFloatDimen(int viewId, String methodName, int dimenResource) { find(viewId, methodName, "size", dimenResource); }
    public void setContentDescription(int viewId, CharSequence contentDescription) { setCharSequence(viewId, "setContentDescription", contentDescription); }
    public void setAccessibilityTraversalBefore(int viewId, int nextId) { setInt(viewId, "setAccessibilityTraversalBefore", nextId); }
    public void setAccessibilityTraversalAfter(int viewId, int nextId) { setInt(viewId, "setAccessibilityTraversalAfter", nextId); }
    public void setLabelFor(int viewId, int labeledId) { setInt(viewId, "setLabelFor", labeledId); }
    public void setCompoundButtonChecked(int viewId, boolean checked) { setBoolean(viewId, "setChecked", checked); }
    public void setRadioGroupChecked(int viewId, int checkedId) { setInt(viewId, "check", checkedId); }
    public void setLightBackgroundLayoutId(int layoutId) { light = layoutId; }

    // ---- Doing it

    private RemoteViews fitting(SizeF size) {
        if (sizes != null && size != null) {
            RemoteViews best = null;
            float most = -1;
            for (int i = 0; i < sizes.size(); i++) {
                SizeF one = sizes.get(i);
                if (one.getWidth() > size.getWidth() + 1 || one.getHeight() > size.getHeight() + 1 || area(one) <= most) continue;
                most = area(one);
                best = sized.get(i);
            }
            if (best != null) return best;
        }
        return wide != null && petrel.Host.width() > petrel.Host.height() ? wide : this;
    }

    public View apply(Context context, ViewGroup parent) { return apply(context, parent, null, null); }
    public View apply(Context context, ViewGroup parent, InteractionHandler handler) { return apply(context, parent, handler, null); }

    public View apply(Context context, ViewGroup parent, InteractionHandler handler, SizeF size) {
        RemoteViews use = fitting(size);
        LayoutInflater inflater = LayoutInflater.from(context).cloneInContext(context);
        inflater.setFilter(this);
        View made = inflater.inflate(use.layout, parent, false);
        if (use.root != View.NO_ID) made.setId(use.root);
        made.setTag(LAYOUT, use.layout);
        use.work(context, made, handler);
        return made;
    }

    public void reapply(Context context, View v) { reapply(context, v, null); }

    public void reapply(Context context, View v, InteractionHandler handler) {
        RemoteViews use = fitting(null);
        Object old = v.getTag(LAYOUT);
        if (old instanceof Integer && (Integer) old != use.layout) {
            throw new RuntimeException("Attempting to re-apply RemoteViews to a view that that does not share the same root layout id.");
        }
        use.work(context, v, handler);
    }

    private void work(Context context, View root, InteractionHandler handler) {
        for (Step one : steps) {
            View view = root.findViewById(one.view);
            if (view != null) work(context, root, view, one, handler);
        }
    }

    private static int number(Object value) { return (Integer) value; }

    private void work(Context context, View root, View view, Step one, InteractionHandler handler) {
        Object[] with = one.with;
        switch (one.what) {
            case ":add": {
                ViewGroup group = (ViewGroup) view;
                group.addView(((RemoteViews) with[0]).apply(context, group, handler), number(with[1]));
                break;
            }
            case ":clear": ((ViewGroup) view).removeAllViews(); break;
            case ":clearBut": {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) if (group.getChildAt(i).getId() != number(with[0])) group.removeViewAt(i);
                break;
            }
            case ":remove": if (view != root && view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view); break;
            case ":next": case ":previous": {
                boolean next = one.what.equals(":next");
                if (view instanceof ViewAnimator) {
                    if (next) ((ViewAnimator) view).showNext();
                    else ((ViewAnimator) view).showPrevious();
                } else if (view instanceof AdapterViewAnimator) {
                    if (next) ((AdapterViewAnimator) view).showNext();
                    else ((AdapterViewAnimator) view).showPrevious();
                }
                break;
            }
            case ":textSize": ((TextView) view).setTextSize(number(with[0]), (Float) with[1]); break;
            case ":sides": ((TextView) view).setCompoundDrawablesWithIntrinsicBounds(number(with[0]), number(with[1]), number(with[2]), number(with[3])); break;
            case ":icons": {
                Drawable[] all = new Drawable[4];
                for (int i = 0; i < 4; i++) all[i] = with[i] == null ? null : ((Icon) with[i]).loadDrawable(context);
                ((TextView) view).setCompoundDrawablesWithIntrinsicBounds(all[0], all[1], all[2], all[3]);
                break;
            }
            case ":empty": if (view instanceof AdapterView) ((AdapterView<?>) view).setEmptyView(root.findViewById(number(with[0]))); break;
            case ":click": click(view, (PendingIntent) with[0], (Intent) with[1], handler); break;
            case ":checked": {
                CompoundButton button = (CompoundButton) view;
                button.setOnCheckedChangeListener((from, on) -> {
                    Intent more = with[1] == null ? new Intent() : new Intent((Intent) with[1]);
                    send(from, (PendingIntent) with[0], more.putExtra(EXTRA_CHECKED, on), handler);
                });
                break;
            }
            case ":template": view.setTag(TEMPLATE, with[0]); template(view, handler); break;
            case ":tint": {
                Drawable picture = (Boolean) with[0] ? view.getBackground() : view instanceof ImageView ? ((ImageView) view).getDrawable() : null;
                if (picture != null) picture.mutate().setColorFilter(number(with[1]), PorterDuff.Mode.valueOf((String) with[2]));
                break;
            }
            case ":items": items(view, (RemoteCollectionItems) with[0], handler); break;
            case ":padding": view.setPadding(number(with[0]), number(with[1]), number(with[2]), number(with[3])); break;
            case ":margin": margin(view, number(with[0]), pixels(context, (Float) with[1], number(with[2]))); break;
            case ":marginDimen": margin(view, number(with[0]), context.getResources().getDimensionPixelOffset(number(with[1]))); break;
            case ":size": {
                float size = (Float) with[1];
                size(view, (Boolean) with[0], size < 0 ? (int) size : pixels(context, size, number(with[2])));
                break;
            }
            case ":sizeDimen": size(view, (Boolean) with[0], context.getResources().getDimensionPixelSize(number(with[1]))); break;
            case ":resource": {
                int id = number(with[2]);
                String method = (String) with[0];
                if ((Boolean) with[3]) {
                    TypedValue found = new TypedValue();
                    if (!context.getTheme().resolveAttribute(id, found, false)) break;
                    if (found.type == TypedValue.TYPE_REFERENCE) {
                        id = found.data;
                    } else {
                        plain(context, view, method, (String) with[1], found);
                        break;
                    }
                }
                switch ((String) with[1]) {
                    case "color": invoke(view, method, int.class, context.getColor(id)); break;
                    case "colors": invoke(view, method, ColorStateList.class, context.getColorStateList(id)); break;
                    case "text": invoke(view, method, CharSequence.class, context.getText(id)); break;
                    case "pixels": invoke(view, method, int.class, context.getResources().getDimensionPixelSize(id)); break;
                    default: invoke(view, method, float.class, context.getResources().getDimension(id));
                }
                break;
            }
            case ":units": {
                float size = TypedValue.applyDimension(number(with[3]), (Float) with[2], context.getResources().getDisplayMetrics());
                if ((Boolean) with[1]) invoke(view, (String) with[0], int.class, Math.round(size));
                else invoke(view, (String) with[0], float.class, size);
                break;
            }
            default: {
                Object value = with[1];
                Class<?> kind = KINDS.get((String) with[0]);
                invoke(view, one.what, kind, kind == char.class ? (Object) ((String) value).charAt(0) : value);
            }
        }
    }

    /** A value that stands in the theme itself. */
    private static void plain(Context context, View view, String method, String kind, TypedValue value) {
        switch (kind) {
            case "color": invoke(view, method, int.class, value.data); break;
            case "colors": invoke(view, method, ColorStateList.class, ColorStateList.valueOf(value.data)); break;
            case "text": invoke(view, method, CharSequence.class, value.coerceToString()); break;
            case "pixels": invoke(view, method, int.class, Math.round(value.getDimension(context.getResources().getDisplayMetrics()))); break;
            default: invoke(view, method, float.class, value.getDimension(context.getResources().getDisplayMetrics()));
        }
    }

    private static int pixels(Context context, float value, int units) {
        return Math.round(TypedValue.applyDimension(units, value, context.getResources().getDisplayMetrics()));
    }

    private static void margin(View view, int type, int value) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        switch (type) {
            case MARGIN_LEFT: lp.leftMargin = value; break;
            case MARGIN_TOP: lp.topMargin = value; break;
            case MARGIN_RIGHT: lp.rightMargin = value; break;
            case MARGIN_BOTTOM: lp.bottomMargin = value; break;
            case MARGIN_START: lp.setMarginStart(value); break;
            default: lp.setMarginEnd(value);
        }
        view.setLayoutParams(lp);
    }

    private static void size(View view, boolean width, int value) {
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp == null) return;
        if (width) lp.width = value;
        else lp.height = value;
        view.setLayoutParams(lp);
    }

    private static void invoke(View view, String method, Class<?> kind, Object value) {
        try {
            view.getClass().getMethod(method, kind).invoke(view, value);
        } catch (NoSuchMethodException e) {
            throw new ActionException("view: " + view.getClass().getName() + " doesn't have method: " + method + "(" + kind.getName() + ")");
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new ActionException(e);
        }
    }

    private static void click(View view, PendingIntent pending, Intent more, InteractionHandler handler) {
        if (pending == null && more == null) {
            view.setOnClickListener(null);
            view.setClickable(false);
        } else if (pending != null) {
            view.setOnClickListener(one -> send(one, pending, more, handler));
        } else {
            // Somewhere above is the list that knows what to send.
            view.setOnClickListener(one -> {
                View up = one;
                while (up != null && !(up.getTag(TEMPLATE) instanceof PendingIntent)) up = up.getParent() instanceof View ? (View) up.getParent() : null;
                if (up != null) send(one, (PendingIntent) up.getTag(TEMPLATE), more, handler);
            });
            view.setTag(MORE, more);
        }
    }

    private static void template(View view, InteractionHandler handler) {
        if (!(view instanceof AdapterView)) return;
        ((AdapterView<?>) view).setOnItemClickListener((parent, item, position, id) -> {
            Object more = item == null ? null : item.getTag(MORE);
            if (more != null) send(item, (PendingIntent) view.getTag(TEMPLATE), (Intent) more, handler);
        });
    }

    private static boolean send(View view, PendingIntent pending, Intent more, InteractionHandler handler) {
        RemoteResponse response = new RemoteResponse();
        response.pending = pending;
        response.more = more;
        if (handler != null) return handler.onInteraction(view, pending, response);
        if (pending == null) return false;
        try {
            pending.send(view.getContext(), 0, more);
            return true;
        } catch (PendingIntent.CanceledException e) {
            Log.e("RemoteViews", "Nobody waits for this any more", e);
            return false;
        }
    }

    private static void items(View view, RemoteCollectionItems items, InteractionHandler handler) {
        if (!(view instanceof AdapterView)) return;
        ArrayList<Integer> kinds = new ArrayList<>();
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return items.getItemCount(); }
            @Override public Object getItem(int position) { return null; }
            @Override public long getItemId(int position) { return items.getItemId(position); }
            @Override public boolean hasStableIds() { return items.hasStableIds(); }
            @Override public int getViewTypeCount() { return items.getViewTypeCount(); }

            @Override public int getItemViewType(int position) {
                int kind = items.getItemView(position).layout;
                if (!kinds.contains(kind)) kinds.add(kind);
                return kinds.indexOf(kind);
            }

            @Override public View getView(int position, View old, ViewGroup parent) {
                RemoteViews one = items.getItemView(position);
                if (old == null) return one.apply(parent.getContext(), parent, handler);
                one.reapply(parent.getContext(), old, handler);
                return old;
            }
        };
        if (view instanceof AbsListView) ((AbsListView) view).setAdapter(adapter);
        else if (view instanceof AdapterViewAnimator) ((AdapterViewAnimator) view).setAdapter(adapter);
    }

    /** All views are allowed: they only ever come from the app itself. */
    @Override public boolean onLoadClass(Class clazz) { return true; }
}
