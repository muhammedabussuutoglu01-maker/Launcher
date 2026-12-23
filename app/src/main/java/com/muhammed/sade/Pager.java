package com.muhammed.sade;

import android.content.Context;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Finger-following horizontal pager with a soft zoom effect. */
public class Pager extends FrameLayout {
    public interface Listener { void onScroll(float position); }
    public Listener listener;
    private float downX, downY, start, position;
    private final int slop;
    private android.animation.ValueAnimator anim;
    private VelocityTracker velocity;

    public Pager(Context c) { super(c); slop = ViewConfiguration.get(c).getScaledTouchSlop(); }

    public int page() { return Math.round(position); }
    public void addPage(View v) { addView(v, new LayoutParams(-1, -1)); apply(); }
    public void clear() { removeAllViews(); }
    public void show(int p) { position = Math.max(0, Math.min(p, getChildCount() - 1)); apply(); }

    private void apply() {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            float d = i - position;
            float a = Math.min(1, Math.abs(d));
            v.setTranslationX(d * getWidth());
            v.setScaleX(1 - .15f * a); v.setScaleY(1 - .15f * a);
            v.setRotationY(d * 18);
            v.setAlpha(1 - a);
            v.setVisibility(a < 1 ? VISIBLE : INVISIBLE);
        }
        if (listener != null) listener.onScroll(position);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { post(this::apply); }

    private void down(MotionEvent e) {
        if (anim != null) anim.cancel();
        downX = e.getRawX(); downY = e.getRawY(); start = position;
        velocity = VelocityTracker.obtain();
    }
    private boolean horizontal(MotionEvent e) {
        float dx = Math.abs(e.getRawX() - downX), dy = Math.abs(e.getRawY() - downY);
        return dx > slop && dx > dy * 1.3f;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
        else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && horizontal(e)) {
            getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (velocity == null || e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
        velocity.addMovement(e);
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE && (horizontal(e) || position != start)) {
            getParent().requestDisallowInterceptTouchEvent(true);
            position = Math.max(-.15f, Math.min(getChildCount() - .85f,
                    start - (e.getRawX() - downX) / Math.max(1, getWidth())));
            apply();
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            velocity.computeCurrentVelocity(1000);
            float v = velocity.getXVelocity();
            int target = Math.round(position);
            if (Math.abs(v) > 800 && position != start) target = Math.round(start) + (v < 0 ? 1 : -1);
            target = Math.max(0, Math.min(getChildCount() - 1, target));
            anim = android.animation.ValueAnimator.ofFloat(position, target);
            anim.setDuration(320);
            anim.setInterpolator(new DecelerateInterpolator(2));
            anim.addUpdateListener(a -> { position = (float) a.getAnimatedValue(); apply(); });
            anim.start();
        }
        return true;
    }
}
