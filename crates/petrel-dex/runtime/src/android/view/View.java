// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.R.attr;
import android.animation.StateListAnimator;
import android.content.ClipData;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.FloatProperty;
import android.util.Property;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityEventSource;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.view.animation.Animation;
import android.view.animation.Transformation;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import petrel.ViewRoot;

public class View implements Drawable.Callback, KeyEvent.Callback, AccessibilityEventSource {
    /** The names of states, short enough for the lists below. */
    private interface A {
        int state_window_focused = attr.state_window_focused, state_enabled = attr.state_enabled, state_focused = attr.state_focused,
            state_selected = attr.state_selected, state_pressed = attr.state_pressed;
    }

    public static final int LAST_APP_AUTOFILL_ID = 1073741823, NOT_FOCUSABLE = 0, FOCUSABLE = 1, FOCUSABLE_AUTO = 16,
        AUTOFILL_TYPE_NONE = 0, AUTOFILL_TYPE_TEXT = 1, AUTOFILL_TYPE_TOGGLE = 2, AUTOFILL_TYPE_LIST = 3,
        AUTOFILL_TYPE_DATE = 4, IMPORTANT_FOR_AUTOFILL_AUTO = 0, IMPORTANT_FOR_AUTOFILL_YES = 1,
        IMPORTANT_FOR_AUTOFILL_NO = 2, IMPORTANT_FOR_AUTOFILL_YES_EXCLUDE_DESCENDANTS = 4,
        IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS = 8, AUTOFILL_FLAG_INCLUDE_NOT_IMPORTANT_VIEWS = 1,
        IMPORTANT_FOR_CONTENT_CAPTURE_AUTO = 0, IMPORTANT_FOR_CONTENT_CAPTURE_YES = 1, IMPORTANT_FOR_CONTENT_CAPTURE_NO = 2,
        IMPORTANT_FOR_CONTENT_CAPTURE_YES_EXCLUDE_DESCENDANTS = 4, IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS = 8,
        SCROLL_CAPTURE_HINT_AUTO = 0, SCROLL_CAPTURE_HINT_EXCLUDE = 1, SCROLL_CAPTURE_HINT_INCLUDE = 2,
        SCROLL_CAPTURE_HINT_EXCLUDE_DESCENDANTS = 4, DRAWING_CACHE_QUALITY_LOW = 524288,
        DRAWING_CACHE_QUALITY_HIGH = 1048576, DRAWING_CACHE_QUALITY_AUTO = 0, SCROLLBARS_INSIDE_OVERLAY = 0,
        SCROLLBARS_INSIDE_INSET = 16777216, SCROLLBARS_OUTSIDE_OVERLAY = 33554432, SCROLLBARS_OUTSIDE_INSET = 50331648,
        KEEP_SCREEN_ON = 67108864, SOUND_EFFECTS_ENABLED = 134217728, HAPTIC_FEEDBACK_ENABLED = 268435456,
        CONTENT_SENSITIVITY_AUTO = 0, CONTENT_SENSITIVITY_SENSITIVE = 1, CONTENT_SENSITIVITY_NOT_SENSITIVE = 2,
        FOCUSABLES_ALL = 0, FOCUSABLES_TOUCH_MODE = 1, FOCUS_BACKWARD = 1, FOCUS_FORWARD = 2, FOCUS_LEFT = 17, FOCUS_UP = 33,
        FOCUS_RIGHT = 66, FOCUS_DOWN = 130, FRAME_RATE_CATEGORY_REASON_UNKNOWN = 0,
        FRAME_RATE_CATEGORY_REASON_SMALL = 16777216, FRAME_RATE_CATEGORY_REASON_INTERMITTENT = 33554432,
        FRAME_RATE_CATEGORY_REASON_LARGE = 50331648, FRAME_RATE_CATEGORY_REASON_REQUESTED = 67108864,
        FRAME_RATE_CATEGORY_REASON_INVALID = 83886080, FRAME_RATE_CATEGORY_REASON_VELOCITY = 100663296,
        FRAME_RATE_CATEGORY_REASON_BOOST = 134217728, FRAME_RATE_CATEGORY_REASON_TOUCH = 150994944,
        FRAME_RATE_CATEGORY_REASON_CONFLICTED = 167772160, LAYOUT_DIRECTION_UNDEFINED = -1, LAYOUT_DIRECTION_LTR = 0,
        LAYOUT_DIRECTION_RTL = 1, LAYOUT_DIRECTION_INHERIT = 2, LAYOUT_DIRECTION_LOCALE = 3, TEXT_DIRECTION_INHERIT = 0,
        TEXT_DIRECTION_FIRST_STRONG = 1, TEXT_DIRECTION_ANY_RTL = 2, TEXT_DIRECTION_LTR = 3, TEXT_DIRECTION_RTL = 4,
        TEXT_DIRECTION_LOCALE = 5, TEXT_DIRECTION_FIRST_STRONG_LTR = 6, TEXT_DIRECTION_FIRST_STRONG_RTL = 7,
        TEXT_ALIGNMENT_INHERIT = 0, TEXT_ALIGNMENT_GRAVITY = 1, TEXT_ALIGNMENT_TEXT_START = 2, TEXT_ALIGNMENT_TEXT_END = 3,
        TEXT_ALIGNMENT_CENTER = 4, TEXT_ALIGNMENT_VIEW_START = 5, TEXT_ALIGNMENT_VIEW_END = 6,
        IMPORTANT_FOR_ACCESSIBILITY_AUTO = 0, IMPORTANT_FOR_ACCESSIBILITY_YES = 1, IMPORTANT_FOR_ACCESSIBILITY_NO = 2,
        IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS = 4, ACCESSIBILITY_DATA_SENSITIVE_AUTO = 0,
        ACCESSIBILITY_DATA_SENSITIVE_YES = 1, ACCESSIBILITY_DATA_SENSITIVE_NO = 2, ACCESSIBILITY_LIVE_REGION_NONE = 0,
        ACCESSIBILITY_LIVE_REGION_POLITE = 1, ACCESSIBILITY_LIVE_REGION_ASSERTIVE = 2, SCROLL_INDICATOR_TOP = 1,
        SCROLL_INDICATOR_BOTTOM = 2, SCROLL_INDICATOR_LEFT = 4, SCROLL_INDICATOR_RIGHT = 8, SCROLL_INDICATOR_START = 16,
        SCROLL_INDICATOR_END = 32, OVER_SCROLL_ALWAYS = 0, OVER_SCROLL_IF_CONTENT_SCROLLS = 1, OVER_SCROLL_NEVER = 2,
        SYSTEM_UI_FLAG_VISIBLE = 0, SYSTEM_UI_FLAG_LOW_PROFILE = 1, SYSTEM_UI_FLAG_HIDE_NAVIGATION = 2,
        SYSTEM_UI_FLAG_FULLSCREEN = 4, SYSTEM_UI_FLAG_LAYOUT_STABLE = 256, SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION = 512,
        SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN = 1024, SYSTEM_UI_FLAG_IMMERSIVE = 2048, SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 4096,
        SYSTEM_UI_FLAG_LIGHT_STATUS_BAR = 8192, SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR = 16, STATUS_BAR_HIDDEN = 1,
        STATUS_BAR_VISIBLE = 0, STATUS_BAR_DISABLE_EXPAND = 65536, STATUS_BAR_DISABLE_NOTIFICATION_ICONS = 131072,
        STATUS_BAR_DISABLE_NOTIFICATION_ALERTS = 262144, STATUS_BAR_DISABLE_NOTIFICATION_TICKER = 524288,
        STATUS_BAR_DISABLE_SYSTEM_INFO = 1048576, STATUS_BAR_DISABLE_HOME = 2097152, STATUS_BAR_DISABLE_BACK = 4194304,
        STATUS_BAR_DISABLE_CLOCK = 8388608, STATUS_BAR_DISABLE_RECENT = 16777216, STATUS_BAR_DISABLE_SEARCH = 33554432,
        STATUS_BAR_DISABLE_ONGOING_CALL_CHIP = 67108864, PUBLIC_STATUS_BAR_VISIBILITY_MASK = 16375,
        SYSTEM_UI_CLEARABLE_FLAGS = 7, SYSTEM_UI_LAYOUT_FLAGS = 1536, FIND_VIEWS_WITH_TEXT = 1,
        FIND_VIEWS_WITH_CONTENT_DESCRIPTION = 2, FIND_VIEWS_WITH_ACCESSIBILITY_NODE_PROVIDERS = 4,
        ACCESSIBILITY_CURSOR_POSITION_UNDEFINED = -1, SCREEN_STATE_OFF = 0, SCREEN_STATE_ON = 1, SCROLL_AXIS_NONE = 0,
        SCROLL_AXIS_HORIZONTAL = 1, SCROLL_AXIS_VERTICAL = 2, DRAG_FLAG_GLOBAL = 256, DRAG_FLAG_GLOBAL_URI_READ = 1,
        DRAG_FLAG_GLOBAL_URI_WRITE = 2, DRAG_FLAG_GLOBAL_PERSISTABLE_URI_PERMISSION = 64,
        DRAG_FLAG_GLOBAL_PREFIX_URI_PERMISSION = 128, DRAG_FLAG_OPAQUE = 512, DRAG_FLAG_ACCESSIBILITY_ACTION = 1024,
        DRAG_FLAG_REQUEST_SURFACE_FOR_RETURN_ANIMATION = 2048, DRAG_FLAG_GLOBAL_SAME_APPLICATION = 4096,
        DRAG_FLAG_START_INTENT_SENDER_ON_UNHANDLED_DRAG = 8192, DRAG_FLAG_HIDE_CALLING_TASK_ON_DRAG_START = 16384,
        SCROLLBAR_POSITION_DEFAULT = 0, SCROLLBAR_POSITION_LEFT = 1, SCROLLBAR_POSITION_RIGHT = 2, LAYER_TYPE_NONE = 0,
        LAYER_TYPE_SOFTWARE = 1, LAYER_TYPE_HARDWARE = 2, RECTANGLE_ON_SCREEN_REQUEST_SOURCE_UNDEFINED = 0,
        RECTANGLE_ON_SCREEN_REQUEST_SOURCE_SCROLL_ONLY = 1, RECTANGLE_ON_SCREEN_REQUEST_SOURCE_TEXT_CURSOR = 2,
        RECTANGLE_ON_SCREEN_REQUEST_SOURCE_INPUT_FOCUS = 3, POINTER_CAPTURE_MODE_UNCAPTURED = 0,
        POINTER_CAPTURE_MODE_ABSOLUTE = 1, POINTER_CAPTURE_MODE_RELATIVE = 2;
    protected static final int VIEW_STRUCTURE_FOR_ASSIST = 0, VIEW_STRUCTURE_FOR_AUTOFILL = 1,
        VIEW_STRUCTURE_FOR_CONTENT_CAPTURE = 2;
    public static final String AUTOFILL_HINT_EMAIL_ADDRESS = "emailAddress", AUTOFILL_HINT_NAME = "name",
        AUTOFILL_HINT_USERNAME = "username", AUTOFILL_HINT_PASSWORD = "password", AUTOFILL_HINT_PHONE = "phone",
        AUTOFILL_HINT_POSTAL_ADDRESS = "postalAddress", AUTOFILL_HINT_POSTAL_CODE = "postalCode",
        AUTOFILL_HINT_CREDIT_CARD_NUMBER = "creditCardNumber",
        AUTOFILL_HINT_CREDIT_CARD_SECURITY_CODE = "creditCardSecurityCode",
        AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_DATE = "creditCardExpirationDate",
        AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_MONTH = "creditCardExpirationMonth",
        AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_YEAR = "creditCardExpirationYear",
        AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_DAY = "creditCardExpirationDay", AUTOFILL_HINT_PASSWORD_AUTO = "passwordAuto",
        AUTOFILL_HINT_CREDENTIAL_MANAGER = "credential";
    public static final int NO_ID = -1, VISIBLE = 0, INVISIBLE = 4, GONE = 8, MEASURED_SIZE_MASK = 0xffffff, MEASURED_STATE_MASK = 0xff000000,
        MEASURED_HEIGHT_STATE_SHIFT = 16, MEASURED_STATE_TOO_SMALL = 0x1000000;
    protected static final String VIEW_LOG_TAG = "View";
    protected static final int[] EMPTY_STATE_SET = {}, ENABLED_STATE_SET = {A.state_enabled},
        FOCUSED_STATE_SET = {A.state_focused}, SELECTED_STATE_SET = {A.state_selected},
        PRESSED_STATE_SET = {A.state_pressed}, WINDOW_FOCUSED_STATE_SET = {A.state_window_focused},
        ENABLED_FOCUSED_STATE_SET = {A.state_enabled, A.state_focused},
        ENABLED_SELECTED_STATE_SET = {A.state_enabled, A.state_selected},
        ENABLED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled},
        FOCUSED_SELECTED_STATE_SET = {A.state_focused, A.state_selected},
        FOCUSED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_focused},
        SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_selected},
        ENABLED_FOCUSED_SELECTED_STATE_SET = {A.state_enabled, A.state_focused, A.state_selected},
        ENABLED_FOCUSED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_focused},
        ENABLED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_selected},
        FOCUSED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_focused, A.state_selected},
        ENABLED_FOCUSED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_focused, A.state_selected},
        PRESSED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_pressed},
        PRESSED_SELECTED_STATE_SET = {A.state_selected, A.state_pressed},
        PRESSED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_selected, A.state_pressed},
        PRESSED_FOCUSED_STATE_SET = {A.state_focused, A.state_pressed},
        PRESSED_FOCUSED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_focused, A.state_pressed},
        PRESSED_FOCUSED_SELECTED_STATE_SET = {A.state_focused, A.state_selected, A.state_pressed},
        PRESSED_FOCUSED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_focused, A.state_selected, A.state_pressed},
        PRESSED_ENABLED_STATE_SET = {A.state_enabled, A.state_pressed},
        PRESSED_ENABLED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_pressed},
        PRESSED_ENABLED_SELECTED_STATE_SET = {A.state_enabled, A.state_selected, A.state_pressed},
        PRESSED_ENABLED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_selected, A.state_pressed},
        PRESSED_ENABLED_FOCUSED_STATE_SET = {A.state_enabled, A.state_focused, A.state_pressed},
        PRESSED_ENABLED_FOCUSED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_focused, A.state_pressed},
        PRESSED_ENABLED_FOCUSED_SELECTED_STATE_SET = {A.state_enabled, A.state_focused, A.state_selected, A.state_pressed},
        PRESSED_ENABLED_FOCUSED_SELECTED_WINDOW_FOCUSED_STATE_SET = {A.state_window_focused, A.state_enabled, A.state_focused, A.state_selected, A.state_pressed};

    public interface OnClickListener { void onClick(View view); }
    public interface OnLongClickListener {
        boolean onLongClick(View view);
        default boolean onLongClickUseDefaultHapticFeedback(View view) { return true; }
    }
    public interface OnContextClickListener { boolean onContextClick(View view); }
    public interface OnTouchListener { boolean onTouch(View view, MotionEvent event); }
    public interface OnHoverListener { boolean onHover(View view, MotionEvent event); }
    public interface OnGenericMotionListener { boolean onGenericMotion(View view, MotionEvent event); }
    public interface OnKeyListener { boolean onKey(View view, int code, KeyEvent event); }
    public interface OnUnhandledKeyEventListener { boolean onUnhandledKeyEvent(View view, KeyEvent event); }
    public interface OnDragListener { boolean onDrag(View view, DragEvent event); }
    public interface OnFocusChangeListener { void onFocusChange(View view, boolean has); }
    public interface OnCreateContextMenuListener { void onCreateContextMenu(ContextMenu menu, View view, ContextMenu.ContextMenuInfo info); }
    public interface OnSystemUiVisibilityChangeListener { void onSystemUiVisibilityChange(int visibility); }
    public interface OnApplyWindowInsetsListener { WindowInsets onApplyWindowInsets(View view, WindowInsets insets); }
    public interface OnCapturedPointerListener { boolean onCapturedPointer(View view, MotionEvent event); }
    public interface OnScrollChangeListener { void onScrollChange(View view, int x, int y, int oldX, int oldY); }
    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View view);
        void onViewDetachedFromWindow(View view);
    }
    public interface OnLayoutChangeListener {
        void onLayoutChange(View view, int left, int top, int right, int bottom, int oldLeft, int oldTop, int oldRight, int oldBottom);
    }

    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0, EXACTLY = 1 << 30, AT_MOST = 2 << 30;

        public static int makeMeasureSpec(int size, int mode) { return size & 0x3fffffff | mode & 0xc0000000; }
        public static int getMode(int spec) { return spec & 0xc0000000; }
        public static int getSize(int spec) { return spec & 0x3fffffff; }

        public static String toString(int spec) {
            int mode = getMode(spec);
            return "MeasureSpec: " + (mode == EXACTLY ? "EXACTLY " : mode == AT_MOST ? "AT_MOST " : "UNSPECIFIED ") + getSize(spec);
        }
    }

    public static class BaseSavedState extends AbsSavedState {
        public static final Parcelable.Creator<BaseSavedState> CREATOR = new Parcelable.ClassLoaderCreator<BaseSavedState>() {
            public BaseSavedState createFromParcel(Parcel in) { return new BaseSavedState(in); }
            public BaseSavedState createFromParcel(Parcel in, ClassLoader loader) { return new BaseSavedState(in, loader); }
            public BaseSavedState[] newArray(int size) { return new BaseSavedState[size]; }
        };

        public BaseSavedState(Parcel in) { super(in); }
        public BaseSavedState(Parcel in, ClassLoader loader) { super(in, loader); }
        public BaseSavedState(Parcelable above) { super(above); }
    }

    public static class DragShadowBuilder {
        private final View view;

        public DragShadowBuilder(View view) { this.view = view; }
        public DragShadowBuilder() { this(null); }
        public final View getView() { return view; }
        public void onProvideShadowMetrics(Point size, Point touch) {
            if (view == null) return;
            size.set(view.getWidth(), view.getHeight());
            touch.set(size.x / 2, size.y / 2);
        }
        public void onDrawShadow(Canvas canvas) { if (view != null) view.draw(canvas); }
    }

    public static class AccessibilityDelegate {
        public AccessibilityDelegate() {}
        public void sendAccessibilityEvent(View host, int type) { host.sendAccessibilityEventInternal(type); }
        public boolean performAccessibilityAction(View host, int action, Bundle arguments) { return host.performAccessibilityActionInternal(action, arguments); }
        public void sendAccessibilityEventUnchecked(View host, AccessibilityEvent event) {}
        public boolean dispatchPopulateAccessibilityEvent(View host, AccessibilityEvent event) { return host.populate(event); }
        public void onPopulateAccessibilityEvent(View host, AccessibilityEvent event) {}
        public void onInitializeAccessibilityEvent(View host, AccessibilityEvent event) { host.initialize(event); }
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) { host.initialize(info); }
        public boolean onRequestSendAccessibilityEvent(ViewGroup host, View child, AccessibilityEvent event) { return true; }
        public AccessibilityNodeProvider getAccessibilityNodeProvider(View host) { return null; }
    }

    /** What few views have, so that the others stay small. */
    private static final class More {
        OnClickListener click;
        OnLongClickListener longClick;
        OnContextClickListener contextClick;
        OnTouchListener touch;
        OnHoverListener hover;
        OnGenericMotionListener motion;
        OnKeyListener key;
        OnDragListener drag;
        OnFocusChangeListener focus;
        OnCreateContextMenuListener menu;
        OnApplyWindowInsetsListener insets;
        OnScrollChangeListener scroll;
        ArrayList<OnAttachStateChangeListener> attach;
        ArrayList<OnLayoutChangeListener> layout;
        SparseArray<Object> tags;
        TouchDelegate touchDelegate;
        AccessibilityDelegate accessibility;
        StateListAnimator animator;
        ViewOutlineProvider outline;
        boolean clipToOutline, noOutline;
        int ambient = 0xff000000, spot = 0xff000000;
        Rect clip;
        /** A circle outside of which nothing is seen: its middle and radius. */
        float[] reveal;
        android.graphics.RenderEffect effect;
        Paint layerPaint;
        android.graphics.RenderNode node;
        ViewPropertyAnimator mover;
        ViewTreeObserver waiting;
        ArrayList<Runnable> later;
        String transitionName;
        CharSequence tooltip, paneTitle, stateText;
        ColorStateList backTint, frontTint;
        PorterDuff.Mode backMode, frontMode;
        int frontGravity = Gravity.FILL;
        int nextUp = NO_ID, nextDown = NO_ID, nextLeft = NO_ID, nextRight = NO_ID, nextForward = NO_ID, labelFor = NO_ID;
        int nested;
        ViewParent nestedParent;
        PointerIcon pointer;
        long awakeUntil;
        Drawable thumb, thumbAcross;
    }

    /** How a view is moved, turned and scaled. Most are not. */
    static final class Place {
        float x, y, z, lift, turn, turnX, turnY, scaleX = 1, scaleY = 1, alpha = 1, fade = 1, pivotX, pivotY, camera = 1280;
        boolean pivot, stale = true;
        Matrix matrix, back;
    }

    private static final int WILL_NOT_DRAW = 1, CLICK = 2, LONG_CLICK = 4, CONTEXT_CLICK = 8, DISABLED = 0x10, FOCUS = 0x20, FOCUS_TOUCH = 0x40, SELECTED = 0x80,
        ACTIVATED = 0x100, PRESSED = 0x200, HOVERED = 0x400, FOCUSED = 0x800, FORCE_LAYOUT = 0x1000, LAYOUT_NEEDED = 0x2000, DUPLICATE = 0x4000,
        SAVE_OFF = 0x8000, LONG_DONE = 0x10000, PREPRESSED = 0x20000, FILTER_OBSCURED = 0x40000, KEEP_ON = 0x80000, NO_SOUND = 0x100000, NO_HAPTIC = 0x200000,
        BAR_Y = 0x400000, BAR_X = 0x800000, FITS = 0x1000000, LAID_OUT = 0x2000000, STATES_STALE = 0x4000000, TRANSIENT = 0x8000000, NESTED = 0x10000000,
        MEASURED = 0x20000000, FOCUS_AUTO = 0x40000000, NO_FADE = 0x80000000;

    private final Context context;
    private final Resources resources;
    private int flags = FOCUS_AUTO | STATES_STALE;
    private int visibility, id = NO_ID;
    private int left, top, right, bottom, scrollX, scrollY;
    private int padLeft, padTop, padRight, padBottom;
    private int measuredWidth, measuredHeight, minWidth, minHeight, specWidth = -1, specHeight = -1;
    ViewGroup.LayoutParams params;
    ViewParent parent;
    /** The window that this is in, or null. */
    ViewRoot root;
    private Drawable background, foreground;
    private int backgroundResource, overScroll = OVER_SCROLL_IF_CONTENT_SCROLLS, layer, textDirection, textAlignment, direction = LAYOUT_DIRECTION_INHERIT,
        accessible, liveRegion, systemUi, barStyle;
    private CharSequence description;
    private Object tag;
    private More more;
    Place place;
    private Animation animation;
    private int[] states;
    /** What was drawn last, as long as nothing in it has changed. */
    private Canvas record;
    private boolean recorded;

    private static final int[] LOOK = {attr.id, attr.tag, attr.background, attr.padding, attr.paddingLeft, attr.paddingTop, attr.paddingRight, attr.paddingBottom,
        attr.paddingStart, attr.paddingEnd, attr.visibility, attr.clickable, attr.longClickable, attr.focusable, attr.focusableInTouchMode, attr.enabled,
        attr.minWidth, attr.minHeight, attr.onClick, attr.contentDescription, attr.alpha, attr.elevation, attr.foreground, attr.scrollX, attr.scrollY,
        attr.scrollbars, attr.fadeScrollbars, attr.keepScreenOn, attr.duplicateParentState, attr.saveEnabled, attr.fitsSystemWindows, attr.rotation,
        attr.scaleX, attr.scaleY, attr.translationX, attr.translationY, attr.translationZ, attr.transformPivotX, attr.transformPivotY, attr.overScrollMode,
        attr.nextFocusUp, attr.nextFocusDown, attr.nextFocusLeft, attr.nextFocusRight, attr.nextFocusForward, attr.backgroundTint, attr.backgroundTintMode,
        attr.foregroundTint, attr.foregroundGravity, attr.stateListAnimator, attr.transitionName, attr.nestedScrollingEnabled, attr.importantForAccessibility,
        attr.layoutDirection, attr.textAlignment, attr.textDirection, attr.soundEffectsEnabled, attr.hapticFeedbackEnabled, attr.contextClickable, attr.rotationX,
        attr.rotationY, attr.paddingHorizontal, attr.paddingVertical, attr.tooltipText, attr.outlineProvider, attr.labelFor, attr.scrollbarStyle,
        attr.accessibilityLiveRegion, attr.filterTouchesWhenObscured, attr.foregroundTintMode};

    public View(Context context) {
        this.context = context;
        resources = context == null ? null : context.getResources();
    }

    public View(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public View(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public View(Context context, AttributeSet attrs, int style, int otherwise) {
        this(context);
        if (attrs == null && style == 0 && otherwise == 0) return;
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        int l = Integer.MIN_VALUE, t = l, r = l, b = l, start = l, end = l, all = -1, across = -1, along = -1, sx = 0, sy = 0;
        for (int k = 0, n = a.getIndexCount(); k < n; k++) {
            int i = a.getIndex(k);
            switch (i) {
                case 0: id = a.getResourceId(i, NO_ID); break;
                case 1: tag = a.getText(i); break;
                case 2:
                    backgroundResource = a.getResourceId(i, 0);
                    background = a.getDrawable(i);
                    break;
                case 3: all = a.getDimensionPixelSize(i, -1); break;
                case 4: l = a.getDimensionPixelSize(i, 0); break;
                case 5: t = a.getDimensionPixelSize(i, 0); break;
                case 6: r = a.getDimensionPixelSize(i, 0); break;
                case 7: b = a.getDimensionPixelSize(i, 0); break;
                case 8: start = a.getDimensionPixelSize(i, 0); break;
                case 9: end = a.getDimensionPixelSize(i, 0); break;
                case 10: visibility = new int[] {VISIBLE, INVISIBLE, GONE}[a.getInt(i, 0) % 3]; break;
                case 11: flag(CLICK, a.getBoolean(i, false)); break;
                case 12: flag(LONG_CLICK, a.getBoolean(i, false)); break;
                case 13:
                    android.util.TypedValue value = new android.util.TypedValue();
                    a.getValue(i, value);
                    setFocusable(value.type == android.util.TypedValue.TYPE_INT_BOOLEAN ? value.data != 0 ? FOCUSABLE : NOT_FOCUSABLE : value.data);
                    break;
                case 14: if (a.getBoolean(i, false)) setFocusableInTouchMode(true); break;
                case 15: flag(DISABLED, !a.getBoolean(i, true)); break;
                case 16: minWidth = a.getDimensionPixelSize(i, 0); break;
                case 17: minHeight = a.getDimensionPixelSize(i, 0); break;
                case 18:
                    String name = a.getString(i);
                    if (name != null) setOnClickListener(new Named(name));
                    break;
                case 19: description = a.getText(i); break;
                case 20: setAlpha(a.getFloat(i, 1)); break;
                case 21: place().z = a.getDimension(i, 0); break;
                case 22: foreground = a.getDrawable(i); break;
                case 23: sx = a.getDimensionPixelOffset(i, 0); break;
                case 24: sy = a.getDimensionPixelOffset(i, 0); break;
                case 25:
                    int bars = a.getInt(i, 0);
                    flag(BAR_X, (bars & 0x100) != 0);
                    flag(BAR_Y, (bars & 0x200) != 0);
                    break;
                case 26: flag(NO_FADE, !a.getBoolean(i, true)); break;
                case 27: flag(KEEP_ON, a.getBoolean(i, false)); break;
                case 28: flag(DUPLICATE, a.getBoolean(i, false)); break;
                case 29: flag(SAVE_OFF, !a.getBoolean(i, true)); break;
                case 30: flag(FITS, a.getBoolean(i, false)); break;
                case 31: setRotation(a.getFloat(i, 0)); break;
                case 32: setScaleX(a.getFloat(i, 1)); break;
                case 33: setScaleY(a.getFloat(i, 1)); break;
                case 34: setTranslationX(a.getDimension(i, 0)); break;
                case 35: setTranslationY(a.getDimension(i, 0)); break;
                case 36: setTranslationZ(a.getDimension(i, 0)); break;
                case 37: setPivotX(a.getDimension(i, 0)); break;
                case 38: setPivotY(a.getDimension(i, 0)); break;
                case 39: overScroll = a.getInt(i, OVER_SCROLL_IF_CONTENT_SCROLLS); break;
                case 40: more().nextUp = a.getResourceId(i, NO_ID); break;
                case 41: more().nextDown = a.getResourceId(i, NO_ID); break;
                case 42: more().nextLeft = a.getResourceId(i, NO_ID); break;
                case 43: more().nextRight = a.getResourceId(i, NO_ID); break;
                case 44: more().nextForward = a.getResourceId(i, NO_ID); break;
                case 45: more().backTint = a.getColorStateList(i); break;
                case 46: more().backMode = mode(a.getInt(i, -1)); break;
                case 47: more().frontTint = a.getColorStateList(i); break;
                case 48: more().frontGravity = a.getInt(i, Gravity.FILL); break;
                case 49:
                    int animator = a.getResourceId(i, 0);
                    if (animator != 0) setStateListAnimator(android.animation.AnimatorInflater.loadStateListAnimator(context, animator));
                    break;
                case 50: more().transitionName = a.getString(i); break;
                case 51: flag(NESTED, a.getBoolean(i, false)); break;
                case 52: accessible = a.getInt(i, 0); break;
                case 53: direction = a.getInt(i, LAYOUT_DIRECTION_INHERIT); break;
                case 54: textAlignment = a.getInt(i, 0); break;
                case 55: textDirection = a.getInt(i, 0); break;
                case 56: flag(NO_SOUND, !a.getBoolean(i, true)); break;
                case 57: flag(NO_HAPTIC, !a.getBoolean(i, true)); break;
                case 58: flag(CONTEXT_CLICK, a.getBoolean(i, false)); break;
                case 59: setRotationX(a.getFloat(i, 0)); break;
                case 60: setRotationY(a.getFloat(i, 0)); break;
                case 61: across = a.getDimensionPixelSize(i, 0); break;
                case 62: along = a.getDimensionPixelSize(i, 0); break;
                case 63: more().tooltip = a.getText(i); break;
                case 64:
                    ViewOutlineProvider[] kinds = {ViewOutlineProvider.BACKGROUND, null, ViewOutlineProvider.BOUNDS, ViewOutlineProvider.PADDED_BOUNDS};
                    setOutlineProvider(kinds[a.getInt(i, 0) & 3]);
                    break;
                case 65: more().labelFor = a.getResourceId(i, NO_ID); break;
                case 66: barStyle = a.getInt(i, 0); break;
                case 67: liveRegion = a.getInt(i, 0); break;
                case 68: flag(FILTER_OBSCURED, a.getBoolean(i, false)); break;
                case 69: more().frontMode = mode(a.getInt(i, -1)); break;
            }
        }
        a.recycle();
        if (background != null) {
            background.setCallback(this);
            Rect own = new Rect();
            if (background.getPadding(own)) petrelPad(own.left, own.top, own.right, own.bottom);
            tintBackground();
        }
        if (foreground != null) {
            foreground.setCallback(this);
            tintForeground();
        }
        if (all >= 0) l = r = t = b = all;
        if (across >= 0) l = r = across;
        if (along >= 0) t = b = along;
        if (start != Integer.MIN_VALUE) l = start;
        if (end != Integer.MIN_VALUE) r = end;
        int none = Integer.MIN_VALUE;
        petrelPad(l == none ? padLeft : l, t == none ? padTop : t, r == none ? padRight : r, b == none ? padBottom : b);
        scrollX = sx;
        scrollY = sy;
    }

    /** A method of the activity that the layout names. */
    private final class Named implements OnClickListener {
        private final String name;
        private Method method;
        private Object owner;

        Named(String name) { this.name = name; }

        public void onClick(View view) {
            try {
                for (Context c = context; method == null && c != null; c = c instanceof android.content.ContextWrapper ? ((android.content.ContextWrapper) c).getBaseContext() : null) {
                    try {
                        method = c.getClass().getMethod(name, View.class);
                        owner = c;
                    } catch (NoSuchMethodException e) {
                        // Then perhaps the context below has it.
                    }
                }
                if (method == null) throw new IllegalStateException("Could not find method " + name + "(View) in a parent or ancestor Context for android:onClick");
                method.invoke(owner, view);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Could not execute non-public method for android:onClick", e);
            } catch (InvocationTargetException e) {
                throw new IllegalStateException("Could not execute method for android:onClick", e);
            }
        }
    }

    static PorterDuff.Mode mode(int number) {
        switch (number) {
            case 3: return PorterDuff.Mode.SRC_OVER;
            case 5: return PorterDuff.Mode.SRC_IN;
            case 9: return PorterDuff.Mode.SRC_ATOP;
            case 14: return PorterDuff.Mode.MULTIPLY;
            case 15: return PorterDuff.Mode.SCREEN;
            case 16: return PorterDuff.Mode.ADD;
        }
        return null;
    }

    private More more() { return more == null ? more = new More() : more; }
    private Place place() { return place == null ? place = new Place() : place; }
    private boolean is(int flag) { return (flags & flag) != 0; }
    private void flag(int flag, boolean on) { flags = on ? flags | flag : flags & ~flag; }

    // ---- What it is

    public final Context getContext() { return context; }
    public Resources getResources() { return resources; }
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public long getUniqueDrawingId() { return System.identityHashCode(this); }
    public int getSourceLayoutResId() { return 0; }
    public int getExplicitStyle(int attribute) { return 0; }
    public int[] getAttributeResolutionStack(int attribute) { return new int[0]; }
    public Map<Integer, Integer> getAttributeSourceResourceMap() { return Collections.emptyMap(); }
    public final void saveAttributeDataForStyleable(Context context, int[] styleable, AttributeSet set, TypedArray a, int style, int otherwise) {}
    public Object getTag() { return tag; }
    public void setTag(Object tag) { this.tag = tag; }
    public Object getTag(int key) { return more == null || more.tags == null ? null : more.tags.get(key); }

    public void setTag(int key, Object value) {
        if (key >>> 24 < 2) throw new IllegalArgumentException("The key must be an application-specific resource id.");
        if (more().tags == null) more.tags = new SparseArray<>(2);
        more.tags.put(key, value);
    }

    public final ViewParent getParent() { return parent; }
    void petrelParent(ViewParent parent) { this.parent = parent; }
    public ViewParent getParentForAccessibility() { return parent; }
    public View getRootView() {
        View view = this;
        while (view.parent instanceof View) view = (View) view.parent;
        return view;
    }

    public ViewGroup.LayoutParams getLayoutParams() { return params; }

    public void setLayoutParams(ViewGroup.LayoutParams params) {
        if (params == null) throw new NullPointerException("Layout parameters cannot be null");
        this.params = params;
        params.resolveLayoutDirection(LAYOUT_DIRECTION_LTR);
        if (parent instanceof ViewGroup) ((ViewGroup) parent).onSetLayoutParams(this, params);
        requestLayout();
    }

    public int getVisibility() { return visibility; }

    public void setVisibility(int visibility) {
        if (this.visibility == visibility) return;
        int old = this.visibility;
        this.visibility = visibility;
        if (visibility != VISIBLE && hasFocus()) {
            clearFocus();
        }
        if (parent instanceof ViewGroup) ((ViewGroup) parent).petrelSeen(this, old, visibility);
        if (old == GONE || visibility == GONE) requestLayout();
        invalidate();
        if (parent instanceof View) ((View) parent).invalidate();
        if (root == null) return;
        dispatchVisibilityChanged(this, visibility);
        boolean window = root.view == this;
        if (window) dispatchWindowVisibilityChanged(root.visibility());
        if (window || root.visibility() == VISIBLE && (!(parent instanceof View) || ((View) parent).isShown())) petrelAggregated(visibility == VISIBLE);
    }

    /** Tells it and what is in it whether all of this can be seen. Who is hidden anyway only hears of the bad news. */
    boolean petrelAggregated(boolean on) {
        boolean self = visibility == VISIBLE;
        if (self || !on) onVisibilityAggregated(on);
        return self && on;
    }

    protected void dispatchVisibilityChanged(View changed, int visibility) { onVisibilityChanged(changed, visibility); }
    protected void onVisibilityChanged(View changed, int visibility) {}
    public void onVisibilityAggregated(boolean visible) { if (background != null) background.setVisible(visible, false); }
    public void setTransitionVisibility(int visibility) { setVisibility(visibility); }

    public boolean isShown() {
        for (View view = this; ; view = (View) view.parent) {
            if (view.visibility != VISIBLE || view.parent == null) return false;
            if (!(view.parent instanceof View)) return true;
        }
    }

    public boolean isEnabled() { return !is(DISABLED); }

    public void setEnabled(boolean on) {
        if (on == isEnabled()) return;
        flag(DISABLED, !on);
        if (!on) cancelPendingInputEvents();
        refreshDrawableState();
        invalidate();
    }

    public boolean isClickable() { return is(CLICK); }
    public void setClickable(boolean on) { flag(CLICK, on); }
    public boolean isLongClickable() { return is(LONG_CLICK); }
    public void setLongClickable(boolean on) { flag(LONG_CLICK, on); }
    public boolean isContextClickable() { return is(CONTEXT_CLICK); }
    public void setContextClickable(boolean on) { flag(CONTEXT_CLICK, on); }
    public void setAllowClickWhenDisabled(boolean on) {}
    public boolean isSelected() { return is(SELECTED); }

    public void setSelected(boolean on) {
        if (is(SELECTED) == on) return;
        flag(SELECTED, on);
        invalidate();
        refreshDrawableState();
        dispatchSetSelected(on);
    }

    protected void dispatchSetSelected(boolean on) {}
    public boolean isActivated() { return is(ACTIVATED); }

    public void setActivated(boolean on) {
        if (is(ACTIVATED) == on) return;
        flag(ACTIVATED, on);
        invalidate();
        refreshDrawableState();
        dispatchSetActivated(on);
    }

    protected void dispatchSetActivated(boolean on) {}
    public boolean isPressed() { return is(PRESSED); }

    public void setPressed(boolean on) {
        boolean changed = is(PRESSED) != on;
        flag(PRESSED, on);
        if (changed) refreshDrawableState();
        dispatchSetPressed(on);
    }

    private void press(boolean on, float x, float y) {
        if (on) drawableHotspotChanged(x, y);
        setPressed(on);
    }

    protected void dispatchSetPressed(boolean on) {}
    public boolean isHovered() { return is(HOVERED); }

    public void setHovered(boolean on) {
        if (is(HOVERED) == on) return;
        flag(HOVERED, on);
        refreshDrawableState();
        onHoverChanged(on);
    }

    public void onHoverChanged(boolean on) {}
    public boolean getKeepScreenOn() { return is(KEEP_ON); }
    public void setKeepScreenOn(boolean on) { flag(KEEP_ON, on); }
    public boolean isSoundEffectsEnabled() { return !is(NO_SOUND); }
    public void setSoundEffectsEnabled(boolean on) { flag(NO_SOUND, !on); }
    public boolean isHapticFeedbackEnabled() { return !is(NO_HAPTIC); }
    public void setHapticFeedbackEnabled(boolean on) { flag(NO_HAPTIC, !on); }
    public void playSoundEffect(int effect) {}
    public boolean performHapticFeedback(int kind) { return performHapticFeedback(kind, 0); }

    public boolean performHapticFeedback(int kind, int flags) {
        if (is(NO_HAPTIC) && (flags & HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING) == 0) return false;
        petrel.Host.vibrate(kind == HapticFeedbackConstants.LONG_PRESS ? 20 : 8);
        return true;
    }

    public CharSequence getContentDescription() { return description; }
    public void setContentDescription(CharSequence text) { description = text; }
    public CharSequence getStateDescription() { return more == null ? null : more.stateText; }
    public void setStateDescription(CharSequence text) { more().stateText = text; }
    public CharSequence getTooltipText() { return more == null ? null : more.tooltip; }
    public void setTooltipText(CharSequence text) { more().tooltip = text == null || text.length() == 0 ? null : text; if (more.tooltip != null) setLongClickable(true); }
    public CharSequence getAccessibilityPaneTitle() { return more == null ? null : more.paneTitle; }
    public void setAccessibilityPaneTitle(CharSequence text) { more().paneTitle = text; }
    public String getTransitionName() { return more == null ? null : more.transitionName; }
    public final void setTransitionName(String name) { more().transitionName = name; }
    public int getLabelFor() { return more == null ? NO_ID : more.labelFor; }
    public void setLabelFor(int id) { more().labelFor = id; }

    public final <T extends View> T findViewById(int id) { return id == NO_ID ? null : (T) petrelFind(id); }

    public final <T extends View> T requireViewById(int id) {
        T view = findViewById(id);
        if (view == null) throw new IllegalArgumentException("ID does not reference a View inside this View");
        return view;
    }

    protected View petrelFind(int id) { return this.id == id ? this : null; }
    protected View petrelFindTag(Object tag) { return tag.equals(this.tag) ? this : null; }
    public final <T extends View> T findViewWithTag(Object tag) { return tag == null ? null : (T) petrelFindTag(tag); }
    public void findViewsWithText(ArrayList<View> out, CharSequence text, int flags) {
        if ((flags & FIND_VIEWS_WITH_CONTENT_DESCRIPTION) != 0 && description != null && description.toString().toLowerCase().contains(text.toString().toLowerCase())) out.add(this);
    }

    // ---- Measuring

    public static int getDefaultSize(int size, int spec) { return MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED ? size : MeasureSpec.getSize(spec); }
    public static int resolveSize(int size, int spec) { return resolveSizeAndState(size, spec, 0) & MEASURED_SIZE_MASK; }

    public static int resolveSizeAndState(int size, int spec, int state) {
        int mode = spec & 0xc0000000, room = spec & 0x3fffffff;
        int out = mode == MeasureSpec.EXACTLY ? room : mode == MeasureSpec.AT_MOST && room < size ? room | MEASURED_STATE_TOO_SMALL : size;
        return out | state & MEASURED_STATE_MASK;
    }

    public static int combineMeasuredStates(int one, int other) { return one | other; }

    public final void measure(int width, int height) {
        if ((flags & FORCE_LAYOUT) == 0 && width == specWidth && height == specHeight) return;
        boolean exact = (width & 0xc0000000) == MeasureSpec.EXACTLY && (height & 0xc0000000) == MeasureSpec.EXACTLY;
        // A view that is as large as it has to be does not care what the limit was called before.
        if ((flags & FORCE_LAYOUT) == 0 && exact && specWidth != -1 && measuredWidth == (width & 0x3fffffff) && measuredHeight == (height & 0x3fffffff)) {
            specWidth = width;
            specHeight = height;
            return;
        }
        flags &= ~MEASURED;
        onMeasure(width, height);
        if ((flags & MEASURED) == 0) throw new IllegalStateException("View with id " + id + ": " + getClass().getName() + "#onMeasure() did not set the measured dimension by calling setMeasuredDimension()");
        flags |= LAYOUT_NEEDED;
        specWidth = width;
        specHeight = height;
    }

    protected void onMeasure(int width, int height) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), width), getDefaultSize(getSuggestedMinimumHeight(), height));
    }

    protected final void setMeasuredDimension(int width, int height) {
        measuredWidth = width;
        measuredHeight = height;
        flags |= MEASURED;
    }

    protected int getSuggestedMinimumWidth() { return background == null ? minWidth : Math.max(minWidth, background.getMinimumWidth()); }
    protected int getSuggestedMinimumHeight() { return background == null ? minHeight : Math.max(minHeight, background.getMinimumHeight()); }
    public int getMinimumWidth() { return minWidth; }
    public int getMinimumHeight() { return minHeight; }

    public void setMinimumWidth(int width) {
        minWidth = width;
        requestLayout();
    }

    public void setMinimumHeight(int height) {
        minHeight = height;
        requestLayout();
    }

    public final int getMeasuredWidth() { return measuredWidth & MEASURED_SIZE_MASK; }
    public final int getMeasuredHeight() { return measuredHeight & MEASURED_SIZE_MASK; }
    public final int getMeasuredWidthAndState() { return measuredWidth; }
    public final int getMeasuredHeightAndState() { return measuredHeight; }
    public final int getMeasuredState() { return measuredWidth & MEASURED_STATE_MASK | measuredHeight >> MEASURED_HEIGHT_STATE_SHIFT & 0xff00; }
    public int getBaseline() { return -1; }

    public void requestLayout() {
        flags |= FORCE_LAYOUT | LAYOUT_NEEDED;
        petrelDirty();
        if (parent != null && !parent.isLayoutRequested()) parent.requestLayout();
    }

    public void forceLayout() { flags |= FORCE_LAYOUT | LAYOUT_NEEDED; }
    public boolean isLayoutRequested() { return is(FORCE_LAYOUT); }
    public boolean isInLayout() { return root != null && root.inLayout; }
    public boolean isLaidOut() { return is(LAID_OUT) && root != null; }

    public void layout(int l, int t, int r, int b) {
        int oldLeft = left, oldTop = top, oldRight = right, oldBottom = bottom;
        boolean changed = setFrame(l, t, r, b);
        if (changed || is(LAYOUT_NEEDED)) {
            onLayout(changed, l, t, r, b);
            flags &= ~LAYOUT_NEEDED;
            if (more != null && more.layout != null) {
                for (Object one : more.layout.toArray()) ((OnLayoutChangeListener) one).onLayoutChange(this, l, t, r, b, oldLeft, oldTop, oldRight, oldBottom);
            }
        }
        flags = flags & ~FORCE_LAYOUT | LAID_OUT;
    }

    protected boolean setFrame(int l, int t, int r, int b) {
        if (l == left && t == top && r == right && b == bottom) return false;
        int width = right - left, height = bottom - top;
        left = l;
        top = t;
        right = r;
        bottom = b;
        if (place != null) place.stale = true;
        if (r - l != width || b - t != height) {
            petrelDirty();
            resized(r - l, b - t, width, height);
        } else if (parent instanceof View) {
            ((View) parent).petrelDirty();
        }
        return true;
    }

    private void resized(int width, int height, int oldWidth, int oldHeight) {
        if (background != null) background.setBounds(0, 0, width, height);
        if (foreground != null) placeForeground();
        onSizeChanged(width, height, oldWidth, oldHeight);
        if (more != null && more.outline != null && more.clipToOutline) petrelDirty();
    }

    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {}

    public void addOnLayoutChangeListener(OnLayoutChangeListener one) {
        if (more().layout == null) more.layout = new ArrayList<>(2);
        if (!more.layout.contains(one)) more.layout.add(one);
    }

    public void removeOnLayoutChangeListener(OnLayoutChangeListener one) { if (more != null && more.layout != null) more.layout.remove(one); }

    public final int getLeft() { return left; }
    public final int getTop() { return top; }
    public final int getRight() { return right; }
    public final int getBottom() { return bottom; }
    public final int getWidth() { return right - left; }
    public final int getHeight() { return bottom - top; }
    public final void setLeft(int value) { setFrame(value, top, right, bottom); }
    public final void setTop(int value) { setFrame(left, value, right, bottom); }
    public final void setRight(int value) { setFrame(left, top, value, bottom); }
    public final void setBottom(int value) { setFrame(left, top, right, value); }
    public final void setLeftTopRightBottom(int l, int t, int r, int b) { setFrame(l, t, r, b); }

    public void offsetLeftAndRight(int by) {
        if (by == 0) return;
        left += by;
        right += by;
        if (parent instanceof View) ((View) parent).petrelDirty();
    }

    public void offsetTopAndBottom(int by) {
        if (by == 0) return;
        top += by;
        bottom += by;
        if (parent instanceof View) ((View) parent).petrelDirty();
    }

    // ---- Space around the content

    public int getPaddingLeft() { return padLeft; }
    public int getPaddingTop() { return padTop; }
    public int getPaddingRight() { return padRight; }
    public int getPaddingBottom() { return padBottom; }
    public int getPaddingStart() { return padLeft; }
    public int getPaddingEnd() { return padRight; }
    public boolean isPaddingRelative() { return false; }
    public void setPaddingRelative(int start, int top, int end, int bottom) { setPadding(start, top, end, bottom); }
    public void setPadding(int left, int top, int right, int bottom) { petrelPad(left, top, right, bottom); }

    private void petrelPad(int l, int t, int r, int b) {
        if (l == padLeft && t == padTop && r == padRight && b == padBottom) return;
        padLeft = l;
        padTop = t;
        padRight = r;
        padBottom = b;
        requestLayout();
        invalidate();
    }

    protected boolean isPaddingOffsetRequired() { return false; }
    protected int getLeftPaddingOffset() { return 0; }
    protected int getRightPaddingOffset() { return 0; }
    protected int getTopPaddingOffset() { return 0; }
    protected int getBottomPaddingOffset() { return 0; }

    public int getLayoutDirection() { return LAYOUT_DIRECTION_LTR; }
    public int getRawLayoutDirection() { return direction; }
    public void setLayoutDirection(int direction) { this.direction = direction; }
    public boolean canResolveLayoutDirection() { return true; }
    public boolean isLayoutDirectionResolved() { return true; }
    public void onRtlPropertiesChanged(int direction) {}
    public int getTextDirection() { return textDirection == 0 ? TEXT_DIRECTION_FIRST_STRONG : textDirection; }
    public void setTextDirection(int direction) { textDirection = direction; }
    public boolean canResolveTextDirection() { return true; }
    public boolean isTextDirectionResolved() { return true; }
    public int getTextAlignment() { return textAlignment == 0 ? TEXT_ALIGNMENT_GRAVITY : textAlignment; }

    public void setTextAlignment(int alignment) {
        if (alignment == textAlignment) return;
        textAlignment = alignment;
        requestLayout();
        invalidate();
    }

    public boolean canResolveTextAlignment() { return true; }
    public boolean isTextAlignmentResolved() { return true; }

    // ---- Moving, turning and scaling

    private void moved() {
        place.stale = true;
        if (parent instanceof View) ((View) parent).petrelDirty();
        else petrelDirty();
    }

    public float getX() { return left + getTranslationX(); }
    public float getY() { return top + getTranslationY(); }
    public float getZ() { return place == null ? 0 : place.z + place.lift; }
    public void setX(float x) { setTranslationX(x - left); }
    public void setY(float y) { setTranslationY(y - top); }
    public void setZ(float z) { setTranslationZ(z - getElevation()); }
    public float getTranslationX() { return place == null ? 0 : place.x; }
    public float getTranslationY() { return place == null ? 0 : place.y; }
    public float getTranslationZ() { return place == null ? 0 : place.lift; }
    public float getElevation() { return place == null ? 0 : place.z; }
    public float getRotation() { return place == null ? 0 : place.turn; }
    public float getRotationX() { return place == null ? 0 : place.turnX; }
    public float getRotationY() { return place == null ? 0 : place.turnY; }
    public float getScaleX() { return place == null ? 1 : place.scaleX; }
    public float getScaleY() { return place == null ? 1 : place.scaleY; }
    public float getAlpha() { return place == null ? 1 : place.alpha; }
    public float getTransitionAlpha() { return place == null ? 1 : place.fade; }
    public float getPivotX() { return place != null && place.pivot ? place.pivotX : getWidth() / 2f; }
    public float getPivotY() { return place != null && place.pivot ? place.pivotY : getHeight() / 2f; }
    public boolean isPivotSet() { return place != null && place.pivot; }
    public float getCameraDistance() { return place == null ? 1280 : place.camera; }
    public void setCameraDistance(float distance) { place().camera = distance; }

    public void setTranslationX(float x) {
        if (x == getTranslationX()) return;
        place().x = x;
        moved();
    }

    public void setTranslationY(float y) {
        if (y == getTranslationY()) return;
        place().y = y;
        moved();
    }

    public void setTranslationZ(float z) {
        if (z == getTranslationZ()) return;
        place().lift = z;
        moved();
    }

    public void setElevation(float z) {
        if (z == getElevation()) return;
        place().z = z;
        moved();
    }

    public void setRotation(float degrees) {
        if (degrees == getRotation()) return;
        place().turn = degrees;
        moved();
    }

    public void setRotationX(float degrees) {
        if (degrees == getRotationX()) return;
        place().turnX = degrees;
        moved();
    }

    public void setRotationY(float degrees) {
        if (degrees == getRotationY()) return;
        place().turnY = degrees;
        moved();
    }

    public void setScaleX(float scale) {
        if (scale == getScaleX()) return;
        place().scaleX = scale;
        moved();
    }

    public void setScaleY(float scale) {
        if (scale == getScaleY()) return;
        place().scaleY = scale;
        moved();
    }

    public void setAlpha(float alpha) {
        alpha = Math.max(0, Math.min(1, alpha));
        if (alpha == getAlpha()) return;
        place().alpha = alpha;
        if (onSetAlpha((int) (alpha * 255))) petrelDirty();
        moved();
    }

    protected boolean onSetAlpha(int alpha) { return false; }

    public void setTransitionAlpha(float alpha) {
        place().fade = alpha;
        moved();
    }

    public void setPivotX(float x) { pivot(x, getPivotY()); }
    public void setPivotY(float y) { pivot(getPivotX(), y); }

    private void pivot(float x, float y) {
        place().pivot = true;
        place.pivotX = x;
        place.pivotY = y;
        moved();
    }

    public void resetPivot() {
        if (place == null) return;
        place.pivot = false;
        moved();
    }

    boolean turned() {
        Place p = place;
        return p != null && (p.turn != 0 || p.scaleX != 1 || p.scaleY != 1 || p.turnX != 0 || p.turnY != 0);
    }

    /** Where a point of this lies in the parent, counted from its top left corner. There is no depth: turning around the other axes makes it narrower. */
    public Matrix getMatrix() {
        Place p = place;
        if (p == null) return IDENTITY;
        if (p.stale || p.matrix == null) {
            if (p.matrix == null) p.matrix = new Matrix();
            float px = getPivotX(), py = getPivotY();
            p.matrix.reset();
            if (turned()) {
                float narrow = (float) Math.cos(Math.toRadians(p.turnY)), low = (float) Math.cos(Math.toRadians(p.turnX));
                p.matrix.setScale(p.scaleX * narrow, p.scaleY * low, px, py);
                p.matrix.postRotate(p.turn, px, py);
            }
            p.matrix.postTranslate(p.x, p.y);
            p.back = null;
            p.stale = false;
        }
        return p.matrix;
    }

    private static final Matrix IDENTITY = new Matrix();

    /** The way back, or null if there is none. */
    Matrix back() {
        Matrix matrix = getMatrix();
        if (place.back == null) {
            place.back = new Matrix();
            if (!matrix.invert(place.back)) place.back.setScale(0, 0);
        }
        return place.back;
    }

    public void transformMatrixToGlobal(Matrix matrix) {
        if (parent instanceof View) {
            View up = (View) parent;
            up.transformMatrixToGlobal(matrix);
            matrix.preTranslate(-up.scrollX, -up.scrollY);
        }
        matrix.preTranslate(left, top);
        matrix.preConcat(getMatrix());
    }

    public void transformMatrixToLocal(Matrix matrix) {
        Matrix all = new Matrix(), back = new Matrix();
        transformMatrixToGlobal(all);
        if (all.invert(back)) matrix.postConcat(back);
    }

    public void setAnimationMatrix(Matrix matrix) {}
    public Matrix getAnimationMatrix() { return null; }
    public boolean hasOverlappingRendering() { return true; }
    public void forceHasOverlappingRendering(boolean has) {}
    public final boolean getHasOverlappingRendering() { return hasOverlappingRendering(); }

    public static final Property<View, Float> ALPHA = new FloatProperty<View>("alpha") {
        public Float get(View view) { return view.getAlpha(); }
        public void setValue(View view, float value) { view.setAlpha(value); }
    };
    public static final Property<View, Float> TRANSLATION_X = new FloatProperty<View>("translationX") {
        public Float get(View view) { return view.getTranslationX(); }
        public void setValue(View view, float value) { view.setTranslationX(value); }
    };
    public static final Property<View, Float> TRANSLATION_Y = new FloatProperty<View>("translationY") {
        public Float get(View view) { return view.getTranslationY(); }
        public void setValue(View view, float value) { view.setTranslationY(value); }
    };
    public static final Property<View, Float> TRANSLATION_Z = new FloatProperty<View>("translationZ") {
        public Float get(View view) { return view.getTranslationZ(); }
        public void setValue(View view, float value) { view.setTranslationZ(value); }
    };
    public static final Property<View, Float> X = new FloatProperty<View>("x") {
        public Float get(View view) { return view.getX(); }
        public void setValue(View view, float value) { view.setX(value); }
    };
    public static final Property<View, Float> Y = new FloatProperty<View>("y") {
        public Float get(View view) { return view.getY(); }
        public void setValue(View view, float value) { view.setY(value); }
    };
    public static final Property<View, Float> Z = new FloatProperty<View>("z") {
        public Float get(View view) { return view.getZ(); }
        public void setValue(View view, float value) { view.setZ(value); }
    };
    public static final Property<View, Float> ROTATION = new FloatProperty<View>("rotation") {
        public Float get(View view) { return view.getRotation(); }
        public void setValue(View view, float value) { view.setRotation(value); }
    };
    public static final Property<View, Float> ROTATION_X = new FloatProperty<View>("rotationX") {
        public Float get(View view) { return view.getRotationX(); }
        public void setValue(View view, float value) { view.setRotationX(value); }
    };
    public static final Property<View, Float> ROTATION_Y = new FloatProperty<View>("rotationY") {
        public Float get(View view) { return view.getRotationY(); }
        public void setValue(View view, float value) { view.setRotationY(value); }
    };
    public static final Property<View, Float> SCALE_X = new FloatProperty<View>("scaleX") {
        public Float get(View view) { return view.getScaleX(); }
        public void setValue(View view, float value) { view.setScaleX(value); }
    };
    public static final Property<View, Float> SCALE_Y = new FloatProperty<View>("scaleY") {
        public Float get(View view) { return view.getScaleY(); }
        public void setValue(View view, float value) { view.setScaleY(value); }
    };

    public ViewPropertyAnimator animate() {
        if (more().mover == null) more.mover = new ViewPropertyAnimator(this);
        return more.mover;
    }

    public void dispatchStartTemporaryDetach() { away = true; onStartTemporaryDetach(); }
    public void dispatchFinishTemporaryDetach() { away = false; onFinishTemporaryDetach(); }
    public void onStartTemporaryDetach() {}
    public void onFinishTemporaryDetach() {}
    public final boolean isTemporarilyDetached() { return away; }
    private boolean away;

    public final boolean getRevealOnFocusHint() { return reveals; }
    public void setRevealOnFocusHint(boolean on) { reveals = on; }
    private boolean reveals = true;

    public boolean isRootNamespace() { return ownRoom; }
    public void setIsRootNamespace(boolean on) { ownRoom = on; }
    private boolean ownRoom;
    public boolean isInEditMode() { return false; }

    public Animation getAnimation() { return animation; }

    public void setAnimation(Animation animation) {
        this.animation = animation;
        if (animation != null) animation.reset();
    }

    public void startAnimation(Animation animation) {
        animation.setStartTime(Animation.START_ON_FIRST_FRAME);
        setAnimation(animation);
        moved2();
    }

    void animateStart() { moved2(); }

    private void moved2() {
        if (parent instanceof View) ((View) parent).invalidate();
        invalidate();
    }

    public void clearAnimation() {
        if (animation != null) animation.cancel();
        animation = null;
        moved2();
    }

    protected void onAnimationStart() {}
    protected void onAnimationEnd() {}

    public StateListAnimator getStateListAnimator() { return more == null ? null : more.animator; }

    public void setStateListAnimator(StateListAnimator animator) {
        if (more != null && more.animator != null) more.animator.setTarget(null);
        more().animator = animator;
        if (animator != null) {
            animator.setTarget(this);
            if (root != null) animator.setState(getDrawableState());
        }
    }

    // ---- Scrolling

    public final int getScrollX() { return scrollX; }
    public final int getScrollY() { return scrollY; }
    public void setScrollX(int x) { scrollTo(x, scrollY); }
    public void setScrollY(int y) { scrollTo(scrollX, y); }
    public void scrollBy(int x, int y) { scrollTo(scrollX + x, scrollY + y); }

    public void scrollTo(int x, int y) {
        if (x == scrollX && y == scrollY) return;
        int oldX = scrollX, oldY = scrollY;
        scrollX = x;
        scrollY = y;
        onScrollChanged(x, y, oldX, oldY);
        awakenScrollBars();
        invalidate();
    }

    protected void onScrollChanged(int x, int y, int oldX, int oldY) {
        if (root != null) root.observer.scrolled = true;
        if (more != null && more.scroll != null) more.scroll.onScrollChange(this, x, y, oldX, oldY);
    }

    public void setOnScrollChangeListener(OnScrollChangeListener one) { more().scroll = one; }
    public void computeScroll() {}
    protected int computeHorizontalScrollRange() { return getWidth(); }
    protected int computeHorizontalScrollOffset() { return scrollX; }
    protected int computeHorizontalScrollExtent() { return getWidth(); }
    protected int computeVerticalScrollRange() { return getHeight(); }
    protected int computeVerticalScrollOffset() { return scrollY; }
    protected int computeVerticalScrollExtent() { return getHeight(); }

    public boolean canScrollHorizontally(int direction) { return can(direction, computeHorizontalScrollOffset(), computeHorizontalScrollRange() - computeHorizontalScrollExtent()); }
    public boolean canScrollVertically(int direction) { return can(direction, computeVerticalScrollOffset(), computeVerticalScrollRange() - computeVerticalScrollExtent()); }
    private static boolean can(int direction, int at, int most) { return most > 0 && (direction < 0 ? at > 0 : at < most - 1); }

    protected boolean overScrollBy(int dx, int dy, int x, int y, int rangeX, int rangeY, int overX, int overY, boolean finger) {
        boolean across = computeHorizontalScrollRange() > computeHorizontalScrollExtent(), along = computeVerticalScrollRange() > computeVerticalScrollExtent();
        boolean overAcross = overScroll == OVER_SCROLL_ALWAYS || overScroll == OVER_SCROLL_IF_CONTENT_SCROLLS && across;
        boolean overAlong = overScroll == OVER_SCROLL_ALWAYS || overScroll == OVER_SCROLL_IF_CONTENT_SCROLLS && along;
        int mostX = overAcross ? overX : 0, mostY = overAlong ? overY : 0;
        int toX = x + dx, toY = y + dy;
        int inX = Math.max(-mostX, Math.min(rangeX + mostX, toX)), inY = Math.max(-mostY, Math.min(rangeY + mostY, toY));
        onOverScrolled(inX, inY, inX != toX, inY != toY);
        return inX != toX || inY != toY;
    }

    protected void onOverScrolled(int x, int y, boolean atEdgeX, boolean atEdgeY) {}
    public int getOverScrollMode() { return overScroll; }
    public void setOverScrollMode(int mode) { overScroll = mode; }

    public boolean isVerticalScrollBarEnabled() { return is(BAR_Y); }
    public void setVerticalScrollBarEnabled(boolean on) { flag(BAR_Y, on); }
    public boolean isHorizontalScrollBarEnabled() { return is(BAR_X); }
    public void setHorizontalScrollBarEnabled(boolean on) { flag(BAR_X, on); }
    public boolean isScrollbarFadingEnabled() { return !is(NO_FADE); }
    public void setScrollbarFadingEnabled(boolean on) { flag(NO_FADE, !on); }
    public int getScrollBarStyle() { return barStyle; }
    public void setScrollBarStyle(int style) { barStyle = style; }
    public int getScrollBarSize() { return Math.round(4 * petrel.Host.density()); }
    public void setScrollBarSize(int size) {}
    public int getScrollBarFadeDuration() { return 250; }
    public void setScrollBarFadeDuration(int time) {}
    public int getScrollBarDefaultDelayBeforeFade() { return 600; }
    public void setScrollBarDefaultDelayBeforeFade(int time) {}
    public int getVerticalScrollbarWidth() { return is(BAR_Y) && barStyle != 0 ? getScrollBarSize() : 0; }
    protected int getHorizontalScrollbarHeight() { return is(BAR_X) && barStyle != 0 ? getScrollBarSize() : 0; }
    public int getVerticalScrollbarPosition() { return SCROLLBAR_POSITION_DEFAULT; }
    public void setVerticalScrollbarPosition(int position) {}
    public Drawable getVerticalScrollbarThumbDrawable() { return more == null ? null : more.thumb; }
    public Drawable getVerticalScrollbarTrackDrawable() { return null; }
    public Drawable getHorizontalScrollbarThumbDrawable() { return more == null ? null : more.thumbAcross; }
    public Drawable getHorizontalScrollbarTrackDrawable() { return null; }
    public void setVerticalScrollbarThumbDrawable(Drawable thumb) { more().thumb = thumb; }
    public void setVerticalScrollbarTrackDrawable(Drawable track) {}
    public void setHorizontalScrollbarThumbDrawable(Drawable thumb) { more().thumbAcross = thumb; }
    public void setHorizontalScrollbarTrackDrawable(Drawable track) {}
    protected void initializeScrollbars(TypedArray a) { flag(BAR_Y, true); }
    protected boolean awakenScrollBars() { return awakenScrollBars(600, true); }
    protected boolean awakenScrollBars(int delay) { return awakenScrollBars(delay, true); }

    protected boolean awakenScrollBars(int delay, boolean draw) {
        if (root == null || (flags & (BAR_X | BAR_Y)) == 0) return false;
        more().awakeUntil = SystemClock.uptimeMillis() + delay;
        if (draw) invalidate();
        return true;
    }

    protected final void onDrawScrollBars(Canvas canvas) {
        long now = SystemClock.uptimeMillis(), until = more == null ? 0 : more.awakeUntil;
        float shade = is(NO_FADE) ? 1 : Math.max(0, Math.min(1, 1 - (now - until) / 250f));
        if (shade <= 0) return;
        if (is(BAR_Y)) bar(canvas, shade, true, computeVerticalScrollRange(), computeVerticalScrollOffset(), computeVerticalScrollExtent());
        if (is(BAR_X)) bar(canvas, shade, false, computeHorizontalScrollRange(), computeHorizontalScrollOffset(), computeHorizontalScrollExtent());
        if (is(NO_FADE)) return;
        // It fades away by itself.
        if (now >= until) postInvalidateOnAnimation();
        else if (root != null) root.wakeAt(this, until);
    }

    private static final Paint BAR = new Paint(Paint.ANTI_ALIAS_FLAG);

    private void bar(Canvas canvas, float shade, boolean along, int range, int offset, int extent) {
        if (range <= extent || extent <= 0) return;
        float unit = petrel.Host.density(), wide = 3 * unit, gap = 2 * unit;
        int room = along ? getHeight() : getWidth();
        float size = Math.max(24 * unit, (float) room * extent / range), at = (room - size) * Math.min(1, Math.max(0, (float) offset / (range - extent)));
        int ink = petrel.Host.dark() ? 0xffffff : 0;
        BAR.setColor(ink | Math.round(shade * 0x70) << 24);
        float x = scrollX + getWidth() - gap - wide, y = scrollY + getHeight() - gap - wide;
        if (along) canvas.drawRoundRect(x, scrollY + at + gap, x + wide, scrollY + at + size - gap, wide / 2, wide / 2, BAR);
        else canvas.drawRoundRect(scrollX + at + gap, y, scrollX + at + size - gap, y + wide, wide / 2, wide / 2, BAR);
    }

    public int getVerticalFadingEdgeLength() { return 0; }
    public int getHorizontalFadingEdgeLength() { return 0; }
    public void setFadingEdgeLength(int length) {}
    public boolean isVerticalFadingEdgeEnabled() { return false; }
    public boolean isHorizontalFadingEdgeEnabled() { return false; }
    public void setVerticalFadingEdgeEnabled(boolean on) {}
    public void setHorizontalFadingEdgeEnabled(boolean on) {}
    protected float getTopFadingEdgeStrength() { return 0; }
    protected float getBottomFadingEdgeStrength() { return 0; }
    protected float getLeftFadingEdgeStrength() { return 0; }
    protected float getRightFadingEdgeStrength() { return 0; }
    public void bringToFront() { if (parent != null) parent.bringChildToFront(this); }
    public long getDrawingTime() { return root == null ? SystemClock.uptimeMillis() : root.time; }
    public boolean gatherTransparentRegion(android.graphics.Region region) { return true; }
    public int getSolidColor() { return 0; }
    public boolean isScrollContainer() { return is(BAR_X | BAR_Y); }
    public void setScrollContainer(boolean on) {}
    public int getScrollIndicators() { return 0; }
    public void setScrollIndicators(int which) {}
    public void setScrollIndicators(int which, int mask) {}
    public void setScrollCaptureHint(int hint) {}

    public boolean isNestedScrollingEnabled() { return is(NESTED); }

    public void setNestedScrollingEnabled(boolean on) {
        if (!on) stopNestedScroll();
        flag(NESTED, on);
    }

    public boolean hasNestedScrollingParent() { return more != null && more.nestedParent != null; }

    public boolean startNestedScroll(int axes) {
        if (hasNestedScrollingParent()) return true;
        if (!is(NESTED)) return false;
        View child = this;
        for (ViewParent up = parent; up != null; up = up.getParent()) {
            if (up.onStartNestedScroll(child, this, axes)) {
                more().nestedParent = up;
                up.onNestedScrollAccepted(child, this, axes);
                return true;
            }
            if (up instanceof View) child = (View) up;
        }
        return false;
    }

    public void stopNestedScroll() {
        if (!hasNestedScrollingParent()) return;
        more.nestedParent.onStopNestedScroll(this);
        more.nestedParent = null;
    }

    public boolean dispatchNestedScroll(int dx, int dy, int restX, int restY, int[] offset) {
        if (!hasNestedScrollingParent() || dx == 0 && dy == 0 && restX == 0 && restY == 0) return none(offset);
        int[] before = new int[2], after = new int[2];
        getLocationInWindow(before);
        more.nestedParent.onNestedScroll(this, dx, dy, restX, restY);
        getLocationInWindow(after);
        return shift(offset, before, after) | true;
    }

    public boolean dispatchNestedPreScroll(int dx, int dy, int[] used, int[] offset) {
        if (!hasNestedScrollingParent() || dx == 0 && dy == 0) return none(offset);
        int[] before = new int[2], after = new int[2];
        if (used == null) used = new int[2];
        used[0] = used[1] = 0;
        getLocationInWindow(before);
        more.nestedParent.onNestedPreScroll(this, dx, dy, used);
        getLocationInWindow(after);
        shift(offset, before, after);
        return used[0] != 0 || used[1] != 0;
    }

    private static boolean none(int[] offset) {
        if (offset != null) offset[0] = offset[1] = 0;
        return false;
    }

    private static boolean shift(int[] offset, int[] before, int[] after) {
        if (offset == null) return false;
        offset[0] = after[0] - before[0];
        offset[1] = after[1] - before[1];
        return true;
    }

    public boolean dispatchNestedFling(float vx, float vy, boolean used) { return hasNestedScrollingParent() && more.nestedParent.onNestedFling(this, vx, vy, used); }
    public boolean dispatchNestedPreFling(float vx, float vy) { return hasNestedScrollingParent() && more.nestedParent.onNestedPreFling(this, vx, vy); }
    public boolean dispatchNestedPrePerformAccessibilityAction(int action, Bundle arguments) { return false; }

    // ---- Drawing

    /** Something in this looks different now, and so does everything around it. */
    public final void petrelDirty() {
        for (View view = this; ; view = (View) view.parent) {
            // Above one that is known to have changed, all are.
            view.recorded = false;
            if (!(view.parent instanceof View)) break;
        }
        if (root != null) root.dirty();
    }

    public void invalidate() { petrelDirty(); }
    public void invalidate(Rect area) { petrelDirty(); }
    public void invalidate(int l, int t, int r, int b) { petrelDirty(); }
    public void invalidateOutline() { petrelDirty(); }
    public void postInvalidate() { postInvalidateDelayed(0); }
    public void postInvalidate(int l, int t, int r, int b) { postInvalidateDelayed(0); }

    public void postInvalidateDelayed(long delay) {
        if (root == null) return;
        if (delay <= 0 && Looper.myLooper() == Looper.getMainLooper()) petrelDirty();
        else root.handler.postDelayed(this::petrelDirty, delay);
    }

    public void postInvalidateDelayed(long delay, int l, int t, int r, int b) { postInvalidateDelayed(delay); }
    /** The next frame comes after this one, so nobody has to wait for that. */
    public void postInvalidateOnAnimation() { if (root != null) root.again(this); }
    public void postInvalidateOnAnimation(int l, int t, int r, int b) { postInvalidateOnAnimation(); }

    public void invalidateDrawable(Drawable drawable) { if (verifyDrawable(drawable)) petrelDirty(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        if (!verifyDrawable(who) || what == null) return;
        if (root != null) root.handler.postAtTime(what, who, when);
        else postDelayed(what, when - SystemClock.uptimeMillis());
    }
    public void unscheduleDrawable(Drawable who, Runnable what) { if (root != null && what != null) root.handler.removeCallbacks(what, who); }
    public void unscheduleDrawable(Drawable who) { if (root != null && who != null) root.handler.removeCallbacksAndMessages(who); }
    protected boolean verifyDrawable(Drawable who) { return who == background || who == foreground && who != null; }

    public boolean willNotDraw() { return is(WILL_NOT_DRAW); }
    public void setWillNotDraw(boolean not) { flag(WILL_NOT_DRAW, not); }
    public boolean willNotCacheDrawing() { return false; }
    public void setWillNotCacheDrawing(boolean not) {}

    public void draw(Canvas canvas) {
        if (background != null) {
            if (scrollX != 0 || scrollY != 0) {
                canvas.translate(scrollX, scrollY);
                background.draw(canvas);
                canvas.translate(-scrollX, -scrollY);
            } else {
                background.draw(canvas);
            }
        }
        if (!is(WILL_NOT_DRAW)) onDraw(canvas);
        dispatchDraw(canvas);
        onDrawForeground(canvas);
    }

    protected void onDraw(Canvas canvas) {}
    protected void dispatchDraw(Canvas canvas) {}

    public void onDrawForeground(Canvas canvas) {
        if ((flags & (BAR_X | BAR_Y)) != 0) onDrawScrollBars(canvas);
        if (foreground == null) return;
        canvas.translate(scrollX, scrollY);
        foreground.draw(canvas);
        canvas.translate(-scrollX, -scrollY);
    }

    /** Draws this on the canvas of its parent. Returns true if it moves by itself and wants another frame. */
    boolean petrelDraw(Canvas canvas, ViewGroup up, long now) {
        computeScroll();
        Place p = place;
        float alpha = p == null ? 1 : p.alpha * p.fade;
        boolean again = false;
        Transformation step = null;
        if (animation != null) {
            if (!animation.isInitialized()) {
                animation.initialize(getWidth(), getHeight(), up.getWidth(), up.getHeight());
                onAnimationStart();
            }
            step = new Transformation();
            again = animation.getTransformation(now, step);
            if (!again && !animation.getFillAfter() && animation.hasEnded()) {
                animation = null;
                onAnimationEnd();
                step = null;
                again = true;
            }
            if (step != null) alpha *= step.getAlpha();
        }
        int width = right - left, height = bottom - top;
        boolean turned = p != null && turned();
        float x = left, y = top;
        if (p != null && !turned) {
            x += p.x;
            y += p.y;
        }
        if (alpha <= 0) return again;
        if (step == null && !turned && canvas.quickReject(x - width, y - height, x + 2 * width, y + 2 * height)) return again;
        int count = canvas.save();
        canvas.translate(x, y);
        if (turned) canvas.concat(getMatrix());
        if (step != null) canvas.concat(step.getMatrix());
        if (p != null && p.z + p.lift > 0 && (more == null || more.reveal == null)) {
            if (alpha < 1) {
                canvas.save();
                canvas.petrelFade(alpha);
            }
            outline().petrelCast(canvas, p.z + p.lift, getOutlineAmbientShadowColor(), getOutlineSpotShadowColor());
            if (alpha < 1) canvas.restore();
        }
        if (alpha < 1) canvas.saveLayerAlpha(0, 0, width, height, Math.round(alpha * 255));
        if (more != null) {
            if (more.clip != null) canvas.clipRect(more.clip);
            if (more.clipToOutline) clipOutline(canvas);
            if (more.reveal != null) {
                android.graphics.Path circle = new android.graphics.Path();
                circle.addCircle(more.reveal[0], more.reveal[1], more.reveal[2], android.graphics.Path.Direction.CW);
                canvas.clipPath(circle);
            }
            if (more.effect != null || more.layerPaint != null && layer != LAYER_TYPE_NONE) {
                drawWhole(canvas);
                canvas.restoreToCount(count);
                return again;
            }
        }
        if (up.getClipChildren()) canvas.clipRect(0, 0, width, height);
        if (petrelKeeps()) {
            // An app may take itself off the screen while it draws.
            Canvas record = this.record;
            if (!recorded || record == null) {
                if (record == null) record = this.record = new Canvas();
                recorded = true;
                record.petrelStart(width, height);
                if (scrollX != 0 || scrollY != 0) record.translate(-scrollX, -scrollY);
                draw(record);
            }
            record.petrelPlay(canvas);
        } else {
            recorded = true;
            if (scrollX != 0 || scrollY != 0) canvas.translate(-scrollX, -scrollY);
            draw(canvas);
        }
        canvas.restoreToCount(count);
        return again;
    }

    /** Whether it is worth to remember how this looks. */
    protected boolean petrelKeeps() { return !is(WILL_NOT_DRAW) || background != null; }

    /** Draws this as one picture, to which something is done. */
    private void drawWhole(Canvas canvas) {
        int width = right - left, height = bottom - top;
        if (more.node == null) more.node = new android.graphics.RenderNode("View");
        android.graphics.RenderNode node = more.node;
        if (!recorded || !node.hasDisplayList() || !petrelKeeps()) {
            recorded = true;
            Canvas record = node.beginRecording(Math.max(1, width), Math.max(1, height));
            if (scrollX != 0 || scrollY != 0) record.translate(-scrollX, -scrollY);
            try {
                draw(record);
            } finally {
                node.endRecording();
            }
        }
        node.setPosition(0, 0, width, height);
        node.setRenderEffect(more.effect);
        if (layer == LAYER_TYPE_NONE) node.setUseCompositingLayer(false, null);
        else node.setUseCompositingLayer(true, more.layerPaint);
        canvas.drawRenderNode(node);
    }

    private Outline outline() {
        Outline outline = new Outline();
        if (more != null && more.noOutline) return outline;
        getOutlineProvider().getOutline(this, outline);
        return outline;
    }

    private void clipOutline(Canvas canvas) {
        Outline outline = outline();
        android.graphics.Path path = outline.petrelPath();
        if (path != null) canvas.clipPath(path);
    }

    public ViewOutlineProvider getOutlineProvider() { return more == null || more.outline == null && !more.noOutline ? ViewOutlineProvider.BACKGROUND : more.outline; }

    public void setOutlineProvider(ViewOutlineProvider provider) {
        more().outline = provider;
        more.noOutline = provider == null;
        petrelDirty();
    }

    public final boolean getClipToOutline() { return more != null && more.clipToOutline; }

    public void setClipToOutline(boolean on) {
        more().clipToOutline = on;
        petrelDirty();
    }

    public void setOutlineAmbientShadowColor(int color) {
        more().ambient = color;
        moved();
    }

    public void setOutlineSpotShadowColor(int color) {
        more().spot = color;
        moved();
    }

    public int getOutlineAmbientShadowColor() { return more == null ? 0xff000000 : more.ambient; }
    public int getOutlineSpotShadowColor() { return more == null ? 0xff000000 : more.spot; }

    public Rect getClipBounds() { return more == null || more.clip == null ? null : new Rect(more.clip); }

    public boolean getClipBounds(Rect out) {
        if (more == null || more.clip == null) return false;
        out.set(more.clip);
        return true;
    }

    public void setClipBounds(Rect area) {
        more().clip = area == null ? null : new Rect(area);
        petrelDirty();
    }

    public void getDrawingRect(Rect out) { out.set(scrollX, scrollY, scrollX + right - left, scrollY + bottom - top); }
    public int getLayerType() { return layer; }

    public void setLayerType(int type, Paint paint) {
        layer = type;
        setLayerPaint(paint);
    }

    public void setLayerPaint(Paint paint) {
        if (paint == null && (more == null || more.layerPaint == null)) return;
        more().layerPaint = paint;
        petrelDirty();
    }

    public void setRenderEffect(android.graphics.RenderEffect effect) {
        if (effect == null && (more == null || more.effect == null)) return;
        more().effect = effect;
        petrelDirty();
    }

    void petrelReveal(float[] circle) {
        more().reveal = circle;
        petrelDirty();
    }
    public void buildLayer() {}
    public boolean isHardwareAccelerated() { return root != null; }
    public boolean isOpaque() { return background != null && background.getOpacity() == android.graphics.PixelFormat.OPAQUE; }
    public void setForceDarkAllowed(boolean on) {}
    public boolean isForceDarkAllowed() { return false; }

    public boolean isDrawingCacheEnabled() { return caching; }
    private boolean caching;
    private Bitmap cached;
    public void setDrawingCacheEnabled(boolean on) { caching = on; if (!on) destroyDrawingCache(); }
    public void setDrawingCacheQuality(int quality) {}
    public int getDrawingCacheQuality() { return DRAWING_CACHE_QUALITY_AUTO; }
    public void setDrawingCacheBackgroundColor(int color) {}
    public int getDrawingCacheBackgroundColor() { return 0; }
    public void buildDrawingCache() { buildDrawingCache(false); }
    public void destroyDrawingCache() { cached = null; }
    public Bitmap getDrawingCache() { return getDrawingCache(false); }

    public Bitmap getDrawingCache(boolean scaled) {
        if (caching) buildDrawingCache(scaled);
        return cached;
    }

    public void buildDrawingCache(boolean scaled) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        cached = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(cached);
        canvas.translate(-scrollX, -scrollY);
        draw(canvas);
    }

    public Drawable getBackground() { return background; }
    public void setBackground(Drawable drawable) { setBackgroundDrawable(drawable); }

    public void setBackgroundColor(int color) {
        if (background instanceof ColorDrawable) ((ColorDrawable) background.mutate()).setColor(color);
        else setBackground(new ColorDrawable(color));
        backgroundResource = 0;
    }

    public void setBackgroundResource(int id) {
        if (id != 0 && id == backgroundResource) return;
        setBackground(id == 0 ? null : context.getDrawable(id));
        backgroundResource = id;
    }

    public void setBackgroundDrawable(Drawable drawable) {
        if (drawable == background) return;
        backgroundResource = 0;
        Drawable old = background;
        if (old != null) {
            old.setCallback(null);
            unscheduleDrawable(old);
        }
        background = drawable;
        if (drawable != null) {
            Rect own = new Rect();
            if (drawable.getPadding(own)) setPadding(own.left, own.top, own.right, own.bottom);
            drawable.setCallback(this);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
            drawable.setVisible(visibility == VISIBLE, false);
            drawable.setBounds(0, 0, getWidth(), getHeight());
            tintBackground();
        }
        if (old == null || drawable == null || old.getMinimumWidth() != drawable.getMinimumWidth() || old.getMinimumHeight() != drawable.getMinimumHeight()) requestLayout();
        invalidate();
    }

    private void tintBackground() {
        if (background == null || more == null || more.backTint == null && more.backMode == null) return;
        background = background.mutate();
        if (more.backTint != null) background.setTintList(more.backTint);
        if (more.backMode != null) background.setTintMode(more.backMode);
        if (background.isStateful()) background.setState(getDrawableState());
    }

    public ColorStateList getBackgroundTintList() { return more == null ? null : more.backTint; }
    public PorterDuff.Mode getBackgroundTintMode() { return more == null ? null : more.backMode; }
    public void setBackgroundTintBlendMode(BlendMode mode) {}

    public void setBackgroundTintList(ColorStateList tint) {
        more().backTint = tint;
        if (tint == null && background != null) background.setTintList(null);
        tintBackground();
    }

    public void setBackgroundTintMode(PorterDuff.Mode mode) {
        more().backMode = mode;
        tintBackground();
    }

    public Drawable getForeground() { return foreground; }

    public void setForeground(Drawable drawable) {
        if (drawable == foreground) return;
        if (foreground != null) foreground.setCallback(null);
        foreground = drawable;
        if (drawable != null) {
            drawable.setCallback(this);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
            tintForeground();
            placeForeground();
        }
        invalidate();
    }

    private void placeForeground() {
        int gravity = more == null ? Gravity.FILL : more.frontGravity;
        if (gravity == Gravity.FILL) {
            foreground.setBounds(0, 0, getWidth(), getHeight());
            return;
        }
        Rect all = new Rect(0, 0, getWidth(), getHeight()), out = new Rect();
        Gravity.apply(gravity, foreground.getIntrinsicWidth(), foreground.getIntrinsicHeight(), all, out);
        foreground.setBounds(out);
    }

    private void tintForeground() {
        if (foreground == null || more == null || more.frontTint == null && more.frontMode == null) return;
        foreground = foreground.mutate();
        if (more.frontTint != null) foreground.setTintList(more.frontTint);
        if (more.frontMode != null) foreground.setTintMode(more.frontMode);
    }

    public int getForegroundGravity() { return more == null ? Gravity.FILL : more.frontGravity; }

    public void setForegroundGravity(int gravity) {
        more().frontGravity = gravity;
        if (foreground != null) placeForeground();
        invalidate();
    }

    public ColorStateList getForegroundTintList() { return more == null ? null : more.frontTint; }
    public PorterDuff.Mode getForegroundTintMode() { return more == null ? null : more.frontMode; }

    public void setForegroundTintList(ColorStateList tint) {
        more().frontTint = tint;
        tintForeground();
    }

    public void setForegroundTintMode(PorterDuff.Mode mode) {
        more().frontMode = mode;
        tintForeground();
    }

    // ---- States, by which colours and pictures are chosen

    public final int[] getDrawableState() {
        if (states == null || is(STATES_STALE)) {
            states = onCreateDrawableState(0);
            flags &= ~STATES_STALE;
        }
        return states;
    }

    protected int[] onCreateDrawableState(int extra) {
        if (is(DUPLICATE) && parent instanceof View) return ((View) parent).onCreateDrawableState(extra);
        int f = flags, n = 0;
        int[] out = new int[10 + extra];
        if ((f & PRESSED) != 0) out[n++] = attr.state_pressed;
        if ((f & DISABLED) == 0) out[n++] = attr.state_enabled;
        if (isFocused()) out[n++] = attr.state_focused;
        if ((f & SELECTED) != 0) out[n++] = attr.state_selected;
        if (hasWindowFocus()) out[n++] = attr.state_window_focused;
        if ((f & ACTIVATED) != 0) out[n++] = attr.state_activated;
        if ((f & HOVERED) != 0) out[n++] = attr.state_hovered;
        if (root != null) out[n++] = attr.state_accelerated;
        return n == out.length || extra > 0 ? out : Arrays.copyOf(out, n);
    }

    protected static int[] mergeDrawableStates(int[] base, int[] more) {
        int n = base.length;
        while (n > 0 && base[n - 1] == 0) n--;
        System.arraycopy(more, 0, base, n, more.length);
        return base;
    }

    public void refreshDrawableState() {
        flags |= STATES_STALE;
        drawableStateChanged();
        if (parent != null) parent.childDrawableStateChanged(this);
    }

    protected void drawableStateChanged() {
        int[] now = null;
        boolean changed = false;
        if (background != null && background.isStateful()) changed = background.setState(now = getDrawableState());
        if (foreground != null && foreground.isStateful()) changed |= foreground.setState(now = getDrawableState());
        if (changed) petrelDirty();
        if (more != null && more.animator != null) more.animator.setState(getDrawableState());
    }

    public void drawableHotspotChanged(float x, float y) {
        if (background != null) background.setHotspot(x, y);
        if (foreground != null) foreground.setHotspot(x, y);
        dispatchDrawableHotspotChanged(x, y);
    }

    public void dispatchDrawableHotspotChanged(float x, float y) {}

    public void jumpDrawablesToCurrentState() {
        if (background != null) background.jumpToCurrentState();
        if (foreground != null) foreground.jumpToCurrentState();
        if (more != null && more.animator != null) more.animator.jumpToCurrentState();
    }

    public boolean isDuplicateParentStateEnabled() { return is(DUPLICATE); }
    public void setDuplicateParentStateEnabled(boolean on) { flag(DUPLICATE, on); }

    // ---- In a window or not

    void dispatchAttachedToWindow(ViewRoot root) {
        this.root = root;
        if (more != null) {
            if (more.waiting != null) {
                root.observer.petrelTake(more.waiting);
                more.waiting = null;
            }
            if (more.later != null) {
                for (Runnable one : more.later) root.post(one);
                more.later = null;
            }
        }
        flags |= STATES_STALE;
        // An app may have changed them since they were set.
        if (params != null) params.resolveLayoutDirection(LAYOUT_DIRECTION_LTR);
        onAttachedToWindow();
        if (more != null && more.attach != null) for (Object one : more.attach.toArray()) ((OnAttachStateChangeListener) one).onViewAttachedToWindow(this);
        int seen = root.visibility();
        onVisibilityChanged(this, visibility);
        if (seen != GONE) {
            onWindowVisibilityChanged(seen);
            if (isShown()) onVisibilityAggregated(true);
        }
        if (is(STATES_STALE)) refreshDrawableState();
    }

    void dispatchDetachedFromWindow() {
        if (root == null) return;
        if (root.visibility() != GONE) {
            onWindowVisibilityChanged(GONE);
            if (isShown()) onVisibilityAggregated(false);
        }
        onDetachedFromWindow();
        if (more != null && more.attach != null) for (Object one : more.attach.toArray()) ((OnAttachStateChangeListener) one).onViewDetachedFromWindow(this);
        flags &= ~(PRESSED | PREPRESSED | LAID_OUT);
        removeTaps();
        root.forget(this);
        root = null;
        record = null;
        recorded = false;
    }

    public final void petrelAttach(ViewRoot root, ViewParent parent) {
        this.parent = parent;
        dispatchAttachedToWindow(root);
    }

    public final void petrelDetach() {
        dispatchDetachedFromWindow();
        parent = null;
    }

    protected void onAttachedToWindow() {}
    protected void onDetachedFromWindow() {}
    public void onScreenStateChanged(int state) {}
    public boolean isAttachedToWindow() { return root != null; }

    public void addOnAttachStateChangeListener(OnAttachStateChangeListener one) {
        if (more().attach == null) more.attach = new ArrayList<>(2);
        more.attach.add(one);
    }

    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener one) { if (more != null && more.attach != null) more.attach.remove(one); }

    public ViewTreeObserver getViewTreeObserver() {
        if (root != null) return root.observer;
        if (more().waiting == null) more.waiting = new ViewTreeObserver();
        return more.waiting;
    }

    public IBinder getWindowToken() { return root == null ? null : root.token; }
    public IBinder getApplicationWindowToken() { return getWindowToken(); }
    public WindowId getWindowId() { return null; }
    public Display getDisplay() { return root == null ? null : petrel.Screen.display(); }
    public Handler getHandler() { return root == null ? null : root.handler; }
    public int getWindowVisibility() { return root == null ? GONE : root.visibility(); }
    public boolean hasWindowFocus() { return root != null && root.focused; }
    public void dispatchWindowVisibilityChanged(int visibility) { onWindowVisibilityChanged(visibility); }
    protected void onWindowVisibilityChanged(int visibility) {}

    public void dispatchWindowFocusChanged(boolean has) { onWindowFocusChanged(has); }

    public void onWindowFocusChanged(boolean has) {
        if (!has) {
            if (is(PRESSED)) setPressed(false);
            removeTaps();
        }
        refreshDrawableState();
    }

    public void dispatchDisplayHint(int hint) { onDisplayHint(hint); }
    protected void onDisplayHint(int hint) {}
    public void dispatchConfigurationChanged(Configuration now) { onConfigurationChanged(now); }
    protected void onConfigurationChanged(Configuration now) {}

    /** What is posted before there is a window runs when there is one, so that the size is known then. */
    public boolean post(Runnable task) { return postDelayed(task, 0); }

    public boolean postDelayed(Runnable task, long delay) {
        ViewRoot root = this.root;
        if (root != null && delay > 0) return root.handler.postDelayed(task, delay);
        if (root != null) {
            root.post(task);
            return true;
        }
        if (more().later == null) more.later = new ArrayList<>(2);
        more.later.add(delay <= 0 ? task : () -> postDelayed(task, delay));
        return true;
    }

    public void postOnAnimation(Runnable task) { if (root != null) Choreographer.getInstance().petrelPost(task, null, 0); else post(task); }
    public void postOnAnimationDelayed(Runnable task, long delay) { if (root != null) Choreographer.getInstance().petrelPost(task, null, delay); else postDelayed(task, delay); }

    public boolean removeCallbacks(Runnable task) {
        if (task == null) return true;
        if (root != null) {
            root.forget(task);
            Choreographer.getInstance().petrelRemove(task);
        }
        if (more != null && more.later != null) more.later.remove(task);
        return true;
    }

    // ---- Touches

    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) stopNestedScroll();
        boolean done = onFilterTouchEventForSecurity(event)
            && (more != null && more.touch != null && !is(DISABLED) && more.touch.onTouch(this, event) || onTouchEvent(event));
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_DOWN && !done) stopNestedScroll();
        return done;
    }

    public boolean onFilterTouchEventForSecurity(MotionEvent event) { return true; }
    public boolean getFilterTouchesWhenObscured() { return is(FILTER_OBSCURED); }
    public void setFilterTouchesWhenObscured(boolean on) { flag(FILTER_OBSCURED, on); }

    private Taps taps;

    /** What waits while a finger is down. */
    private final class Taps {
        float x, y;
        final Runnable press = () -> {
            flag(PREPRESSED, false);
            press(true, x, y);
            waitForLong(ViewConfiguration.getTapTimeout());
        };
        final Runnable hold = () -> {
            if (isPressed() && isAttachedToWindow() && performLongClick(x, y)) flag(LONG_DONE, true);
        };
        final Runnable release = () -> setPressed(false);
    }

    private void waitForLong(int already) {
        if (!is(LONG_CLICK)) return;
        flag(LONG_DONE, false);
        postDelayed(taps.hold, ViewConfiguration.getLongPressTimeout() - already);
    }

    private void removeTaps() {
        if (taps == null || root == null) return;
        root.handler.removeCallbacks(taps.press);
        root.handler.removeCallbacks(taps.hold);
        flag(PREPRESSED, false);
    }

    public void cancelLongPress() { if (taps != null && root != null) root.handler.removeCallbacks(taps.hold); }
    public final void cancelPendingInputEvents() { onCancelPendingInputEvents(); }

    public void onCancelPendingInputEvents() {
        removeTaps();
        if (is(PRESSED)) setPressed(false);
    }

    public boolean isInScrollingContainer() {
        for (ViewParent up = parent; up instanceof ViewGroup; up = up.getParent()) if (((ViewGroup) up).shouldDelayChildPressedState()) return true;
        return false;
    }

    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        int action = event.getActionMasked();
        boolean clicks = (flags & (CLICK | LONG_CLICK | CONTEXT_CLICK)) != 0;
        if (is(DISABLED)) {
            if (action == MotionEvent.ACTION_UP && is(PRESSED)) setPressed(false);
            // It takes the touch and does nothing.
            return clicks;
        }
        if (more != null && more.touchDelegate != null && more.touchDelegate.onTouchEvent(event)) return true;
        if (!clicks) return false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (taps == null) taps = new Taps();
                taps.x = x;
                taps.y = y;
                flag(LONG_DONE, false);
                if (isInScrollingContainer()) {
                    flag(PREPRESSED, true);
                    postDelayed(taps.press, ViewConfiguration.getTapTimeout());
                } else {
                    press(true, x, y);
                    waitForLong(0);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (taps == null) break;
                drawableHotspotChanged(x, y);
                int slop = ViewConfiguration.get(context).getScaledTouchSlop();
                if (x < -slop || y < -slop || x >= getWidth() + slop || y >= getHeight() + slop) {
                    removeTaps();
                    if (is(PRESSED)) setPressed(false);
                }
                break;
            case MotionEvent.ACTION_UP:
                boolean soon = is(PREPRESSED);
                if (taps != null && (is(PRESSED) || soon)) {
                    boolean took = isFocusable() && isFocusableInTouchMode() && !isFocused() && requestFocus();
                    if (soon) press(true, x, y);
                    if (!is(LONG_DONE)) {
                        removeTaps();
                        // The view shows that it is let go before it does something.
                        if (!took && !post(this::petrelClick)) petrelClick();
                    }
                    if (soon) postDelayed(taps.release, ViewConfiguration.getPressedStateDuration());
                    else post(taps.release);
                }
                removeTaps();
                break;
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                removeTaps();
                break;
        }
        return true;
    }

    private void petrelClick() { performClick(); }

    public boolean performClick() {
        if (more == null || more.click == null) return false;
        more.click.onClick(this);
        return true;
    }

    public boolean callOnClick() {
        if (more == null || more.click == null) return false;
        more.click.onClick(this);
        return true;
    }

    public boolean performLongClick() { return performLongClick(Float.NaN, Float.NaN); }

    public boolean performLongClick(float x, float y) {
        boolean done = more != null && more.longClick != null && more.longClick.onLongClick(this);
        if (!done) done = Float.isNaN(x) ? showContextMenu() : showContextMenu(x, y);
        if (!done && more != null && more.tooltip != null) {
            android.widget.Toast.makeText(context, more.tooltip, android.widget.Toast.LENGTH_SHORT).show();
            done = true;
        }
        if (done) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        return done;
    }

    public boolean performContextClick() { return more != null && more.contextClick != null && more.contextClick.onContextClick(this); }
    public boolean performContextClick(float x, float y) { return performContextClick(); }
    public boolean showContextMenu() { return parent != null && parent.showContextMenuForChild(this); }
    public boolean showContextMenu(float x, float y) { return parent != null && (parent.showContextMenuForChild(this, x, y) || parent.showContextMenuForChild(this)); }
    public ActionMode startActionMode(ActionMode.Callback callback) { return startActionMode(callback, ActionMode.TYPE_PRIMARY); }

    public ActionMode startActionMode(ActionMode.Callback callback, int type) {
        if (parent == null) return null;
        return type == ActionMode.TYPE_PRIMARY ? parent.startActionModeForChild(this, callback) : parent.startActionModeForChild(this, callback, type);
    }

    public void createContextMenu(ContextMenu menu) {
        ContextMenu.ContextMenuInfo info = getContextMenuInfo();
        ((petrel.Menus) menu).info = info;
        onCreateContextMenu(menu);
        if (more != null && more.menu != null) more.menu.onCreateContextMenu(menu, this, info);
        ((petrel.Menus) menu).info = null;
        if (parent != null) parent.createContextMenu(menu);
    }

    protected ContextMenu.ContextMenuInfo getContextMenuInfo() { return null; }
    protected void onCreateContextMenu(ContextMenu menu) {}

    public void setOnClickListener(OnClickListener one) {
        if (!isClickable()) setClickable(true);
        more().click = one;
    }

    public boolean hasOnClickListeners() { return more != null && more.click != null; }

    public void setOnLongClickListener(OnLongClickListener one) {
        if (!isLongClickable()) setLongClickable(true);
        more().longClick = one;
    }

    public boolean hasOnLongClickListeners() { return more != null && more.longClick != null; }

    public void setOnContextClickListener(OnContextClickListener one) {
        if (!isContextClickable()) setContextClickable(true);
        more().contextClick = one;
    }

    public void setOnCreateContextMenuListener(OnCreateContextMenuListener one) {
        if (!isLongClickable()) setLongClickable(true);
        more().menu = one;
    }

    public void setOnTouchListener(OnTouchListener one) { more().touch = one; }
    public void setOnHoverListener(OnHoverListener one) { more().hover = one; }
    public void setOnGenericMotionListener(OnGenericMotionListener one) { more().motion = one; }
    public void setOnKeyListener(OnKeyListener one) { more().key = one; }
    public void setOnDragListener(OnDragListener one) { more().drag = one; }
    public void setOnSystemUiVisibilityChangeListener(OnSystemUiVisibilityChangeListener one) {}
    public void setOnCapturedPointerListener(OnCapturedPointerListener one) {}
    public void addOnUnhandledKeyEventListener(OnUnhandledKeyEventListener one) {}
    public void removeOnUnhandledKeyEventListener(OnUnhandledKeyEventListener one) {}
    public OnFocusChangeListener getOnFocusChangeListener() { return more == null ? null : more.focus; }
    public void setOnFocusChangeListener(OnFocusChangeListener one) { more().focus = one; }
    public TouchDelegate getTouchDelegate() { return more == null ? null : more.touchDelegate; }
    public void setTouchDelegate(TouchDelegate one) { more().touchDelegate = one; }
    public void addTouchables(ArrayList<View> out) { if ((isClickable() || isLongClickable() || isContextClickable()) && !is(DISABLED)) out.add(this); }

    public ArrayList<View> getTouchables() {
        ArrayList<View> out = new ArrayList<>();
        addTouchables(out);
        return out;
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) { return more != null && more.motion != null && more.motion.onGenericMotion(this, event) || onGenericMotionEvent(event); }
    protected boolean dispatchHoverEvent(MotionEvent event) { return more != null && more.hover != null && more.hover.onHover(this, event) || onHoverEvent(event); }
    protected boolean dispatchGenericPointerEvent(MotionEvent event) { return false; }
    protected boolean dispatchGenericFocusedEvent(MotionEvent event) { return false; }
    public boolean dispatchTrackballEvent(MotionEvent event) { return onTrackballEvent(event); }
    public boolean dispatchCapturedPointerEvent(MotionEvent event) { return false; }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }
    public boolean onHoverEvent(MotionEvent event) { return false; }
    public boolean onTrackballEvent(MotionEvent event) { return false; }
    public boolean onCapturedPointerEvent(MotionEvent event) { return false; }
    public void onPointerCaptureChange(boolean has) {}
    public void dispatchPointerCaptureChanged(boolean has) {}
    public void requestPointerCapture() {}
    public void releasePointerCapture() {}
    public boolean hasPointerCapture() { return false; }
    public PointerIcon getPointerIcon() { return more == null ? null : more.pointer; }
    public void setPointerIcon(PointerIcon icon) { more().pointer = icon; }
    public PointerIcon onResolvePointerIcon(MotionEvent event, int index) { return getPointerIcon(); }
    public final void requestUnbufferedDispatch(MotionEvent event) {}
    public final void requestUnbufferedDispatch(int source) {}
    public void setSystemGestureExclusionRects(List<Rect> areas) {}
    public List<Rect> getSystemGestureExclusionRects() { return Collections.emptyList(); }
    public void setPreferKeepClear(boolean on) {}

    public final boolean startDrag(ClipData data, DragShadowBuilder shadow, Object local, int flags) { return startDragAndDrop(data, shadow, local, flags); }
    public final boolean startDragAndDrop(ClipData data, DragShadowBuilder shadow, Object local, int flags) { return root != null && root.startDrag(this, data, shadow, local); }
    public final void cancelDragAndDrop() {}
    public final void updateDragShadow(DragShadowBuilder shadow) {}
    public boolean dispatchDragEvent(DragEvent event) { return more != null && more.drag != null && !is(DISABLED) && more.drag.onDrag(this, event) || onDragEvent(event); }
    public boolean onDragEvent(DragEvent event) { return false; }

    // ---- Keys

    public boolean dispatchKeyEventPreIme(KeyEvent event) { return onKeyPreIme(event.getKeyCode(), event); }

    public boolean dispatchKeyEvent(KeyEvent event) {
        if (more != null && more.key != null && !is(DISABLED) && more.key.onKey(this, event.getKeyCode(), event)) return true;
        return event.dispatch(this, root == null ? null : root.keys, this);
    }

    public boolean dispatchKeyShortcutEvent(KeyEvent event) { return onKeyShortcut(event.getKeyCode(), event); }
    public boolean dispatchUnhandledMove(View focused, int direction) { return false; }
    public boolean onKeyPreIme(int code, KeyEvent event) { return false; }
    public boolean onKeyShortcut(int code, KeyEvent event) { return false; }
    public boolean onKeyMultiple(int code, int count, KeyEvent event) { return false; }
    public boolean onCheckIsTextEditor() { return false; }
    public InputConnection onCreateInputConnection(EditorInfo info) { return null; }
    public boolean checkInputConnectionProxy(View view) { return false; }
    public KeyEvent.DispatcherState getKeyDispatcherState() { return root == null ? null : root.keys; }

    public boolean onKeyDown(int code, KeyEvent event) {
        if (!KeyEvent.isConfirmKey(code)) return false;
        if (is(DISABLED)) return true;
        if (event.getRepeatCount() != 0 || !isClickable() && !isLongClickable()) return false;
        setPressed(true);
        return true;
    }

    public boolean onKeyLongPress(int code, KeyEvent event) { return false; }

    public boolean onKeyUp(int code, KeyEvent event) {
        if (!KeyEvent.isConfirmKey(code)) return false;
        if (is(DISABLED)) return true;
        if (!isClickable() || !isPressed()) return false;
        setPressed(false);
        return performClick();
    }

    // ---- The one that gets the keys

    public boolean isFocusable() { return is(FOCUS) || is(FOCUS_AUTO) && isClickable(); }
    public int getFocusable() { return is(FOCUS_AUTO) ? FOCUSABLE_AUTO : is(FOCUS) ? FOCUSABLE : NOT_FOCUSABLE; }
    public final boolean isFocusableInTouchMode() { return is(FOCUS_TOUCH); }
    public void setFocusable(boolean on) { setFocusable(on ? FOCUSABLE : NOT_FOCUSABLE); }

    public void setFocusable(int how) {
        flag(FOCUS_AUTO, how == FOCUSABLE_AUTO);
        flag(FOCUS, how == FOCUSABLE);
        if (how == NOT_FOCUSABLE) {
            flag(FOCUS_TOUCH, false);
            if (isFocused()) clearFocus();
        }
    }

    public void setFocusableInTouchMode(boolean on) {
        flag(FOCUS_TOUCH, on);
        if (on) setFocusable(FOCUSABLE);
    }

    public boolean isFocused() { return is(FOCUSED); }
    public boolean hasFocus() { return is(FOCUSED); }
    public boolean hasFocusable() { return isFocusable() && visibility == VISIBLE && isEnabled(); }
    public boolean hasExplicitFocusable() { return is(FOCUS) && visibility == VISIBLE && isEnabled(); }
    public View findFocus() { return is(FOCUSED) ? this : null; }
    public boolean isInTouchMode() { return true; }
    public void onTouchModeChanged(boolean on) {}
    public final boolean requestFocus() { return requestFocus(FOCUS_DOWN); }
    public final boolean requestFocus(int direction) { return requestFocus(direction, null); }
    public final boolean requestFocusFromTouch() { return requestFocus(FOCUS_DOWN); }
    public boolean restoreDefaultFocus() { return requestFocus(FOCUS_DOWN); }
    public final boolean isFocusedByDefault() { return false; }
    public void setFocusedByDefault(boolean on) {}
    public final boolean isKeyboardNavigationCluster() { return false; }
    public void setKeyboardNavigationCluster(boolean on) {}
    public View keyboardNavigationClusterSearch(View from, int direction) { return null; }
    public void setDefaultFocusHighlightEnabled(boolean on) {}
    public boolean getDefaultFocusHighlightEnabled() { return true; }
    public boolean isAutoHandwritingEnabled() { return false; }

    public boolean requestFocus(int direction, Rect before) {
        // Fingers only give the focus to those that want it from them.
        if (!isFocusable() || !is(FOCUS_TOUCH) || visibility != VISIBLE || is(DISABLED)) return false;
        for (ViewParent up = parent; up instanceof ViewGroup; up = up.getParent()) {
            if (((ViewGroup) up).getDescendantFocusability() == ViewGroup.FOCUS_BLOCK_DESCENDANTS) return false;
        }
        if (is(FOCUSED)) return true;
        View old = root == null ? null : root.focus();
        flag(FOCUSED, true);
        if (parent != null) parent.requestChildFocus(this, this);
        onFocusChanged(true, direction, before);
        refreshDrawableState();
        if (root != null) root.focusMoved(old, this);
        return true;
    }

    public void clearFocus() {
        if (!is(FOCUSED)) return;
        flag(FOCUSED, false);
        if (parent != null) parent.clearChildFocus(this);
        onFocusChanged(false, 0, null);
        refreshDrawableState();
        if (root != null) root.focusMoved(this, null);
    }

    /** Another view has the focus now. */
    void unFocus(View now) {
        if (!is(FOCUSED)) return;
        flag(FOCUSED, false);
        onFocusChanged(false, 0, null);
        refreshDrawableState();
    }

    protected void onFocusChanged(boolean has, int direction, Rect before) {
        if (!has && is(PRESSED)) setPressed(false);
        invalidate();
        if (more != null && more.focus != null) more.focus.onFocusChange(this, has);
    }

    public View focusSearch(int direction) { return parent == null ? null : parent.focusSearch(this, direction); }
    public void addFocusables(ArrayList<View> out, int direction) { addFocusables(out, direction, FOCUSABLES_TOUCH_MODE); }

    public void addFocusables(ArrayList<View> out, int direction, int mode) {
        if (isFocusable() && !is(DISABLED) && ((mode & FOCUSABLES_TOUCH_MODE) == 0 || is(FOCUS_TOUCH))) out.add(this);
    }

    public void addKeyboardNavigationClusters(Collection<View> out, int direction) {}

    public ArrayList<View> getFocusables(int direction) {
        ArrayList<View> out = new ArrayList<>();
        addFocusables(out, direction);
        return out;
    }

    public void getFocusedRect(Rect out) { getDrawingRect(out); }
    public int getNextFocusUpId() { return more == null ? NO_ID : more.nextUp; }
    public int getNextFocusDownId() { return more == null ? NO_ID : more.nextDown; }
    public int getNextFocusLeftId() { return more == null ? NO_ID : more.nextLeft; }
    public int getNextFocusRightId() { return more == null ? NO_ID : more.nextRight; }
    public int getNextFocusForwardId() { return more == null ? NO_ID : more.nextForward; }
    public void setNextFocusUpId(int id) { more().nextUp = id; }
    public void setNextFocusDownId(int id) { more().nextDown = id; }
    public void setNextFocusLeftId(int id) { more().nextLeft = id; }
    public void setNextFocusRightId(int id) { more().nextRight = id; }
    public void setNextFocusForwardId(int id) { more().nextForward = id; }
    public int getNextClusterForwardId() { return NO_ID; }
    public void setNextClusterForwardId(int id) {}

    // ---- Where it is

    public void getHitRect(Rect out) {
        if (place == null) {
            out.set(left, top, right, bottom);
            return;
        }
        RectF area = new RectF(0, 0, getWidth(), getHeight());
        getMatrix().mapRect(area);
        out.set((int) area.left + left, (int) area.top + top, (int) area.right + left, (int) area.bottom + top);
    }

    public void getLocationInWindow(int[] out) {
        if (out == null || out.length < 2) throw new IllegalArgumentException("outLocation must be an array of two integers");
        float[] at = {0, 0};
        for (View view = this; ; view = (View) view.parent) {
            if (view.place != null) view.getMatrix().mapPoints(at);
            at[0] += view.left;
            at[1] += view.top;
            if (!(view.parent instanceof View)) break;
            at[0] -= ((View) view.parent).scrollX;
            at[1] -= ((View) view.parent).scrollY;
        }
        out[0] = Math.round(at[0]);
        out[1] = Math.round(at[1]);
    }

    public void getLocationOnScreen(int[] out) {
        getLocationInWindow(out);
        if (root != null) {
            out[0] += root.x;
            out[1] += root.y;
        }
    }

    public void getLocationInSurface(int[] out) { getLocationInWindow(out); }

    public boolean getGlobalVisibleRect(Rect out, Point offset) {
        int width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0) return false;
        out.set(0, 0, width, height);
        if (offset != null) offset.set(-scrollX, -scrollY);
        return parent == null || parent.getChildVisibleRect(this, out, offset);
    }

    public final boolean getGlobalVisibleRect(Rect out) { return getGlobalVisibleRect(out, null); }

    public final boolean getLocalVisibleRect(Rect out) {
        Point offset = new Point();
        if (!getGlobalVisibleRect(out, offset)) return false;
        out.offset(-offset.x, -offset.y);
        return true;
    }

    public void getWindowVisibleDisplayFrame(Rect out) { if (root != null) root.visible(out); else out.set(0, 0, petrel.Host.width(), petrel.Host.height()); }
    public void getWindowDisplayFrame(Rect out) { getWindowVisibleDisplayFrame(out); }
    public boolean requestRectangleOnScreen(Rect area) { return requestRectangleOnScreen(area, false); }

    public boolean requestRectangleOnScreen(Rect area, boolean now) {
        if (parent == null) return false;
        View child = this;
        boolean moved = false;
        RectF at = new RectF(area);
        for (ViewParent up = parent; up != null; up = child.parent) {
            area.set((int) at.left, (int) at.top, (int) at.right, (int) at.bottom);
            moved |= up.requestChildRectangleOnScreen(child, area, now);
            at.offset(child.left - child.scrollX * (child == this ? 0 : 1), child.top - child.scrollY * (child == this ? 0 : 1));
            if (!(up instanceof View)) break;
            child = (View) up;
        }
        return moved;
    }

    // ---- What is kept while the view is gone

    public final boolean isSaveEnabled() { return !is(SAVE_OFF); }
    public void setSaveEnabled(boolean on) { flag(SAVE_OFF, !on); }
    public boolean isSaveFromParentEnabled() { return true; }
    public void setSaveFromParentEnabled(boolean on) {}
    public void saveHierarchyState(SparseArray<Parcelable> out) { dispatchSaveInstanceState(out); }
    public void restoreHierarchyState(SparseArray<Parcelable> in) { dispatchRestoreInstanceState(in); }

    protected void dispatchSaveInstanceState(SparseArray<Parcelable> out) {
        if (id == NO_ID || is(SAVE_OFF)) return;
        Parcelable state = onSaveInstanceState();
        if (state != null) out.put(id, state);
    }

    protected void dispatchRestoreInstanceState(SparseArray<Parcelable> in) {
        if (id == NO_ID) return;
        Parcelable state = in.get(id);
        if (state != null) onRestoreInstanceState(state);
    }

    protected Parcelable onSaveInstanceState() { return BaseSavedState.EMPTY_STATE; }
    protected void onRestoreInstanceState(Parcelable state) {}
    public boolean hasTransientState() { return is(TRANSIENT); }

    public void setHasTransientState(boolean has) {
        if (is(TRANSIENT) == has) return;
        flag(TRANSIENT, has);
        if (parent != null) parent.childHasTransientStateChanged(this, has);
    }

    // ---- The edges of the screen. An app gets a part of it that is free of anything else.

    public WindowInsets getRootWindowInsets() { return root == null ? null : root.insets(); }
    public WindowInsetsController getWindowInsetsController() { return null; }
    public boolean getFitsSystemWindows() { return is(FITS); }
    public void setFitsSystemWindows(boolean on) { flag(FITS, on); }
    public void requestFitSystemWindows() { requestApplyInsets(); }
    public void requestApplyInsets() { if (root != null) root.askInsets(); }
    protected boolean fitSystemWindows(Rect insets) { return false; }
    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener one) { more().insets = one; }
    public void setWindowInsetsAnimationCallback(WindowInsetsAnimation.Callback callback) {}

    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (is(FITS) && insets.hasSystemWindowInsets()) {
            setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        }
        return insets;
    }

    public WindowInsets dispatchApplyWindowInsets(WindowInsets insets) {
        return more != null && more.insets != null ? more.insets.onApplyWindowInsets(this, insets) : onApplyWindowInsets(insets);
    }

    public WindowInsets computeSystemWindowInsets(WindowInsets in, Rect out) { return in; }
    public int getSystemUiVisibility() { return systemUi; }
    public void setSystemUiVisibility(int visibility) { systemUi = visibility; }
    public int getWindowSystemUiVisibility() { return 0; }
    public void onWindowSystemUiVisibilityChanged(int visibility) {}
    public void dispatchSystemUiVisibilityChanged(int visibility) {}
    public void dispatchWindowSystemUiVisiblityChanged(int visibility) {}

    // ---- For those who cannot see the screen. PetrelOS has no reader for it yet, so events go nowhere.

    public void sendAccessibilityEvent(int type) { if (more != null && more.accessibility != null) more.accessibility.sendAccessibilityEvent(this, type); }
    void sendAccessibilityEventInternal(int type) {}
    public void sendAccessibilityEventUnchecked(AccessibilityEvent event) {}
    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) { return populate(event); }
    boolean populate(AccessibilityEvent event) { onPopulateAccessibilityEvent(event); return false; }
    public void onPopulateAccessibilityEvent(AccessibilityEvent event) {}
    public void onInitializeAccessibilityEvent(AccessibilityEvent event) { initialize(event); }
    void initialize(AccessibilityEvent event) { event.setClassName(getAccessibilityClassName()); event.setEnabled(isEnabled()); event.setContentDescription(description); }
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) { if (more != null && more.accessibility != null) more.accessibility.onInitializeAccessibilityNodeInfo(this, info); else initialize(info); }

    void initialize(AccessibilityNodeInfo info) {
        info.setClassName(getAccessibilityClassName());
        info.setContentDescription(description);
        info.setEnabled(isEnabled());
        info.setClickable(isClickable());
        info.setFocusable(isFocusable());
    }

    public AccessibilityNodeInfo createAccessibilityNodeInfo() {
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(this);
        onInitializeAccessibilityNodeInfo(info);
        return info;
    }

    public CharSequence getAccessibilityClassName() { return View.class.getName(); }
    public AccessibilityNodeProvider getAccessibilityNodeProvider() { return more == null || more.accessibility == null ? null : more.accessibility.getAccessibilityNodeProvider(this); }
    public AccessibilityDelegate getAccessibilityDelegate() { return more == null ? null : more.accessibility; }
    public void setAccessibilityDelegate(AccessibilityDelegate delegate) { more().accessibility = delegate; }
    public boolean performAccessibilityAction(int action, Bundle arguments) { return performAccessibilityActionInternal(action, arguments); }

    boolean performAccessibilityActionInternal(int action, Bundle arguments) {
        if (action == AccessibilityNodeInfo.ACTION_CLICK && isClickable()) return performClick();
        return action == AccessibilityNodeInfo.ACTION_LONG_CLICK && isLongClickable() && performLongClick();
    }

    public void announceForAccessibility(CharSequence text) {}
    public void addChildrenForAccessibility(ArrayList<View> out) {}
    public void addExtraDataToAccessibilityNodeInfo(AccessibilityNodeInfo info, String key, Bundle arguments) {}
    public int getImportantForAccessibility() { return accessible; }
    public void setImportantForAccessibility(int mode) { accessible = mode; }
    public boolean isImportantForAccessibility() { return accessible == IMPORTANT_FOR_ACCESSIBILITY_YES; }
    public int getAccessibilityLiveRegion() { return liveRegion; }
    public void setAccessibilityLiveRegion(int mode) { liveRegion = mode; }
    public int getAccessibilityTraversalBefore() { return NO_ID; }
    public int getAccessibilityTraversalAfter() { return NO_ID; }
    public void setAccessibilityTraversalBefore(int id) {}
    public void setAccessibilityTraversalAfter(int id) {}
    public boolean isAccessibilityFocused() { return false; }
    public boolean isAccessibilityHeading() { return false; }
    public void setAccessibilityHeading(boolean on) {}
    public boolean isScreenReaderFocusable() { return false; }
    public void setScreenReaderFocusable(boolean on) {}
    public boolean isAccessibilityDataSensitive() { return false; }
    public void notifyViewAccessibilityStateChangedIfNeeded(int type) {}

    public void setAutofillHints(String... hints) {}
    public String[] getAutofillHints() { return null; }
    public void setImportantForAutofill(int mode) {}
    public int getImportantForAutofill() { return IMPORTANT_FOR_AUTOFILL_AUTO; }
    public final boolean isImportantForAutofill() { return false; }
    public int getAutofillType() { return AUTOFILL_TYPE_NONE; }
    public final android.view.autofill.AutofillId getAutofillId() {
        if (autofillId == null) autofillId = new android.view.autofill.AutofillId(generateViewId());
        return autofillId;
    }

    private android.view.autofill.AutofillId autofillId;

    public void setAutofillId(android.view.autofill.AutofillId id) { autofillId = id; }
    public android.view.autofill.AutofillValue getAutofillValue() { return null; }
    public void autofill(android.view.autofill.AutofillValue value) {}
    public void dispatchProvideAutofillStructure(ViewStructure structure, int flags) { onProvideAutofillStructure(structure, flags); }
    public void onProvideAutofillStructure(ViewStructure structure, int flags) {}
    public void onProvideAutofillVirtualStructure(ViewStructure structure, int flags) {}
    public void dispatchProvideStructure(ViewStructure structure) { onProvideStructure(structure); }
    public void onProvideStructure(ViewStructure structure) {}
    public void onProvideVirtualStructure(ViewStructure structure) {}
    public final android.view.contentcapture.ContentCaptureSession getContentCaptureSession() { return null; }
    public void setContentCaptureSession(android.view.contentcapture.ContentCaptureSession session) {}
    public void setFrameContentVelocity(float pixels) {}
    public float getFrameContentVelocity() { return -1; }
    public void setImportantForContentCapture(int mode) {}
    public int getImportantForContentCapture() { return 0; }
    public final boolean isImportantForContentCapture() { return false; }
    public String[] getReceiveContentMimeTypes() { return null; }
    public void setOnReceiveContentListener(String[] types, OnReceiveContentListener listener) {}
    public ContentInfo performReceiveContent(ContentInfo payload) { return onReceiveContent(payload); }
    public ContentInfo onReceiveContent(ContentInfo payload) { return payload; }
    public final android.window.OnBackInvokedDispatcher findOnBackInvokedDispatcher() { return null; }

    public ViewOverlay getOverlay() {
        if (overlay == null) overlay = new ViewOverlay(this);
        return overlay;
    }

    ViewOverlay overlay;

    protected void onFinishInflate() {}
    public static View inflate(Context context, int id, ViewGroup parent) { return LayoutInflater.from(context).inflate(id, parent); }
    public static int generateViewId() { return NEXT.getAndIncrement(); }
    private static final java.util.concurrent.atomic.AtomicInteger NEXT = new java.util.concurrent.atomic.AtomicInteger(1);

    public String toString() {
        String name = id == NO_ID ? null : petrel.Host.resourceName(id);
        return getClass().getName() + "{" + Integer.toHexString(System.identityHashCode(this)) + " " + left + "," + top + "-" + right + "," + bottom + (name == null ? "" : " " + name) + "}";
    }
    /** Nothing here translates, so what an app would show then is never asked for. */
    private android.view.translation.ViewTranslationCallback translator;
    public void setViewTranslationCallback(android.view.translation.ViewTranslationCallback one) { translator = one; }
    public void clearViewTranslationCallback() { translator = null; }
    public android.view.translation.ViewTranslationCallback getViewTranslationCallback() { return translator; }
    public boolean isShowingLayoutBounds() { return false; }
    /** The screen always goes as fast as it can while something moves. */
    public void setRequestedFrameRate(float rate) {}
    private int sensitive;
    public void setContentSensitivity(int how) { sensitive = how; }
    public int getContentSensitivity() { return sensitive; }
    public boolean isContentSensitive() { return sensitive == 1; }
}
