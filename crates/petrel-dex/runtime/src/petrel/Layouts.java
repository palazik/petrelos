// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.R;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckedTextView;
import android.widget.ExpandableListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.TwoLineListItem;

/** The layouts that Android itself brings, `android.R.layout.…`, by the last part of their number. */
public final class Layouts {
    private static final int FULL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int TEXT = R.attr.textColorPrimary, FAINT = R.attr.textColorSecondary;

    private Layouts() {}

    /** The view for `@petrel/layout/3`, or null if there is no such layout. */
    public static View make(String name, Context context, ViewGroup root) {
        int number;
        try {
            number = Integer.parseInt(name.substring(name.lastIndexOf('/') + 1));
        } catch (NumberFormatException e) {
            return null;
        }
        View made = make(number, context);
        if (made != null && made.getLayoutParams() == null) made.setLayoutParams(new ViewGroup.LayoutParams(FULL, tall(number) ? FULL : WRAP));
        return made;
    }

    private static boolean tall(int number) { return number == 1 || number == 0x14; }

    private static View make(int number, Context context) {
        switch (number) {
            case 0x00: return withIcon(context);
            case 0x01: {
                ExpandableListView list = new ExpandableListView(context);
                list.setId(R.id.list);
                return withEmpty(context, list);
            }
            case 0x02: {
                TextView head = text(new TextView(context), 14, R.attr.colorAccent, 40);
                head.setId(R.id.title);
                head.setPadding(Looks.dp(16), Looks.dp(16), Looks.dp(16), Looks.dp(4));
                return head;
            }
            case 0x03: return one(context, 16);
            case 0x04: return two(new TwoLineListItem(context));
            case 0x05: return marked(context, "check");
            case 0x06: {
                TextView text = one(context, 16);
                text.setPadding(start(context, R.attr.expandableListPreferredItemPaddingLeft, 40), 0, side(context), 0);
                return text;
            }
            case 0x07: {
                View both = two(new TwoLineListItem(context));
                both.setPadding(start(context, R.attr.expandableListPreferredItemPaddingLeft, 40), Looks.dp(8), side(context), Looks.dp(8));
                return both;
            }
            case 0x08: {
                TextView text = text(new TextView(context), 16, TEXT, 0);
                text.setSingleLine(true);
                text.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                text.setPadding(Looks.dp(8), 0, Looks.dp(8), 0);
                return text;
            }
            case 0x09: {
                TextView text = text(new CheckedTextView(context), 16, TEXT, 48);
                text.setSingleLine(true);
                text.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                text.setMinWidth(Looks.dp(96));
                return text;
            }
            case 0x0a: {
                TextView text = text(new TextView(context), 16, TEXT, 48);
                text.setSingleLine(true);
                text.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                return text;
            }
            case 0x0b: {
                TextView text = text(new TextView(context), 16, TEXT, 0);
                text.setGravity(Gravity.CENTER);
                text.setLayoutParams(new ViewGroup.LayoutParams(WRAP, WRAP));
                return text;
            }
            case 0x0c: {
                TextView text = text(new TextView(context), 16, TEXT, 0);
                text.setPadding(0, Looks.dp(5), 0, Looks.dp(5));
                return text;
            }
            case 0x0d: return two(new TwoLineListItem(context));
            case 0x0e: return link(context);
            case 0x0f: return marked(context, "radio");
            case 0x10: return marked(context, "check");
            case 0x11: return one(context, 16);
            case 0x12: return before(context, "radio");
            case 0x13: return before(context, "check");
            case 0x14: {
                ListView list = new ListView(context);
                list.setId(R.id.list);
                return withEmpty(context, list);
            }
            case 0x15: return one(context, 16);
            case 0x16: {
                TextView text = one(context, 16);
                text.setBackground(Looks.picture(context, "chosen"));
                return text;
            }
            case 0x17: {
                View both = two(new TwoLineListItem(context));
                both.setBackground(Looks.picture(context, "chosen"));
                return both;
            }
            default: return null;
        }
    }

    private static int start(Context context, int attribute, float otherwise) {
        TypedArray a = context.obtainStyledAttributes(new int[] {attribute});
        int out = a.getDimensionPixelSize(0, Looks.dp(otherwise));
        a.recycle();
        return out;
    }

    private static int side(Context context) { return start(context, R.attr.listPreferredItemPaddingLeft, 16); }

    private static <T extends TextView> T text(T view, float size, int color, float height) {
        Context context = view.getContext();
        view.setId(R.id.text1);
        view.setTextSize(size);
        TypedArray a = context.obtainStyledAttributes(new int[] {color});
        ColorStateList ink = a.getColorStateList(0);
        a.recycle();
        if (ink != null) view.setTextColor(ink);
        view.setGravity(Gravity.CENTER_VERTICAL);
        if (height > 0) {
            view.setMinHeight(Looks.dp(height));
        view.setMinimumHeight(Looks.dp(height));
            int side = side(context);
            view.setPadding(side, 0, side, 0);
        }
        return view;
    }

    private static TextView one(Context context, float size) { return text(new TextView(context), size, TEXT, 48); }

    private static View marked(Context context, String mark) {
        CheckedTextView out = text(new CheckedTextView(context), 16, TEXT, 48);
        out.setCheckMarkDrawable(Looks.picture(context, mark));
        return out;
    }

    /** In dialogs the mark is before the words. */
    private static View before(Context context, String mark) {
        CheckedTextView out = text(new CheckedTextView(context), 16, TEXT, 48);
        out.setCompoundDrawablesWithIntrinsicBounds(Looks.picture(context, mark), null, null, null);
        out.setCompoundDrawablePadding(Looks.dp(16));
        return out;
    }

    private static View two(TwoLineListItem box) {
        Context context = box.getContext();
        int side = side(context);
        box.setMinimumHeight(Looks.dp(64));
        box.setPadding(side, Looks.dp(8), side, Looks.dp(8));
        box.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setDuplicateParentStateEnabled(true);
        TextView first = text(new TextView(context), 16, TEXT, 0), second = text(new TextView(context), 14, FAINT, 0);
        second.setId(R.id.text2);
        first.setDuplicateParentStateEnabled(true);
        second.setDuplicateParentStateEnabled(true);
        lines.addView(first, new LinearLayout.LayoutParams(FULL, WRAP));
        lines.addView(second, new LinearLayout.LayoutParams(FULL, WRAP));
        box.addView(lines, new ViewGroup.LayoutParams(FULL, WRAP));
        box.petrelLines();
        return box;
    }

    private static View withIcon(Context context) {
        LinearLayout box = new LinearLayout(context);
        int side = side(context);
        box.setPadding(side, Looks.dp(8), side, Looks.dp(8));
        box.setMinimumHeight(Looks.dp(48));
        box.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(context);
        icon.setId(R.id.icon);
        box.addView(icon, new LinearLayout.LayoutParams(Looks.dp(24), Looks.dp(24)));
        TextView text = text(new TextView(context), 16, TEXT, 0);
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(0, WRAP, 1);
        rest.leftMargin = Looks.dp(16);
        box.addView(text, rest);
        return box;
    }

    private static View link(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Looks.dp(16), Looks.dp(12), Looks.dp(16), Looks.dp(12));
        TextView title = text(new TextView(context), 18, TEXT, 0), address = text(new TextView(context), 14, FAINT, 0);
        title.setId(R.id.title);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        address.setMaxLines(4);
        box.addView(title, new LinearLayout.LayoutParams(FULL, WRAP));
        box.addView(address, new LinearLayout.LayoutParams(FULL, WRAP));
        return box;
    }

    private static View withEmpty(Context context, ListView list) {
        FrameLayout box = new FrameLayout(context);
        box.addView(list, new FrameLayout.LayoutParams(FULL, FULL));
        if (!(list instanceof ExpandableListView)) return box;
        TextView empty = text(new TextView(context), 16, FAINT, 0);
        empty.setId(R.id.empty);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        box.addView(empty, new FrameLayout.LayoutParams(FULL, FULL));
        return box;
    }
}
