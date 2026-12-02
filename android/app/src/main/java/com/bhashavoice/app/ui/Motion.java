package com.bhashavoice.app.ui;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.Interpolator;
import android.widget.TextView;

import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionSet;

import java.util.Locale;

/** Small, consistent motion vocabulary (Material "emphasized" easing, short durations). */
final class Motion {
    static final Interpolator EASE = new FastOutSlowInInterpolator();
    private static final long SHORT = 220, MEDIUM = 380;

    private Motion() { }

    /** Cards rise and fade in one after another (first launch). */
    static void staggerIn(View... views) {
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            v.setAlpha(0f);
            v.setTranslationY(dp(v, 24));
            v.animate().alpha(1f).translationY(0f).setStartDelay(80L + i * 70L)
                    .setDuration(MEDIUM).setInterpolator(EASE).start();
        }
    }

    /** A result card arriving: slide up + fade + slight scale. */
    static void enter(View v, long delay) {
        v.setAlpha(0f);
        v.setTranslationY(dp(v, 32));
        v.setScaleX(0.97f);
        v.setScaleY(0.97f);
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(delay).setDuration(MEDIUM).setInterpolator(EASE).start();
    }

    /** Quick tactile bounce for buttons. */
    static void press(View v) {
        v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(90).setInterpolator(EASE)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(EASE).start())
                .start();
    }

    /** Language swap: both labels slide toward the centre and fade, swap, then slide back out. */
    static void swap(View left, View right, Runnable doSwap) {
        float d = dp(left, 28);
        left.animate().alpha(0f).translationX(d).setDuration(SHORT / 2 + 40).setInterpolator(EASE).start();
        right.animate().alpha(0f).translationX(-d).setDuration(SHORT / 2 + 40).setInterpolator(EASE)
                .withEndAction(() -> {
                    doSwap.run();
                    left.setTranslationX(-d);
                    right.setTranslationX(d);
                    left.animate().alpha(1f).translationX(0f).setDuration(SHORT).setInterpolator(EASE).start();
                    right.animate().alpha(1f).translationX(0f).setDuration(SHORT).setInterpolator(EASE).start();
                }).start();
    }

    /** Counts a rupee amount up from 0. */
    static void countRupees(TextView tv, double to) {
        ValueAnimator a = ValueAnimator.ofFloat(0f, (float) to);
        a.setDuration(700);
        a.setInterpolator(EASE);
        a.addUpdateListener(an -> tv.setText(String.format(Locale.US, "₹%.2f", (float) an.getAnimatedValue())));
        a.start();
    }

    /** Transition for layout changes (show/hide of loading, errors, empty state). */
    static TransitionSet layoutTransition(View... exclude) {
        TransitionSet set = new TransitionSet()
                .setOrdering(TransitionSet.ORDERING_TOGETHER)
                .addTransition(new Fade())
                .addTransition(new ChangeBounds());
        set.setDuration(SHORT);
        set.setInterpolator(EASE);
        for (View v : exclude) set.excludeTarget(v, true);
        return set;
    }

    private static float dp(View v, int dp) {
        return dp * v.getResources().getDisplayMetrics().density;
    }
}
