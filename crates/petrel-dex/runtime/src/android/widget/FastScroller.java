// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import petrel.Looks;

/** The handle at the side of a long list, and the letter beside it while it is dragged. */
class FastScroller {
    /** How long it stays after the list has stopped, and how long it takes to go. */
    private static final int STAY = 1500, GO = 250, MORE_THAN = 4;

    private final AbsListView list;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), letters = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, accent, wide = Looks.dp(6), zone = Looks.dp(28), high = Looks.dp(52), edge = Looks.dp(4);
    private final Runnable frame;
    private SectionIndexer indexer;
    private Object[] sections;
    private int headers;
    private boolean always, drags, useful;
    private long until;
    private float top, grip;
    private String section;

    FastScroller(AbsListView list) {
        this.list = list;
        color = Looks.color(list.getContext(), android.R.attr.colorControlNormal, 0xff808080);
        accent = Looks.accent(list.getContext());
        letters.setTextSize(Looks.dp(32));
        letters.setTextAlign(Paint.Align.CENTER);
        letters.setColor(Looks.color(list.getContext(), android.R.attr.textColorPrimaryInverse, 0xffffffff));
        frame = list::invalidate;
    }

    int width() { return wide + 2 * edge; }
    void always(boolean always) { this.always = always; }
    void sized() { place(); }
    void counted() { scrolled(); }

    void sections() {
        ListAdapter adapter = list.mAdapter;
        headers = 0;
        if (adapter instanceof HeaderViewListAdapter) {
            headers = ((HeaderViewListAdapter) adapter).getHeadersCount();
            adapter = ((HeaderViewListAdapter) adapter).getWrappedAdapter();
        }
        indexer = adapter instanceof SectionIndexer ? (SectionIndexer) adapter : null;
        sections = indexer == null ? null : indexer.getSections();
        if (sections != null && sections.length == 0) sections = null;
    }

    void scrolled() {
        int count = list.getChildCount();
        useful = count > 0 && (always ? list.mItemCount > count : list.mItemCount / count >= MORE_THAN);
        if (drags || !useful) return;
        place();
        until = android.os.SystemClock.uptimeMillis() + STAY;
        list.removeCallbacks(frame);
        list.postDelayed(frame, STAY);
    }

    private int room() { return Math.max(1, list.getHeight() - high - 2 * edge); }

    private void place() {
        int range = list.computeVerticalScrollRange() - list.computeVerticalScrollExtent();
        float part = range <= 0 ? 0 : list.computeVerticalScrollOffset() / (float) range;
        if (!drags) top = edge + Math.max(0, Math.min(1, part)) * room();
    }

    private boolean right() {
        int place = list.getVerticalScrollbarPosition();
        if (place == View.SCROLLBAR_POSITION_LEFT) return false;
        return place == View.SCROLLBAR_POSITION_RIGHT || list.getLayoutDirection() != View.LAYOUT_DIRECTION_RTL;
    }

    private float strength() {
        if (!useful) return 0;
        if (always || drags) return 1;
        return Math.max(0, Math.min(1, 1 + (until - android.os.SystemClock.uptimeMillis()) / (float) GO));
    }

    boolean intercepts(MotionEvent event) { return event.getActionMasked() == MotionEvent.ACTION_DOWN && hits(event) || drags; }

    private boolean hits(MotionEvent event) {
        float x = right() ? list.getWidth() - event.getX() : event.getX(), y = event.getY();
        return strength() > 0 && x < zone && y >= top - edge && y <= top + high + edge;
    }

    boolean touched(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!hits(event)) return false;
                drags = true;
                grip = event.getY() - top;
                if (list.getParent() != null) list.getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (!drags) return false;
                top = Math.max(edge, Math.min(edge + room(), event.getY() - grip));
                go((top - edge) / room());
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!drags) return false;
                drags = false;
                section = null;
                scrolled();
                break;
            default:
                return drags;
        }
        list.invalidate();
        return true;
    }

    private void go(float part) {
        int count = list.mItemCount, shown = list.getChildCount(), position;
        if (sections != null) {
            float at = part * sections.length;
            int index = Math.min(sections.length - 1, (int) at);
            int from = indexer.getPositionForSection(index);
            int to = index + 1 < sections.length ? indexer.getPositionForSection(index + 1) : count - headers;
            position = headers + from + (int) ((at - index) * Math.max(0, to - from));
            section = String.valueOf(sections[index]);
        } else {
            position = Math.round(part * Math.max(0, count - shown + 1));
        }
        if (part >= 1) position = count - 1;
        list.jump(Math.max(0, Math.min(count - 1, position)), list.mListPadding.top);
    }

    void draw(Canvas canvas) {
        float strength = strength();
        if (strength <= 0) return;
        int width = list.getWidth(), saved = canvas.save();
        canvas.translate(list.getScrollX(), list.getScrollY());
        float left = right() ? width - edge - wide : edge;
        paint.setColor(Looks.faint(drags ? accent : color, strength));
        canvas.drawRoundRect(left, top, left + wide, top + high, wide / 2f, wide / 2f, paint);
        if (drags && section != null) {
            float size = Looks.dp(72), middle = Math.max(edge, Math.min(list.getHeight() - size - edge, top + high / 2f - size / 2));
            float half = Math.max(size, letters.measureText(section) + size / 2) / 2;
            float center = right() ? width - zone - half : zone + half;
            paint.setColor(accent);
            canvas.drawRoundRect(center - half, middle, center + half, middle + size, size / 2, size / 2, paint);
            canvas.drawText(section, center, middle + size / 2 - (letters.ascent() + letters.descent()) / 2, letters);
        }
        canvas.restoreToCount(saved);
        if (strength < 1) list.postInvalidateOnAnimation();
    }
}
