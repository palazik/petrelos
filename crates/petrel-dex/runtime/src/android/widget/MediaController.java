// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.format.DateUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import petrel.Glyph;
import petrel.Looks;

public class MediaController extends FrameLayout {
    public interface MediaPlayerControl {
        void start();
        void pause();
        int getDuration();
        int getCurrentPosition();
        void seekTo(int pos);
        boolean isPlaying();
        int getBufferPercentage();
        boolean canPause();
        boolean canSeekBackward();
        boolean canSeekForward();
        int getAudioSessionId();
    }

    private static final int TIME = 3000, WHITE = 0xffffffff;

    private final boolean jumps, fromXml;
    private MediaPlayerControl player;
    private View anchor, root;
    private WindowManager.LayoutParams place;
    private boolean showing, dragging;
    private SeekBar bar;
    private TextView now, end;
    private ImageView play, back, forward, next, previous;
    private Glyph playing, paused;
    private OnClickListener toNext, toPrevious;
    private final StringBuilder text = new StringBuilder();
    private final int[] at = new int[2];
    private final Runnable leave = this::hide;
    private final Runnable progress = new Runnable() {
        @Override public void run() {
            int position = update();
            if (!dragging && showing && player != null && player.isPlaying()) postDelayed(this, 1000 - position % 1000);
        }
    };
    private final OnLayoutChangeListener moved = (v, l, t, r, b, l2, t2, r2, b2) -> {
        place();
        if (showing) manager().updateViewLayout(this, place);
    };

    public MediaController(Context context, AttributeSet attrs) {
        super(context, attrs);
        jumps = fromXml = true;
        root = this;
    }

    public MediaController(Context context, boolean useFastForward) {
        super(context);
        jumps = useFastForward;
        fromXml = false;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
    }

    public MediaController(Context context) { this(context, true); }

    private WindowManager manager() { return (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE); }

    @Override public void onFinishInflate() {
        super.onFinishInflate();
        if (fromXml && getChildCount() == 0) addView(makeControllerView(), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setMediaPlayer(MediaPlayerControl player) {
        this.player = player;
        showState();
    }

    public void setAnchorView(View view) {
        if (anchor != null) anchor.removeOnLayoutChangeListener(moved);
        anchor = view;
        if (anchor != null) anchor.addOnLayoutChangeListener(moved);
        removeAllViews();
        addView(makeControllerView(), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private ImageView button(LinearLayout row, int sign, float size, OnClickListener click) {
        ImageView out = new ImageView(getContext());
        out.setScaleType(ImageView.ScaleType.CENTER);
        out.setImageDrawable(new Glyph(sign, size, WHITE));
        out.setBackground(Looks.picture(getContext(), "pressed"));
        out.setFocusable(true);
        out.setOnClickListener(click);
        row.addView(out, new LinearLayout.LayoutParams(Looks.dp(56), Looks.dp(52)));
        return out;
    }

    private TextView time(LinearLayout row) {
        TextView out = new TextView(getContext());
        out.setTextSize(13);
        out.setTextColor(WHITE);
        row.addView(out);
        return out;
    }

    protected View makeControllerView() {
        LinearLayout box = new LinearLayout(getContext()), row = new LinearLayout(getContext()), line = new LinearLayout(getContext());
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(0xd0202327);
        panel.setCornerRadius(Looks.dp(20));
        box.setBackground(panel);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Looks.dp(16), Looks.dp(6), Looks.dp(16), Looks.dp(8));
        row.setGravity(Gravity.CENTER);
        line.setGravity(Gravity.CENTER_VERTICAL);
        playing = new Glyph(Glyph.PAUSE, 32, WHITE);
        paused = new Glyph(Glyph.PLAY, 32, WHITE);
        previous = button(row, Glyph.PREVIOUS, 24, view -> { if (toPrevious != null) toPrevious.onClick(view); });
        back = button(row, Glyph.BACKWARD, 24, view -> jump(-5000));
        play = button(row, Glyph.PLAY, 32, view -> toggle());
        play.requestFocus();
        forward = button(row, Glyph.FORWARD, 24, view -> jump(15000));
        next = button(row, Glyph.NEXT, 24, view -> { if (toNext != null) toNext.onClick(view); });
        back.setVisibility(jumps ? VISIBLE : GONE);
        forward.setVisibility(jumps ? VISIBLE : GONE);
        neighbours();
        now = time(line);
        bar = new SeekBar(getContext());
        bar.setMax(1000);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                show(3600000);
                dragging = true;
                removeCallbacks(progress);
            }

            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (!fromUser || player == null) return;
                long position = (long) player.getDuration() * value / 1000;
                player.seekTo((int) position);
                now.setText(DateUtils.formatElapsedTime(text, position / 1000));
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                dragging = false;
                update();
                showState();
                show(TIME);
                post(progress);
            }
        });
        line.addView(bar, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        end = time(line);
        box.addView(row);
        box.addView(line);
        root = box;
        return box;
    }

    private void jump(int by) {
        if (player == null) return;
        player.seekTo(Math.max(0, player.getCurrentPosition() + by));
        update();
        show(TIME);
    }

    private void toggle() {
        if (player == null) return;
        if (player.isPlaying()) player.pause();
        else player.start();
        showState();
        show(TIME);
    }

    private void showState() {
        if (root == null || play == null || player == null) return;
        play.setImageDrawable(player.isPlaying() ? playing : paused);
    }

    private int update() {
        if (player == null || dragging || bar == null) return 0;
        int position = player.getCurrentPosition(), duration = player.getDuration();
        if (duration > 0) bar.setProgress((int) (1000L * position / duration));
        bar.setSecondaryProgress(player.getBufferPercentage() * 10);
        end.setText(DateUtils.formatElapsedTime(text, Math.max(0, duration) / 1000));
        now.setText(DateUtils.formatElapsedTime(text, position / 1000));
        return position;
    }

    /** At the lower edge of what it controls. */
    private void place() {
        anchor.getLocationOnScreen(at);
        place = new WindowManager.LayoutParams();
        place.gravity = Gravity.TOP | Gravity.LEFT;
        place.type = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;
        place.format = android.graphics.PixelFormat.TRANSLUCENT;
        place.flags = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_SPLIT_TOUCH;
        place.token = anchor.getWindowToken();
        place.width = anchor.getWidth();
        place.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        measure(MeasureSpec.makeMeasureSpec(anchor.getWidth(), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(anchor.getHeight(), MeasureSpec.AT_MOST));
        place.x = at[0];
        place.y = at[1] + anchor.getHeight() - getMeasuredHeight();
    }

    public void show() { show(TIME); }

    public void show(int timeout) {
        if (!showing && anchor != null && anchor.isAttachedToWindow()) {
            update();
            play.requestFocus();
            if (player != null) {
                play.setEnabled(player.canPause());
                back.setEnabled(player.canSeekBackward());
                forward.setEnabled(player.canSeekForward());
                bar.setEnabled(player.canSeekBackward() || player.canSeekForward());
            }
            place();
            manager().addView(this, place);
            showing = true;
        }
        showState();
        removeCallbacks(progress);
        post(progress);
        removeCallbacks(leave);
        if (timeout != 0) postDelayed(leave, timeout);
    }

    public boolean isShowing() { return showing; }

    public void hide() {
        if (anchor == null || !showing) return;
        removeCallbacks(progress);
        removeCallbacks(leave);
        manager().removeViewImmediate(this);
        showing = false;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) show(0);
        else if (event.getAction() == MotionEvent.ACTION_UP) show(TIME);
        else if (event.getAction() == MotionEvent.ACTION_CANCEL) hide();
        return true;
    }

    @Override public boolean onTrackballEvent(MotionEvent ev) {
        show(TIME);
        return false;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        boolean first = event.getRepeatCount() == 0 && event.getAction() == KeyEvent.ACTION_DOWN;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_HEADSETHOOK: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_SPACE:
                if (first) toggle();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (first && player != null && !player.isPlaying()) toggle();
                return true;
            case KeyEvent.KEYCODE_MEDIA_STOP: case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (first && player != null && player.isPlaying()) toggle();
                return true;
            case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_MUTE: case KeyEvent.KEYCODE_CAMERA:
                return super.dispatchKeyEvent(event);
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_MENU:
                if (first) hide();
                return true;
            default:
        }
        show(TIME);
        return super.dispatchKeyEvent(event);
    }

    @Override public void setEnabled(boolean enabled) {
        for (View one : new View[] {play, forward, back, bar}) if (one != null) one.setEnabled(enabled);
        if (next != null) neighbours();
        super.setEnabled(enabled);
    }

    public void setPrevNextListeners(OnClickListener next, OnClickListener prev) {
        toNext = next;
        toPrevious = prev;
        if (this.next != null) neighbours();
    }

    private void neighbours() {
        next.setVisibility(toNext != null ? VISIBLE : GONE);
        previous.setVisibility(toPrevious != null ? VISIBLE : GONE);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.MediaController"; }
}
