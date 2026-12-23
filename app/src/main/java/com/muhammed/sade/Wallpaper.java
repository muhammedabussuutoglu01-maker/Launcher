package com.muhammed.sade;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Original animated background: slowly drifting soft bubbles. */
public class Wallpaper extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float shift;

    public Wallpaper(Context c) { super(c); }
    public void setShift(float s) { shift = s; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        double t = android.os.SystemClock.uptimeMillis() / 4000.0;
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFFB9DCFF, 0xFF2F6FE0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        float[][] b = {{.85f, .12f, .45f}, {.05f, .55f, .55f}, {.9f, .8f, .65f}, {.3f, .95f, .35f}};
        for (int i = 0; i < b.length; i++) {
            float x = b[i][0] * w + (float) Math.sin(t + i * 2) * w * .06f - shift * w * (.05f + i * .03f);
            float y = b[i][1] * h + (float) Math.cos(t * .8 + i) * h * .03f;
            float r = b[i][2] * w;
            paint.setShader(new LinearGradient(x - r, y - r, x + r, y + r,
                    0x99FFFFFF, 0x221B4FC4, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, paint);
        }
        postInvalidateDelayed(33);
    }
}
