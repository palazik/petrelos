// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.graphics.*;

public class Target extends Activity {
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(new Board());
    }
    class Board extends View {
        Paint paint = new Paint();
        float x = 120, y = 240;
        int score;
        Board() {
            super(Target.this);
            paint.setColor(0xff146db0);
            paint.setTextSize(32);
        }
        protected void onDraw(Canvas canvas) {
            canvas.drawCircle(x, y, 48, paint);
            canvas.drawText("Score " + score, 32, 64, paint);
        }
        public boolean onTouchEvent(MotionEvent e) {
            float dx = e.getX() - x, dy = e.getY() - y;
            if (e.getAction() == 1 && dx * dx + dy * dy <= 48 * 48) {
                score++;
                x = 600 - x;
                y = 800 - y;
                invalidate();
            }
            return true;
        }
    }
}
