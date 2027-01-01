// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlendMode;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Handler;
import android.os.Message;
import android.os.Parcel;
import android.os.Parcelable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** Where the picture of something is, for somebody else to load. */
public final class Icon implements Parcelable {
    public static final int TYPE_BITMAP = 1, TYPE_RESOURCE = 2, TYPE_DATA = 3, TYPE_URI = 4, TYPE_ADAPTIVE_BITMAP = 5, TYPE_URI_ADAPTIVE_BITMAP = 6;

    public interface OnDrawableLoadedListener {
        void onDrawableLoaded(Drawable drawable);
    }

    public static final Creator<Icon> CREATOR = new Creator<Icon>() {
        public Icon createFromParcel(Parcel in) { return in.readParcelable(null); }
        public Icon[] newArray(int size) { return new Icon[size]; }
    };

    private final int type;
    private Bitmap bitmap;
    private byte[] data;
    private int start, count, id;
    private String text;
    private Resources resources;
    private ColorStateList tint;
    private BlendMode mode = BlendMode.SRC_IN;

    private Icon(int type) {
        this.type = type;
    }

    private void must(boolean fits, String what) {
        if (!fits) throw new IllegalStateException("called " + what + " on " + this);
    }

    public int getType() { return type; }
    public Bitmap getBitmap() { must(type == TYPE_BITMAP || type == TYPE_ADAPTIVE_BITMAP, "getBitmap()"); return bitmap; }
    public int getDataLength() { must(type == TYPE_DATA, "getDataLength()"); return count; }
    public int getDataOffset() { must(type == TYPE_DATA, "getDataOffset()"); return start; }
    public byte[] getDataBytes() { must(type == TYPE_DATA, "getDataBytes()"); return data; }
    public Resources getResources() { must(type == TYPE_RESOURCE, "getResources()"); return resources; }
    public String getResPackage() { must(type == TYPE_RESOURCE, "getResPackage()"); return text; }
    public int getResId() { must(type == TYPE_RESOURCE, "getResId()"); return id; }
    public String getUriString() { must(type == TYPE_URI || type == TYPE_URI_ADAPTIVE_BITMAP, "getUriString()"); return text; }
    public Uri getUri() { return Uri.parse(getUriString()); }

    public void loadDrawableAsync(Context context, Message to) {
        new Thread(() -> {
            to.obj = loadDrawable(context);
            to.sendToTarget();
        }).start();
    }

    public void loadDrawableAsync(Context context, OnDrawableLoadedListener listener, Handler handler) {
        new Thread(() -> {
            Drawable out = loadDrawable(context);
            handler.post(() -> listener.onDrawableLoaded(out));
        }).start();
    }

    public Drawable loadDrawable(Context context) {
        Drawable out = load(context);
        if (out != null && hasTint()) {
            out.mutate();
            out.setTintList(tint);
            out.setTintBlendMode(mode);
        }
        return out;
    }

    public Drawable loadDrawableAsUser(Context context, int user) { return loadDrawable(context); }

    private static Drawable adaptive(Context context, Bitmap picture) {
        return picture == null ? null : new AdaptiveIconDrawable(null, new BitmapDrawable(context.getResources(), picture));
    }

    private Drawable load(Context context) {
        switch (type) {
            case TYPE_BITMAP: return new BitmapDrawable(context.getResources(), bitmap);
            case TYPE_ADAPTIVE_BITMAP: return adaptive(context, bitmap);
            case TYPE_DATA: return new BitmapDrawable(context.getResources(), BitmapFactory.decodeByteArray(data, start, count));
            case TYPE_RESOURCE:
                try {
                    Resources from = resources;
                    if (from == null) {
                        boolean own = text == null || text.isEmpty() || text.equals(context.getPackageName());
                        from = own ? context.getResources() : "android".equals(text) ? Resources.getSystem() : context.getPackageManager().getResourcesForApplication(text);
                    }
                    return from.getDrawable(id, context.getTheme());
                } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
                    android.util.Log.e("Icon", "Unable to load " + this, e);
                    return null;
                }
            default:
                try (InputStream in = open(context)) {
                    Bitmap picture = BitmapFactory.decodeStream(in);
                    return picture == null ? null : type == TYPE_URI ? new BitmapDrawable(context.getResources(), picture) : adaptive(context, picture);
                } catch (IOException | RuntimeException e) {
                    android.util.Log.w("Icon", "Unable to load image from " + text, e);
                    return null;
                }
        }
    }

    private InputStream open(Context context) throws IOException {
        Uri uri = getUri();
        String scheme = uri.getScheme();
        return "content".equals(scheme) || "file".equals(scheme) ? context.getContentResolver().openInputStream(uri) : new FileInputStream(text);
    }

    public void convertToAshmem() {}

    public void writeToStream(OutputStream stream) throws IOException {
        DataOutputStream out = new DataOutputStream(stream);
        out.writeInt(1);
        out.writeByte(type);
        switch (type) {
            case TYPE_BITMAP: case TYPE_ADAPTIVE_BITMAP:
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                break;
            case TYPE_DATA:
                out.writeInt(count);
                out.write(data, start, count);
                break;
            case TYPE_RESOURCE:
                out.writeUTF(text == null ? "" : text);
                out.writeInt(id);
                break;
            default:
                out.writeUTF(text);
        }
    }

    public static Icon createFromStream(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        if (in.readInt() < 1) return null;
        int type = in.readByte();
        Icon out = new Icon(type);
        switch (type) {
            case TYPE_BITMAP: case TYPE_ADAPTIVE_BITMAP:
                out.bitmap = BitmapFactory.decodeStream(in);
                return out;
            case TYPE_DATA:
                in.readFully(out.data = new byte[out.count = in.readInt()]);
                return out;
            case TYPE_RESOURCE:
                out.text = in.readUTF();
                out.id = in.readInt();
                return out;
            case TYPE_URI: case TYPE_URI_ADAPTIVE_BITMAP:
                out.text = in.readUTF();
                return out;
            default:
                return null;
        }
    }

    public boolean sameAs(Icon other) {
        if (other == this) return true;
        if (other == null || type != other.type || id != other.id || !java.util.Objects.equals(text, other.text)) return false;
        if (bitmap != other.bitmap && (bitmap == null || !bitmap.sameAs(other.bitmap))) return false;
        return data == null ? other.data == null : Arrays.equals(Arrays.copyOfRange(data, start, start + count), Arrays.copyOfRange(other.data, other.start, other.start + other.count));
    }

    private static <T> T need(T what, String name) {
        if (what == null) throw new IllegalArgumentException(name + " must not be null.");
        return what;
    }

    public static Icon createWithResource(Context context, int id) { return createWithResource(need(context, "Context").getPackageName(), id); }

    public static Icon createWithResource(Resources resources, int id) {
        Icon out = createWithResource(need(resources, "Resource").getResourcePackageName(id), id);
        out.resources = resources;
        return out;
    }

    public static Icon createWithResource(String pack, int id) {
        Icon out = new Icon(TYPE_RESOURCE);
        out.text = need(pack, "Resource package name");
        out.id = id;
        return out;
    }

    private static Icon picture(int type, Bitmap bitmap) {
        Icon out = new Icon(type);
        out.bitmap = need(bitmap, "Bitmap");
        return out;
    }

    private static Icon uri(int type, String uri) {
        Icon out = new Icon(type);
        out.text = need(uri, "Uri");
        return out;
    }

    public static Icon createWithBitmap(Bitmap bitmap) { return picture(TYPE_BITMAP, bitmap); }
    public static Icon createWithAdaptiveBitmap(Bitmap bitmap) { return picture(TYPE_ADAPTIVE_BITMAP, bitmap); }

    public static Icon createWithData(byte[] data, int offset, int length) {
        Icon out = new Icon(TYPE_DATA);
        out.data = need(data, "Data");
        out.start = offset;
        out.count = length;
        return out;
    }

    public static Icon createWithContentUri(String uri) { return uri(TYPE_URI, uri); }
    public static Icon createWithContentUri(Uri uri) { return uri(TYPE_URI, need(uri, "Uri").toString()); }
    public static Icon createWithAdaptiveBitmapContentUri(String uri) { return uri(TYPE_URI_ADAPTIVE_BITMAP, uri); }
    public static Icon createWithAdaptiveBitmapContentUri(Uri uri) { return uri(TYPE_URI_ADAPTIVE_BITMAP, need(uri, "Uri").toString()); }
    public static Icon createWithFilePath(String path) { return uri(TYPE_URI, path); }
    public Icon setTint(int color) { return setTintList(ColorStateList.valueOf(color)); }
    public Icon setTintList(ColorStateList tint) { this.tint = tint; return this; }
    public ColorStateList getTintList() { return tint; }

    public Icon setTintMode(PorterDuff.Mode mode) {
        this.mode = mode == PorterDuff.Mode.ADD ? BlendMode.PLUS : mode == PorterDuff.Mode.MULTIPLY ? BlendMode.MODULATE : BlendMode.valueOf(mode.name());
        return this;
    }

    public Icon setTintBlendMode(BlendMode mode) { this.mode = mode; return this; }
    public BlendMode getTintBlendMode() { return mode; }
    public boolean hasTint() { return tint != null || mode != BlendMode.SRC_IN; }

    public String toString() {
        String[] names = {"", "BITMAP", "RESOURCE", "DATA", "URI", "BITMAP_MASKABLE", "URI_MASKABLE"};
        String more = bitmap != null ? " size=" + bitmap.getWidth() + "x" + bitmap.getHeight() : type == TYPE_RESOURCE ? " pkg=" + text + " id=0x" + Integer.toHexString(id)
            : type == TYPE_DATA ? " len=" + count : " uri=" + text;
        return "Icon(typ=" + (type > 0 && type < names.length ? names[type] : "UNKNOWN") + more + ")";
    }

    public static Bitmap scaleDownIfNecessary(Bitmap bitmap, int maxWidth, int maxHeight) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (w <= maxWidth && h <= maxHeight) return bitmap;
        float scale = Math.min((float) maxWidth / w, (float) maxHeight / h);
        return Bitmap.createScaledBitmap(bitmap, Math.max(1, (int) (scale * w)), Math.max(1, (int) (scale * h)), true);
    }

    public void scaleDownIfNecessary(int maxWidth, int maxHeight) { if (bitmap != null) bitmap = scaleDownIfNecessary(bitmap, maxWidth, maxHeight); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(this, flags); }
}
