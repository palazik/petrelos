// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.pdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import petrel.Peer;

/** Makes PDF files. What is drawn on a page is remembered, and becomes a file when it is written. */
public class PdfDocument {
    private final List<PageInfo> infos = new ArrayList<>();
    private final List<Peer> made = new ArrayList<>();
    private Page now;
    private boolean closed;

    private void open() { if (closed) throw new IllegalStateException("document is closed!"); }

    public Page startPage(PageInfo info) {
        open();
        if (now != null) throw new IllegalStateException("Previous page not finished!");
        if (info == null) throw new IllegalArgumentException("page cannot be null");
        return now = new Page(new Paper(info), info);
    }

    public void finishPage(Page page) {
        open();
        if (page == null) throw new IllegalArgumentException("page cannot be null");
        if (page != now) throw new IllegalStateException("invalid page");
        if (page.canvas == null) throw new IllegalStateException("page already finished");
        infos.add(page.info);
        made.add(page.canvas.petrel);
        page.canvas = null;
        now = null;
    }

    public void writeTo(OutputStream out) throws IOException {
        open();
        if (now != null) throw new IllegalStateException("page not finished!");
        if (out == null) throw new IllegalArgumentException("out cannot be null!");
        int[] sizes = new int[2 * infos.size()];
        for (int i = 0; i < infos.size(); i++) {
            sizes[2 * i] = infos.get(i).width;
            sizes[2 * i + 1] = infos.get(i).height;
        }
        out.write(petrel.Pdf.write(made.toArray(new Peer[0]), sizes));
    }

    public List<PageInfo> getPages() { return Collections.unmodifiableList(infos); }

    public void close() {
        closed = true;
        made.clear();
    }

    /** One unit is a point here, whatever the screen has. */
    private static final class Paper extends Canvas {
        Paper(PageInfo info) {
            petrelStart(info.width, info.height);
            setDensity(Bitmap.DENSITY_NONE);
            clipRect(info.content);
            translate(info.content.left, info.content.top);
        }

        public void setBitmap(Bitmap bitmap) { throw new UnsupportedOperationException(); }
    }

    public static final class PageInfo {
        private final int width, height, number;
        private Rect content;

        private PageInfo(int width, int height, int number) {
            this.width = width;
            this.height = height;
            this.number = number;
            content = new Rect(0, 0, width, height);
        }

        public int getPageWidth() { return width; }
        public int getPageHeight() { return height; }
        public Rect getContentRect() { return content; }
        public int getPageNumber() { return number; }

        public static final class Builder {
            private final PageInfo out;

            public Builder(int width, int height, int number) {
                if (width <= 0) throw new IllegalArgumentException("page width must be positive");
                if (height <= 0) throw new IllegalArgumentException("page height must be positive");
                if (number < 0) throw new IllegalArgumentException("pageNumber must be non negative");
                out = new PageInfo(width, height, number);
            }

            public Builder setContentRect(Rect box) {
                if (box != null && (box.left < 0 || box.top < 0 || box.right > out.width || box.bottom > out.height)) throw new IllegalArgumentException("contentRect does not fit the page");
                out.content = box == null ? new Rect(0, 0, out.width, out.height) : new Rect(box);
                return this;
            }

            public PageInfo create() {
                PageInfo made = new PageInfo(out.width, out.height, out.number);
                made.content = out.content;
                return made;
            }
        }
    }

    public static final class Page {
        private final PageInfo info;
        private Canvas canvas;

        private Page(Canvas canvas, PageInfo info) { this.canvas = canvas; this.info = info; }
        public Canvas getCanvas() { return canvas; }
        public PageInfo getInfo() { return info; }
    }
}
