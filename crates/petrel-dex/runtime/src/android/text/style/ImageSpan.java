// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import java.io.InputStream;

public class ImageSpan extends DynamicDrawableSpan {
    private Drawable drawable;
    private Uri uri;
    private int resource;
    private Context context;
    private String source;

    @Deprecated
    public ImageSpan(Bitmap picture) {
        this(null, picture, ALIGN_BOTTOM);
    }

    @Deprecated
    public ImageSpan(Bitmap picture, int align) {
        this(null, picture, align);
    }

    public ImageSpan(Context context, Bitmap picture) {
        this(context, picture, ALIGN_BOTTOM);
    }

    public ImageSpan(Context context, Bitmap picture, int align) {
        super(align);
        this.context = context;
        drawable = context == null ? new BitmapDrawable(picture) : new BitmapDrawable(context.getResources(), picture);
        fit();
    }

    public ImageSpan(Drawable drawable) {
        this(drawable, ALIGN_BOTTOM);
    }

    public ImageSpan(Drawable drawable, int align) {
        super(align);
        this.drawable = drawable;
    }

    public ImageSpan(Drawable drawable, String source) {
        this(drawable, source, ALIGN_BOTTOM);
    }

    public ImageSpan(Drawable drawable, String source, int align) {
        super(align);
        this.drawable = drawable;
        this.source = source;
    }

    public ImageSpan(Context context, Uri uri) {
        this(context, uri, ALIGN_BOTTOM);
    }

    public ImageSpan(Context context, Uri uri, int align) {
        super(align);
        this.context = context;
        this.uri = uri;
        source = uri.toString();
    }

    public ImageSpan(Context context, int resource) {
        this(context, resource, ALIGN_BOTTOM);
    }

    public ImageSpan(Context context, int resource, int align) {
        super(align);
        this.context = context;
        this.resource = resource;
    }

    private void fit() {
        int width = drawable.getIntrinsicWidth(), height = drawable.getIntrinsicHeight();
        drawable.setBounds(0, 0, Math.max(0, width), Math.max(0, height));
    }

    public Drawable getDrawable() {
        if (drawable != null) return drawable;
        if (uri == null) {
            drawable = context.getDrawable(resource);
        } else {
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                drawable = Drawable.createFromStream(in, source);
            } catch (Exception error) {
                android.util.Log.e("ImageSpan", "Failed to loaded content " + uri, error);
            }
            if (drawable == null) drawable = new android.graphics.drawable.ColorDrawable(0);
        }
        fit();
        return drawable;
    }

    public String getSource() { return source; }

    public String toString() {
        return "ImageSpan{drawable=" + drawable + ", contentUri=" + uri + ", resourceId=" + resource + ", source='" + source + "', verticalAlignment=" + mVerticalAlignment + "}";
    }
}
