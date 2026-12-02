package com.bhashavoice.app.ui;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import com.bhashavoice.app.databinding.ViewIntroBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Launch intro over the home screen: the logo pops from 0 to full size with sonar rings, a warm glow,
 * the title and a bouncing voice equaliser; it holds, then the logo zooms past the screen edges and
 * the overlay dissolves into the home screen. Tap to skip.
 */
final class IntroAnimator {
    private static final long HOLD_UNTIL = 2000;

    private final ViewGroup parent;
    private final ViewIntroBinding v;
    private final Runnable onReveal;
    private final List<Animator> loops = new ArrayList<>();
    private boolean exiting;

    private IntroAnimator(ViewGroup parent, Runnable onReveal) {
        this.parent = parent;
        this.onReveal = onReveal;
        v = ViewIntroBinding.inflate(android.view.LayoutInflater.from(parent.getContext()), parent, false);
    }

    /** Plays the intro over {@code parent}; {@code onReveal} runs as the home screen appears. */
    static void play(ViewGroup parent, Runnable onReveal) {
        if (!ValueAnimator.areAnimatorsEnabled()) {   // system "remove animations" setting
            onReveal.run();
            return;
        }
        new IntroAnimator(parent, onReveal).start();
    }

    private void start() {
        parent.addView(v.getRoot());
        v.getRoot().setOnClickListener(x -> exit());

        // 1. Logo pops in from nothing, with a small twist.
        v.logo.setRotation(-14f);
        v.logo.animate().scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(120).setDuration(750)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();

        // 2. Warm glow breathes behind it.
        v.glow.setAlpha(0f);
        v.glow.setScaleX(0.4f);
        v.glow.setScaleY(0.4f);
        v.glow.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(200).setDuration(900)
                .setInterpolator(Motion.EASE).withEndAction(() -> loop(pulse(v.glow))).start();

        // 3. Sonar rings ripple outward, staggered.
        View[] rings = {v.ring1, v.ring2, v.ring3};
        for (int i = 0; i < rings.length; i++) loop(ring(rings[i], 500 + i * 450L));

        // 4. Title and tagline rise in; equaliser bars start "speaking".
        rise(v.title, 520);
        rise(v.tagline, 660);
        rise(v.bars, 800);
        for (int i = 0; i < v.bars.getChildCount(); i++) loop(bar(v.bars.getChildAt(i), i));

        v.getRoot().postDelayed(this::exit, HOLD_UNTIL);
    }

    private void exit() {
        if (exiting) return;
        exiting = true;
        View root = v.getRoot();
        root.setClickable(false);
        // Everything but the logo fades out quickly…
        v.stage.animate().alpha(0f).setDuration(220).start();
        // …the logo zooms until it overflows the screen…
        float fill = 2.4f * Math.max(root.getWidth(), root.getHeight()) / Math.max(1, v.logo.getWidth());
        v.logo.animate().scaleX(fill).scaleY(fill).rotation(8f).setStartDelay(0).setDuration(650)
                .setInterpolator(new AccelerateInterpolator(1.6f)).start();
        // …and the whole overlay dissolves into the home screen.
        root.animate().alpha(0f).setStartDelay(380).setDuration(320).setInterpolator(Motion.EASE)
                .withStartAction(onReveal)
                .withEndAction(() -> {
                    for (Animator a : loops) a.cancel();
                    parent.removeView(root);
                }).start();
    }

    private void loop(Animator a) {
        loops.add(a);
        a.start();
    }

    private static void rise(View view, long delay) {
        view.setTranslationY(view.getResources().getDisplayMetrics().density * 22);
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(480)
                .setInterpolator(Motion.EASE).start();
    }

    private static Animator ring(View ring, long delay) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(ring,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 0.85f, 2.3f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.85f, 2.3f),
                android.animation.PropertyValuesHolder.ofFloat(View.ALPHA, 0.55f, 0f));
        a.setDuration(1400);
        a.setStartDelay(delay);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(Motion.EASE);
        return a;
    }

    private static Animator pulse(View glow) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(glow,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.12f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.12f));
        a.setDuration(900);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        return a;
    }

    private static Animator bar(View bar, int i) {
        float[] low = {0.35f, 0.5f, 0.3f, 0.55f, 0.4f};
        ObjectAnimator a = ObjectAnimator.ofFloat(bar, View.SCALE_Y, low[i % low.length], 1f);
        a.setDuration(300 + (i * 97L) % 220);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(Motion.EASE);
        return a;
    }
}
