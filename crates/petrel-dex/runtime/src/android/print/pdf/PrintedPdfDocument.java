// SPDX-License-Identifier: GPL-3.0-or-later
package android.print.pdf;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.print.PrintAttributes;
import android.print.PrintAttributes.Margins;
import android.print.PrintAttributes.MediaSize;

/** A document whose pages are as large as the paper to print on. */
public class PrintedPdfDocument extends PdfDocument {
    private static final int MILS = 1000, POINTS = 72;
    private final int width, height;
    private final Rect content;

    public PrintedPdfDocument(Context context, PrintAttributes attributes) {
        MediaSize size = attributes.getMediaSize();
        Margins margins = attributes.getMinMargins();
        width = points(size.getWidthMils());
        height = points(size.getHeightMils());
        content = new Rect(points(margins.getLeftMils()), points(margins.getTopMils()), width - points(margins.getRightMils()), height - points(margins.getBottomMils()));
    }

    private static int points(int mils) { return (int) ((float) mils / MILS * POINTS); }
    public Page startPage(int number) { return startPage(new PageInfo.Builder(width, height, number).setContentRect(content).create()); }
    public int getPageWidth() { return width; }
    public int getPageHeight() { return height; }
    public Rect getPageContentRect() { return content; }
}
