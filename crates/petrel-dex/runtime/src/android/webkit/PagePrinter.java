// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.pdf.PrintedPdfDocument;
import android.text.StaticLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

/** Puts the text of a web page on paper, with whole lines on each sheet. */
final class PagePrinter extends PrintDocumentAdapter {
    private final Context context;
    private final String name;
    private final CharSequence text;
    private final android.text.TextPaint paint;
    /** From pixels of the screen to points: 96 of a page's own units are as long as 72 points. */
    private final float scale;
    private PrintAttributes attributes;
    private StaticLayout lines;
    /** Where each sheet begins, and where the last one ends. */
    private final ArrayList<Integer> starts = new ArrayList<>();

    PagePrinter(Context context, String name, TextView from) {
        this.context = context;
        this.name = name;
        text = new android.text.SpannableString(from.getText());
        paint = new android.text.TextPaint(from.getPaint());
        paint.setColor(0xff000000);
        scale = 0.75f / context.getResources().getDisplayMetrics().density;
    }

    public void onLayout(PrintAttributes old, PrintAttributes now, CancellationSignal signal, LayoutResultCallback callback, Bundle extras) {
        if (signal != null && signal.isCanceled()) {
            callback.onLayoutCancelled();
            return;
        }
        boolean changed = !now.equals(attributes);
        if (changed) {
            attributes = now;
            Rect box = new PrintedPdfDocument(context, now).getPageContentRect();
            lines = StaticLayout.Builder.obtain(text, 0, text.length(), paint, (int) (box.width() / scale)).setLineSpacing(0, 1.15f).build();
            starts.clear();
            starts.add(0);
            int top = 0;
            for (int i = 0; i < lines.getLineCount(); i++) {
                if (i == starts.get(starts.size() - 1) || (lines.getLineBottom(i) - top) * scale <= box.height()) continue;
                starts.add(i);
                top = lines.getLineTop(i);
            }
            starts.add(lines.getLineCount());
        }
        callback.onLayoutFinished(new PrintDocumentInfo.Builder(name).setPageCount(starts.size() - 1).build(), changed);
    }

    public void onWrite(PageRange[] wanted, ParcelFileDescriptor to, CancellationSignal signal, WriteResultCallback callback) {
        PrintedPdfDocument out = new PrintedPdfDocument(context, attributes);
        for (int i = 0; i + 1 < starts.size(); i++) {
            if (signal != null && signal.isCanceled()) {
                out.close();
                callback.onWriteCancelled();
                return;
            }
            if (!holds(wanted, i)) continue;
            PdfDocument.Page sheet = out.startPage(i);
            Canvas canvas = sheet.getCanvas();
            canvas.scale(scale, scale);
            int top = lines.getLineTop(starts.get(i));
            canvas.clipRect(0, 0, lines.getWidth(), lines.getLineTop(starts.get(i + 1)) - top);
            canvas.translate(0, -top);
            lines.draw(canvas);
            out.finishPage(sheet);
        }
        try (OutputStream file = new ParcelFileDescriptor.AutoCloseOutputStream(to)) {
            out.writeTo(file);
            callback.onWriteFinished(wanted);
        } catch (IOException e) {
            callback.onWriteFailed(e.getMessage());
        } finally {
            out.close();
        }
    }

    private static boolean holds(PageRange[] some, int page) {
        for (PageRange one : some) if (page >= one.getStart() && page <= one.getEnd()) return true;
        return false;
    }
}
