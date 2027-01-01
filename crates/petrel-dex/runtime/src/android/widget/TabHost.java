// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import java.util.ArrayList;
import petrel.Looks;

public class TabHost extends FrameLayout implements ViewTreeObserver.OnTouchModeChangeListener {
    public interface OnTabChangeListener {
        void onTabChanged(String tabId);
    }

    public interface TabContentFactory {
        View createTabContent(String tag);
    }

    public class TabSpec {
        private final String tag;
        private CharSequence label;
        private Drawable icon;
        private View indicator, made;
        private int content;
        private TabContentFactory factory;
        private Intent intent;

        private TabSpec(String tag) { this.tag = tag; }

        public TabSpec setIndicator(CharSequence label) { return setIndicator(label, null); }

        public TabSpec setIndicator(CharSequence label, Drawable icon) {
            this.label = label;
            this.icon = icon;
            indicator = null;
            return this;
        }

        public TabSpec setIndicator(View view) {
            indicator = view;
            return this;
        }

        public TabSpec setContent(int viewId) {
            View view = frame.findViewById(viewId);
            if (view == null) throw new RuntimeException("Could not create tab content because could not find view with id " + viewId);
            view.setVisibility(GONE);
            content = viewId;
            made = view;
            return this;
        }

        public TabSpec setContent(TabContentFactory contentFactory) {
            factory = contentFactory;
            return this;
        }

        public TabSpec setContent(Intent intent) {
            this.intent = intent;
            return this;
        }

        public String getTag() { return tag; }

        private View open() {
            if (made == null && factory != null) made = factory.createTabContent(tag);
            if (intent != null) {
                if (activities == null) throw new IllegalStateException("Did you forget to call 'public void setup(LocalActivityManager activityGroup)'?");
                View now = activities.startActivity(tag, intent).getDecorView();
                if (now != made && made != null && made.getParent() != null) ((ViewGroup) made.getParent()).removeView(made);
                made = now;
            }
            made.setVisibility(VISIBLE);
            return made;
        }

        private void close() { if (made != null) made.setVisibility(GONE); }
    }

    /** A tab as we draw it: its words, and a line below them while it is chosen. */
    private static final class Mark extends LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextView text;
        private final int accent, soft;

        Mark(Context context, CharSequence label, Drawable icon) {
            super(context);
            accent = Looks.accent(context);
            soft = Looks.color(context, android.R.attr.textColorSecondary, 0xff808080);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setMinimumHeight(Looks.dp(48));
            setPadding(Looks.dp(8), 0, Looks.dp(8), 0);
            setBackground(Looks.picture(context, "pressed"));
            setWillNotDraw(false);
            if (icon != null) {
                ImageView image = new ImageView(context);
                image.setId(android.R.id.icon);
                image.setImageDrawable(icon);
                addView(image, new LayoutParams(Looks.dp(24), Looks.dp(24)));
            }
            text = new TextView(context);
            text.setId(android.R.id.title);
            text.setText(label);
            text.setTextSize(14);
            text.setSingleLine(true);
            text.setGravity(Gravity.CENTER);
            text.setTextColor(soft);
            addView(text, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }

        @Override public void setSelected(boolean selected) {
            super.setSelected(selected);
            text.setTextColor(selected ? accent : soft);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!isSelected()) return;
            paint.setColor(accent);
            float high = Looks.dp(3);
            canvas.drawRoundRect(Looks.dp(16), getHeight() - high, getWidth() - Looks.dp(16), getHeight() + high, high, high, paint);
        }
    }

    protected int mCurrentTab = -1;
    private TabWidget tabs;
    private FrameLayout frame;
    private final ArrayList<TabSpec> specs = new ArrayList<>(2);
    private View current;
    private OnTabChangeListener listener;
    private OnKeyListener keys;

    public TabHost(Context context) { this(context, null); }
    public TabHost(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.tabWidgetStyle); }
    public TabHost(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public TabHost(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs);
        setFocusableInTouchMode(true);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
    }

    public TabSpec newTabSpec(String tag) {
        if (tag == null) throw new IllegalArgumentException("tag must be non-null");
        return new TabSpec(tag);
    }

    /** For tabs whose contents are activities. */
    public void setup(android.app.LocalActivityManager group) {
        setup();
        activities = group;
    }

    private android.app.LocalActivityManager activities;

    public void setup() {
        tabs = findViewById(android.R.id.tabs);
        if (tabs == null) throw new RuntimeException("Your TabHost must have a TabWidget whose id attribute is 'android.R.id.tabs'");
        // Letters that are typed while a tab has the focus belong to what is below.
        keys = (view, code, event) -> {
            if (KeyEvent.isModifierKey(code)) return false;
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_TAB: case KeyEvent.KEYCODE_SPACE: case KeyEvent.KEYCODE_ENTER:
                    return false;
                default:
            }
            frame.requestFocus(View.FOCUS_FORWARD);
            return frame.dispatchKeyEvent(event);
        };
        tabs.listener = (index, clicked) -> {
            setCurrentTab(index);
            if (clicked) frame.requestFocus(View.FOCUS_FORWARD);
        };
        frame = findViewById(android.R.id.tabcontent);
        if (frame == null) throw new RuntimeException("Your TabHost must have a FrameLayout whose id attribute is 'android.R.id.tabcontent'");
    }

    @Override public void onTouchModeChanged(boolean isInTouchMode) {}

    public void addTab(TabSpec tabSpec) {
        boolean own = tabSpec.indicator != null;
        if (!own && tabSpec.label == null && tabSpec.icon == null) throw new IllegalArgumentException("you must specify a way to create the tab indicator.");
        if (tabSpec.content == 0 && tabSpec.factory == null && tabSpec.intent == null) {
            throw new IllegalArgumentException("you must specify a way to create the tab content");
        }
        View mark = own ? tabSpec.indicator : new Mark(tabs.getContext(), tabSpec.label, tabSpec.icon);
        mark.setOnKeyListener(keys);
        if (own) tabs.setStripEnabled(false);
        tabs.addView(mark);
        specs.add(tabSpec);
        if (mCurrentTab == -1) setCurrentTab(0);
    }

    public void clearAllTabs() {
        tabs.removeAllViews();
        mCurrentTab = -1;
        current = null;
        specs.clear();
        frame.removeAllViews();
        requestLayout();
        invalidate();
    }

    public TabWidget getTabWidget() { return tabs; }
    public int getCurrentTab() { return mCurrentTab; }
    public String getCurrentTabTag() { return mCurrentTab >= 0 && mCurrentTab < specs.size() ? specs.get(mCurrentTab).tag : null; }
    public View getCurrentTabView() { return mCurrentTab >= 0 && mCurrentTab < specs.size() ? tabs.getChildTabViewAt(mCurrentTab) : null; }
    public View getCurrentView() { return current; }

    public void setCurrentTabByTag(String tag) {
        for (int i = 0; i < specs.size(); i++) {
            if (!specs.get(i).tag.equals(tag)) continue;
            setCurrentTab(i);
            break;
        }
    }

    public FrameLayout getTabContentView() { return frame; }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        boolean handled = super.dispatchKeyEvent(event);
        // From the top of the content a key goes up into the tabs.
        if (!handled && event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP && current != null
            && current.hasFocus() && current.findFocus().focusSearch(View.FOCUS_UP) == null) {
            tabs.getChildTabViewAt(mCurrentTab).requestFocus();
            return true;
        }
        return handled;
    }

    @Override public void dispatchWindowFocusChanged(boolean hasFocus) { if (current != null) current.dispatchWindowFocusChanged(hasFocus); }

    public void setCurrentTab(int index) {
        if (index < 0 || index >= specs.size() || index == mCurrentTab) return;
        if (mCurrentTab != -1) specs.get(mCurrentTab).close();
        mCurrentTab = index;
        TabSpec spec = specs.get(index);
        tabs.focusCurrentTab(index);
        current = spec.open();
        if (current.getParent() == null) {
            frame.addView(current, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (!tabs.hasFocus()) current.requestFocus();
        if (listener != null) listener.onTabChanged(getCurrentTabTag());
    }

    public void setOnTabChangedListener(OnTabChangeListener l) { listener = l; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.TabHost"; }
}
