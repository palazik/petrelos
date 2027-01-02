// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.location.Location;
import android.location.LocationManager;
import android.media.ExifInterface;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** What an app gives away: a document, a photo and a notification. And what it hears of hardware that is not there. */
public final class Exports implements Runnable {
    private final StringBuilder out = new StringBuilder();

    public void run() {
        Context context = petrel.AppContext.app();
        try {
            document();
            photo(context);
        } catch (IOException e) {
            out.append(e);
        }
        Notification.Style bar = new Notification.ProgressStyle().addProgressSegment(new Notification.ProgressStyle.Segment(70)).addProgressSegment(new Notification.ProgressStyle.Segment(30)).setProgress(20);
        Notification sent = new Notification.Builder(context, "way").setContentTitle("On its way").setShortCriticalText("5 min").setStyle(bar).build();
        out.append("note ").append(sent.extras.getCharSequence(Notification.EXTRA_TITLE)).append(' ').append(((Notification.ProgressStyle) Notification.Builder.recoverBuilder(context, sent).getStyle()).getProgressMax());
        LocationManager places = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        out.append("\nplace ").append(places.getLastKnownLocation("gps")).append(' ').append(Location.convert(12.5, Location.FORMAT_MINUTES));
        out.append("\nradio ").append(context.getSystemService(android.nfc.NfcManager.class).getDefaultAdapter()).append(' ').append(android.accounts.AccountManager.get(context).getAccounts().length);
    }

    private void document() throws IOException {
        PdfDocument document = new PdfDocument();
        for (int i = 1; i <= 2; i++) {
            PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(200, 100, i).create());
            page.getCanvas().drawRect(10, 10, 60, 60, new Paint());
            page.getCanvas().drawText("Page " + i, 10, 80, new Paint());
            document.finishPage(page);
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        document.writeTo(bytes);
        document.close();
        String text = new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1);
        int table = Integer.parseInt(text.substring(text.lastIndexOf("startxref") + 9).trim().split("\\s+")[0]);
        out.append("pdf ").append(text.startsWith("%PDF-")).append(' ').append(text.startsWith("xref", table)).append(' ').append(text.contains("/Count 2")).append(' ').append(text.trim().endsWith("%%EOF")).append('\n');
    }

    private void photo(Context context) throws IOException {
        for (Bitmap.CompressFormat kind : new Bitmap.CompressFormat[] {Bitmap.CompressFormat.JPEG, Bitmap.CompressFormat.PNG}) {
            File file = new File(context.getCacheDir(), "photo");
            Bitmap picture = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
            new Canvas(picture).drawColor(0xff204060);
            try (FileOutputStream to = new FileOutputStream(file)) { picture.compress(kind, 100, to); }
            ExifInterface about = new ExifInterface(file.getPath());
            about.setAttribute(ExifInterface.TAG_ORIENTATION, "6");
            about.setAttribute(ExifInterface.TAG_MAKE, "Nobody");
            about.setAttribute(ExifInterface.TAG_GPS_LATITUDE, "52/1,30/1,0/1");
            about.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N");
            about.saveAttributes();
            about.setAttribute(ExifInterface.TAG_MAKE, "Somebody else");
            about.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null);
            about.saveAttributes();
            about = new ExifInterface(file.getPath());
            out.append("photo ").append(about.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)).append(' ').append(about.getAttribute(ExifInterface.TAG_MAKE)).append(' ').append(about.getAttribute(ExifInterface.TAG_GPS_LATITUDE));
            out.append(' ').append(android.graphics.BitmapFactory.decodeFile(file.getPath()).getWidth()).append('\n');
        }
    }

    public String toString() { return out.toString(); }
}
